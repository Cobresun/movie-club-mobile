package cobresun.movieclub.app.core.domain

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * [runCatching] for suspend code. Plain `runCatching` also catches the [kotlinx.coroutines.CancellationException]
 * of a cancelled caller, which then carries on as if the block had merely failed. This rethrows
 * when *our* coroutine was cancelled, and still returns a failure for a cancellation that isn't
 * ours (an inner `withTimeout`, Ktor's request timeout).
 */
suspend inline fun <T> runSuspendCatching(block: () -> T): kotlin.Result<T> = try {
    kotlin.Result.success(block())
} catch (e: Throwable) {
    currentCoroutineContext().ensureActive()
    kotlin.Result.failure(e)
}
