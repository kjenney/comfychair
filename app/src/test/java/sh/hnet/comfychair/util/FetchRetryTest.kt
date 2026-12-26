package sh.hnet.comfychair.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Gallery's fetches try more than once, with a pause that doubles; the tiles' own retries follow the same policy. */
class FetchRetryTest {

    @Test
    fun retries_upToMaxAttempts() {
        assertTrue(FetchRetry.shouldRetry(1))
        assertTrue(FetchRetry.shouldRetry(FetchRetry.MAX_ATTEMPTS - 1))
        assertFalse(FetchRetry.shouldRetry(FetchRetry.MAX_ATTEMPTS))
    }

    @Test
    fun pause_doublesAfterEachFailure() {
        assertEquals(0L, FetchRetry.delayMsAfterFailure(0))
        assertEquals(750L, FetchRetry.delayMsAfterFailure(1))
        assertEquals(1500L, FetchRetry.delayMsAfterFailure(2))
    }
}