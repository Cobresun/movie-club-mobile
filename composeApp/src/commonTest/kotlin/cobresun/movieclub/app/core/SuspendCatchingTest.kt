package cobresun.movieclub.app.core

import cobresun.movieclub.app.core.domain.runSuspendCatching
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SuspendCatchingTest {
    @Test
    fun returnsValueOrFailure() = runTest {
        assertEquals(3, runSuspendCatching { 1 + 2 }.getOrNull())
        assertIs<IllegalStateException>(runSuspendCatching { error("disk full") }.exceptionOrNull())
    }

    @Test
    fun aCancelledCallerStopsInsteadOfCarryingOn() = runTest {
        var carriedOn = false
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            runSuspendCatching { awaitCancellation() }
            carriedOn = true
        }
        job.cancel()
        job.join()
        assertTrue(job.isCancelled)
        assertFalse(carriedOn)
    }

    @Test
    fun anInnerTimeoutIsAFailureNotACancellation() = runTest {
        val result = runSuspendCatching { withTimeout(10) { awaitCancellation() } }
        assertIs<CancellationException>(result.exceptionOrNull())
    }
}
