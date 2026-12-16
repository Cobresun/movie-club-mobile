package cobresun.movieclub.app.auth.presentation

import cobresun.movieclub.app.core.presentation.bringWholeIntoView
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cobresun.movieclub.app.core.domain.AsyncResult
import cobresun.movieclub.app.core.domain.DataError
import cobresun.movieclub.app.theme.AppTheme
import androidx.compose.ui.tooling.preview.Preview
import org.koin.compose.viewmodel.koinViewModel

enum class AuthMode {
    LOGIN, SIGNUP
}

@Composable
fun AuthScreenRoot(
    viewModel: AuthViewModel = koinViewModel(),
    onAuthorized: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

    LaunchedEffect(state.user) {
        if (state.user is AsyncResult.Success) {
            onAuthorized()
        }
    }

    AuthLandingScreen(
        errorMessage = errorMessage,
        state = state,
        isLoading = state.user is AsyncResult.Loading,
        onAction = viewModel::onAction
    )
}

@Composable
private fun AuthLandingScreen(
    errorMessage: String?,
    state: AuthState,
    isLoading: Boolean,
    onAction: (AuthAction) -> Unit
) {
    var authMode by remember { mutableStateOf(AuthMode.LOGIN) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
            .padding(top = 32.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Header
        Text(
            text = "Movie Club",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 16.dp)
        )

        // Mode Toggle (FilterChips)
        ModeToggle(
            selectedMode = authMode,
            onModeChange = {
                authMode = it
                onAction(AuthAction.ClearError)
            },
            enabled = !isLoading
        )

        // Confirmation Message
        state.confirmationMessage?.let { message ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.medium
            ) {
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }

        // Animated Content Area
        AnimatedContent(
            targetState = authMode,
            transitionSpec = {
                slideInHorizontally { width ->
                    if (targetState == AuthMode.SIGNUP) width else -width
                } + fadeIn() togetherWith
                slideOutHorizontally { width ->
                    if (targetState == AuthMode.SIGNUP) -width else width
                } + fadeOut()
            }
        ) { mode ->
            when (mode) {
                AuthMode.LOGIN -> LoginForm(
                    isLoading = isLoading,
                    onAction = onAction
                )
                AuthMode.SIGNUP -> SignupForm(
                    isLoading = isLoading,
                    onAction = onAction
                )
            }
        }

        AppleSignInButton(
            enabled = !isLoading,
            onOutcome = { onAction(AuthAction.AppleSignInResult(it)) },
        )

        // Error Message
        errorMessage?.let { message ->
            Column(modifier = Modifier.padding(top = 8.dp)) {
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )

                // Show resend button for email verification errors
                val isEmailNotConfirmedError = state.user is AsyncResult.Error &&
                    state.user.dataError == DataError.Remote.EMAIL_NOT_CONFIRMED

                if (isEmailNotConfirmedError &&
                    state.confirmationMessage == null &&
                    state.lastEmail != null) {
                    TextButton(
                        onClick = {
                            onAction(AuthAction.ResendVerificationEmail(state.lastEmail))
                        },
                        enabled = !isLoading,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Text("Resend verification email")
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeToggle(
    selectedMode: AuthMode,
    onModeChange: (AuthMode) -> Unit,
    enabled: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = selectedMode == AuthMode.LOGIN,
            onClick = { onModeChange(AuthMode.LOGIN) },
            label = { Text("Sign In") },
            enabled = enabled,
            modifier = Modifier.weight(1f)
        )
        FilterChip(
            selected = selectedMode == AuthMode.SIGNUP,
            onClick = { onModeChange(AuthMode.SIGNUP) },
            label = { Text("Sign Up") },
            enabled = enabled,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun LoginForm(
    isLoading: Boolean,
    onAction: (AuthAction) -> Unit
) {
    val emailState = rememberTextFieldState()
    val passwordState = remember { TextFieldState() } // not saved to instance state
    val email = emailState.text.toString()
    val password = passwordState.text.toString()
    var showPassword by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        EmailTextField(
            state = emailState,
            contentType = ContentType.EmailAddress + ContentType.Username,
            enabled = !isLoading,
        )

        PasswordTextField(
            state = passwordState,
            showPassword = showPassword,
            onShowPasswordToggle = { showPassword = !showPassword },
            contentType = ContentType.Password,
            enabled = !isLoading
        )

        var showForgotPassword by remember { mutableStateOf(false) }
        TextButton(
            onClick = { showForgotPassword = true },
            enabled = !isLoading,
            modifier = Modifier.align(Alignment.End)
        ) {
            Text("Forgot password?")
        }
        if (showForgotPassword) {
            ForgotPasswordSheet(
                initialEmail = email.trim(),
                onDismiss = { showForgotPassword = false }
            )
        }

        Button(
            onClick = {
                onAction(AuthAction.LogIn(email.trim(), password))
            },
            enabled = !isLoading && email.isNotBlank() && password.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Signing in…")
            } else {
                Text("Sign In")
            }
        }
    }
}

@Composable
private fun SignupForm(
    isLoading: Boolean,
    onAction: (AuthAction) -> Unit
) {
    val fullNameState = rememberTextFieldState()
    val emailState = rememberTextFieldState()
    val passwordState = remember { TextFieldState() } // not saved to instance state
    val fullName = fullNameState.text.toString()
    val email = emailState.text.toString()
    val password = passwordState.text.toString()
    var showPassword by remember { mutableStateOf(false) }
    val emailInvalid = email.isNotBlank() && !isPlausibleEmail(email)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        OutlinedTextField(
            state = fullNameState,
            label = { Text("Name") },
            placeholder = { Text("Your name") },
            enabled = !isLoading,
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth().bringWholeIntoView().semantics { contentType = ContentType.PersonFullName }
        )

        EmailTextField(
            state = emailState,
            contentType = ContentType.EmailAddress + ContentType.NewUsername,
            enabled = !isLoading,
            isError = emailInvalid,
            supportingText = if (emailInvalid) {
                { Text("Enter a valid email address") }
            } else null,
        )

        PasswordTextField(
            state = passwordState,
            showPassword = showPassword,
            onShowPasswordToggle = { showPassword = !showPassword },
            contentType = ContentType.NewPassword,
            enabled = !isLoading
        )

        // Password hint
        Text(
            text = "Password must be at least $MIN_PASSWORD_LENGTH characters",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Button(
            onClick = {
                onAction(AuthAction.SignUp(
                    email = email.trim(),
                    password = password,
                    fullName = fullName.trim()
                ))
            },
            enabled = !isLoading && isPlausibleEmail(email) && password.length >= MIN_PASSWORD_LENGTH && fullName.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Creating account…")
            } else {
                Text("Sign Up")
            }
        }
    }
}

/**
 * Email field for the auth forms: no autocorrect, spell check or capitals, and
 * an autofill [contentType] (username for sign-in, new username for sign-up).
 */
@Composable
private fun EmailTextField(
    state: TextFieldState,
    contentType: ContentType,
    enabled: Boolean,
    isError: Boolean = false,
    supportingText: @Composable (() -> Unit)? = null,
) {
    OutlinedTextField(
        state = state,
        label = { Text("Email") },
        placeholder = { Text("your@email.com") },
        enabled = enabled,
        lineLimits = TextFieldLineLimits.SingleLine,
        isError = isError,
        supportingText = supportingText,
        keyboardOptions = EmailKeyboardOptions.copy(imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth().bringWholeIntoView().semantics { this.contentType = contentType }
    )
}

/** Email keyboard with autocorrect (and so iOS spell check) and capitals off. */
internal val EmailKeyboardOptions = KeyboardOptions(
    keyboardType = KeyboardType.Email,
    capitalization = KeyboardCapitalization.None,
    autoCorrectEnabled = false,
)

/**
 * Password field with a show/hide toggle. A [SecureTextField][OutlinedSecureTextField]
 * kept on screen with the email field, so the platform can offer to fill or save
 * the credentials; [contentType] is [ContentType.Password] or [ContentType.NewPassword].
 */
@Composable
fun PasswordTextField(
    state: TextFieldState,
    showPassword: Boolean,
    onShowPasswordToggle: () -> Unit,
    modifier: Modifier = Modifier,
    contentType: ContentType = ContentType.Password,
    enabled: Boolean = true
) {
    OutlinedSecureTextField(
        state = state,
        modifier = modifier.fillMaxWidth().bringWholeIntoView().semantics { this.contentType = contentType },
        label = { Text("Password") },
        placeholder = { Text("Min $MIN_PASSWORD_LENGTH characters") },
        enabled = enabled,
        textObfuscationMode = if (showPassword) TextObfuscationMode.Visible else TextObfuscationMode.System,
        trailingIcon = {
            IconButton(onClick = onShowPasswordToggle) {
                // Shows the action, like Profile's: an open eye to show, a crossed one to hide.
                Icon(
                    imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (showPassword) "Hide password" else "Show password",
                )
            }
        }
    )
}

@Composable
@Preview
private fun AuthLandingScreenPreview() {
    AppTheme {
        AuthLandingScreen(
            errorMessage = null,
            state = AuthState(),
            isLoading = false,
            onAction = {}
        )
    }
}

@Composable
@Preview
private fun AuthLandingScreenWithErrorPreview() {
    AppTheme {
        AuthLandingScreen(
            errorMessage = "Sign-up failed. Please try again.",
            state = AuthState(),
            isLoading = false,
            onAction = {}
        )
    }
}

@Composable
@Preview
private fun AuthLandingScreenWithConfirmationPreview() {
    AppTheme {
        AuthLandingScreen(
            errorMessage = null,
            state = AuthState(
                confirmationMessage = "A confirmation message was sent to your email, click the link there to continue."
            ),
            isLoading = false,
            onAction = {}
        )
    }
}

@Composable
@Preview
private fun PasswordTextFieldPreview() {
    AppTheme {
        var showPassword by remember { mutableStateOf(false) }
        PasswordTextField(
            state = rememberTextFieldState(),
            showPassword = showPassword,
            onShowPasswordToggle = { showPassword = !showPassword }
        )
    }
}
