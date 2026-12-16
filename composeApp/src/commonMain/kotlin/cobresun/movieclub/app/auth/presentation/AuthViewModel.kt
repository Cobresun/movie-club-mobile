package cobresun.movieclub.app.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cobresun.movieclub.app.app.DeepLink
import cobresun.movieclub.app.app.DeepLinks
import cobresun.movieclub.app.auth.domain.AuthRepository
import cobresun.movieclub.app.core.domain.AsyncResult
import cobresun.movieclub.app.core.domain.Constants.BASE_URL
import cobresun.movieclub.app.core.domain.DataError
import cobresun.movieclub.app.core.domain.Result
import cobresun.movieclub.app.core.domain.onError
import cobresun.movieclub.app.core.domain.onSuccess
import cobresun.movieclub.app.core.presentation.toUserMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AuthViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {
    private val _state = MutableStateFlow(AuthState())
    val state = _state.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage = _errorMessage.asStateFlow()

    private val _navigationEvents = Channel<AuthNavigationEvent>()
    val navigationEvents = _navigationEvents.receiveAsFlow()

    init {
        checkAuthentication()
    }

    fun onAction(action: AuthAction) = when (action) {
        is AuthAction.LogIn -> login(action.email, action.password)
        is AuthAction.SignUp -> signup(action.email, action.password, action.fullName)
        is AuthAction.AppleSignInResult -> onAppleSignInResult(action.outcome)
        is AuthAction.Logout -> logout()
        is AuthAction.ClearError -> clearError()
        is AuthAction.ResendVerificationEmail -> resendVerificationEmail(action.email)
        is AuthAction.RetryStartup -> checkAuthentication()
    }

    sealed interface AuthNavigationEvent {
        data object NavigateToLandingPage : AuthNavigationEvent
    }

    private var verifyJob: Job? = null

    /**
     * A stored session paints the signed-in app straight away (web `useSessionHint`)
     * and is confirmed in the background. Being offline or the server being down
     * keeps you signed in and retries; only the server saying "no session" signs out.
     */
    private fun checkAuthentication() {
        viewModelScope.launch {
            if (authRepository.hasStoredSession()) {
                _state.update { it.copy(user = AsyncResult.Success(Unit)) }
                verifySession()
                return@launch
            }
            _state.update { it.copy(user = AsyncResult.Loading, serverUnavailable = false) }
            when (val result = authRepository.getSession()) {
                is Result.Success -> _state.update {
                    it.copy(user = if (result.data != null) AsyncResult.Success(Unit) else AsyncResult.Error(dataError = null))
                }
                // The server answered but is broken (5xx, or a body we can't read): offer the web app instead.
                is Result.Error -> _state.update {
                    it.copy(
                        user = AsyncResult.Error(dataError = result.error),
                        serverUnavailable = result.error in BROKEN_SERVER_ERRORS,
                    )
                }
            }
        }
    }

    private fun verifySession() {
        verifyJob?.cancel()
        verifyJob = viewModelScope.launch {
            for (attempt in 0 until VERIFY_RETRY_DELAYS_MS.size + 1) {
                when (val result = authRepository.getSession()) {
                    is Result.Success -> {
                        if (result.data == null) sessionEnded()
                        return@launch
                    }
                    // Can't reach the server: stay signed in (screens show their own offline
                    // states with retry) and check again in a while.
                    is Result.Error -> VERIFY_RETRY_DELAYS_MS.getOrNull(attempt)?.let { delay(it) } ?: return@launch
                }
            }
        }
    }

    /** The server no longer knows this session (expired or revoked elsewhere). */
    private suspend fun sessionEnded() {
        // Best effort: the session is already gone server-side, so a failed sign-out changes nothing.
        val _ = authRepository.logout()
        _state.update { it.copy(user = AsyncResult.Error(dataError = null)) }
        _navigationEvents.send(AuthNavigationEvent.NavigateToLandingPage)
    }

    private fun login(email: String, password: String) = viewModelScope.launch {
        _state.update { it.copy(user = AsyncResult.Loading, lastEmail = email) }
        _errorMessage.update { null }

        authRepository.login(email, password)
            .onSuccess { user ->
                _state.update { it.copy(user = AsyncResult.Success(Unit)) }
            }
            .onError { apiError ->
                val error = apiError.remote
                _state.update { it.copy(user = AsyncResult.Error(dataError = error)) }
                _errorMessage.update {
                    when (error) {
                        DataError.Remote.EMAIL_NOT_CONFIRMED ->
                            "Please verify your email address before signing in. Check your inbox for a verification link."
                        DataError.Remote.NO_INTERNET ->
                            "No internet connection. Please check your connection and try again."
                        DataError.Remote.REQUEST_TIMEOUT ->
                            "Request timed out. Please try again."
                        DataError.Remote.SERVER ->
                            "Server error. Please try again later."
                        // Better Auth's own message, e.g. "Invalid email or password" (web AuthModal).
                        else -> apiError.toUserMessage("sign in")
                    }
                }
            }
    }

    private fun onAppleSignInResult(outcome: AppleSignInOutcome) {
        when (outcome) {
            is AppleSignInOutcome.Cancelled -> Unit
            is AppleSignInOutcome.Failed -> _errorMessage.update {
                "Sign in with Apple couldn't be completed. Please try again."
            }
            is AppleSignInOutcome.Success -> viewModelScope.launch {
                _state.update { it.copy(user = AsyncResult.Loading, confirmationMessage = null) }
                _errorMessage.update { null }

                authRepository.loginWithApple(outcome.credential)
                    .onSuccess {
                        _state.update { it.copy(user = AsyncResult.Success(Unit)) }
                    }
                    .onError { error ->
                        _state.update { it.copy(user = AsyncResult.Error(dataError = error)) }
                        _errorMessage.update {
                            when (error) {
                                DataError.Remote.NO_INTERNET ->
                                    "No internet connection. Please check your connection and try again."
                                DataError.Remote.REQUEST_TIMEOUT ->
                                    "Request timed out. Please try again."
                                else ->
                                    "Sign in with Apple isn't available right now. Please use email and password instead."
                            }
                        }
                    }
            }
        }
    }

    private fun signup(email: String, password: String, fullName: String) = viewModelScope.launch {
        _state.update { it.copy(user = AsyncResult.Loading, confirmationMessage = null, lastEmail = email) }
        _errorMessage.update { null }

        authRepository.register(email, password, fullName, verificationCallbackUrl())
            .onSuccess { user ->
                // Better Auth requires email verification before session is created
                _state.update {
                    it.copy(
                        user = AsyncResult.Error(dataError = null),
                        confirmationMessage = "Account created! Please check your email to verify your account."
                    )
                }
            }
            .onError { apiError ->
                val error = apiError.remote
                _state.update { it.copy(user = AsyncResult.Error(dataError = error)) }
                _errorMessage.update {
                    when (error) {
                        DataError.Remote.NO_INTERNET ->
                            "No internet connection. Please check your connection and try again."
                        DataError.Remote.REQUEST_TIMEOUT ->
                            "Request timed out. Please try again."
                        // e.g. "User already exists. Use another email." (web AuthModal)
                        else -> apiError.toUserMessage("sign up")
                    }
                }
            }
    }

    private fun logout() = viewModelScope.launch {
        verifyJob?.cancel()
        _state.update { it.copy(isLoggingOut = true) }

        authRepository.logout()
            .onSuccess {
                _state.update { it.copy(user = AsyncResult.Error(dataError = null), isLoggingOut = false) }
                _navigationEvents.send(AuthNavigationEvent.NavigateToLandingPage)
            }
            .onError { error ->
                // Even if logout fails, clear auth state
                _state.update { it.copy(user = AsyncResult.Error(dataError = error), isLoggingOut = false) }
                _navigationEvents.send(AuthNavigationEvent.NavigateToLandingPage)
            }
    }

    private fun resendVerificationEmail(email: String) = viewModelScope.launch {
        _errorMessage.update { null }

        authRepository.sendVerificationEmail(email, verificationCallbackUrl())
            .onSuccess {
                _state.update {
                    it.copy(confirmationMessage = "Verification email sent! Please check your inbox.")
                }
            }
            .onError { error ->
                _errorMessage.update {
                    when (error) {
                        DataError.Remote.NO_INTERNET ->
                            "No internet connection. Please check your connection and try again."
                        else -> error.toUserMessage("send the verification email")
                    }
                }
            }
    }

    /**
     * Where the verification email's link lands (web AuthModal `getRedirectUrl`):
     * the invite being joined when sign-up started from one, otherwise the site root.
     */
    private fun verificationCallbackUrl(): String =
        when (val link = DeepLinks.pending.value) {
            is DeepLink.JoinClub -> "$BASE_URL/join-club/${link.token}"
            else -> "$BASE_URL/"
        }

    private fun clearError() {
        _errorMessage.update { null }
    }
}

private val VERIFY_RETRY_DELAYS_MS = listOf(3_000L, 10_000L, 30_000L, 60_000L, 120_000L, 300_000L)

/** Errors from a reachable server that mean it is broken, not just offline or slow. */
private val BROKEN_SERVER_ERRORS = setOf(DataError.Remote.SERVER, DataError.Remote.SERIALIZATION)

data class AuthState(
    val user: AsyncResult<Unit> = AsyncResult.Loading,
    val confirmationMessage: String? = null,
    val isLoggingOut: Boolean = false,
    val lastEmail: String? = null,
    /** The launch session check failed because the server is broken: show the web fallback. */
    val serverUnavailable: Boolean = false,
)
