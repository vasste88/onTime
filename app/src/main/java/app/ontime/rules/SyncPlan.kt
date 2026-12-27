package app.ontime.rules

/** Determines how often departures are fetched: with every tick shortly before the leave time, less often otherwise. */
object SyncPlan {
    /** Slightly below the 30-second tick to allow for jitter. */
    const val NEAR_S = 25L
    const val SOON_S = 55L
    const val FAR_S = 115L

    /** Waiting time after the first, second and further failures in a row, so that a struggling server is not flooded. */
    private val RETRY_S = listOf(NEAR_S, SOON_S, FAR_S)

    /** Seconds until the next update, based on the time left until leaving. */
    fun intervalS(b: Board): Long {
        val leaveIn = catchable(b, b.updated).minOfOrNull { (it.leaveAt ?: it.dep.t) - b.updated } ?: return FAR_S
        return when {
            leaveIn <= 10 * 60 -> NEAR_S
            leaveIn <= 20 * 60 -> SOON_S
            else -> FAR_S
        }
    }

    /** Whether a board has to be updated. */
    fun due(b: Board?, now: Long): Boolean = when {
        b == null -> true
        b.error == null -> now - b.updated >= intervalS(b)
        // Without a connection no request reaches BKK, so the next tick may try again
        else -> b.fails == 0 || now - b.tried >= RETRY_S[minOf(b.fails, RETRY_S.size) - 1]
    }

    /** Whether any card has to be updated. */
    fun anyDue(favs: List<Favorite>, boards: Map<String, Board>, now: Long): Boolean = favs.any { due(boards[it.id], now) }
}
