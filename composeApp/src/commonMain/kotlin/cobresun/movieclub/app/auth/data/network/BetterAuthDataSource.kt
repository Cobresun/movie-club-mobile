package cobresun.movieclub.app.auth.data.network

import cobresun.movieclub.app.auth.data.dto.BetterAuthUserDto
import cobresun.movieclub.app.auth.data.dto.SocialSignInRequestDto
import cobresun.movieclub.app.core.domain.ApiError
import cobresun.movieclub.app.core.domain.DataError
import cobresun.movieclub.app.core.domain.Result

@MustUseReturnValues
interface BetterAuthDataSource {
    suspend fun signUp(email: String, password: String, name: String, callbackURL: String): Result<BetterAuthUserDto, ApiError>
    suspend fun signIn(email: String, password: String): Result<BetterAuthUserDto, ApiError>
    suspend fun signInWithIdToken(request: SocialSignInRequestDto): Result<BetterAuthUserDto, DataError.Remote>
    suspend fun signOut(): Result<Unit, DataError.Remote>
    suspend fun getSession(): Result<BetterAuthUserDto?, DataError.Remote>
    /** Provider ids of the accounts linked to the signed-in user (`credential`, `google`, `apple`). */
    suspend fun listAccountProviders(): Result<List<String>, DataError.Remote>
    suspend fun deleteUser(password: String?): Result<Unit, BetterAuthFailure>
    suspend fun sendVerificationEmail(email: String, callbackURL: String): Result<Unit, DataError.Remote>
}

/** A refused Better Auth request: the usual [ApiError] plus Better Auth's error [code] (e.g. `INVALID_PASSWORD`). */
data class BetterAuthFailure(val error: ApiError, val code: String? = null) : cobresun.movieclub.app.core.domain.Error
