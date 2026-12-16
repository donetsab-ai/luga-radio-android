package lradio.app.network

import kotlin.math.max

/**
 * TOP40 scoring rules (matched to site logic in top40.php).
 *
 * Base file line: title|votes|unix|style|
 *
 * - months = floor( max(0, now - unix) / 2592000 )  // 30 days
 * - score = votes - (1 * months)
 * - if months <= 2 : score += 3  (new bonus)
 *
 * IMPORTANT: score may be negative (we do not clamp it).
 */
object Top40Scoring {

    private const val SECONDS_IN_MONTH: Long = 2_592_000L // 30 days
    // Site logic (top40.php): date weight penalty per month.
    private const val PENALTY_PER_MONTH: Int = 1
    private const val NEW_MONTHS_LIMIT: Int = 2
    private const val NEW_BONUS: Int = 3

    fun monthsSinceAdded(dateAddedUnix: Long, nowUnix: Long): Int {
        val age = max(0L, nowUnix - dateAddedUnix)
        return (age / SECONDS_IN_MONTH).toInt()
    }

    fun score(votes: Int, dateAddedUnix: Long?, nowUnix: Long = System.currentTimeMillis() / 1000): Int {
        val ts = dateAddedUnix ?: return votes
        if (ts <= 0L) return votes

        val months = monthsSinceAdded(ts, nowUnix)
        var s = votes - (PENALTY_PER_MONTH * months)
        if (months <= NEW_MONTHS_LIMIT) {
            s += NEW_BONUS
        }
        return s
    }
}
