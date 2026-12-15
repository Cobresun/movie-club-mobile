package cobresun.movieclub.app.auth.domain

import cobresun.movieclub.app.core.domain.DataError
import cobresun.movieclub.app.core.domain.Error

/** Why the server kept the account (web `DELETE_ACCOUNT_ERRORS`). */
sealed interface DeleteAccountError : Error {
    /** The password entered to confirm wasn't the account's. */
    data object WrongPassword : DeleteAccountError

    /** No password to confirm with, and the session is older than a day: sign in again first. */
    data object SignInAgain : DeleteAccountError

    data class Failed(val remote: DataError.Remote) : DeleteAccountError
}
