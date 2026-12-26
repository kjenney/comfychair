package sh.hnet.comfychair.util

/**
 * The Gallery's and viewer's file fetches try more than once: the server is often busy when a file is asked for (a
 * generation finishing, its history being written), a connection hiccups, and a single try left the tile empty until
 * the next refresh. A fetch tries [MAX_ATTEMPTS] times, each pause twice the one before.
 */
object FetchRetry {
    /** The tries per fetch, the first one included. */
    const val MAX_ATTEMPTS = 3

    private const val BASE_DELAY_MS = 750L

    /** Whether another try is due after [attempts] failed ones. */
    fun shouldRetry(attempts: Int): Boolean = attempts < MAX_ATTEMPTS

    /** The pause after [failures] failed tries, before the next one: it doubles. */
    fun delayMsAfterFailure(failures: Int): Long = if (failures <= 0) 0L else BASE_DELAY_MS shl (failures - 1)
}