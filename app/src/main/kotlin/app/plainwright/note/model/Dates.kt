package app.plainwright.note.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** How a list names the day a note last changed. */
sealed interface DayLabel {
    data object Today : DayLabel
    data object Yesterday : DayLabel
    /** Earlier this year: shown without the year. */
    data class ThisYear(val date: LocalDate) : DayLabel
    /** Another year: shown with the year. */
    data class OtherYear(val date: LocalDate) : DayLabel
}

fun dayLabel(millis: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): DayLabel {
    val date = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return when {
        date == today -> DayLabel.Today
        date == today.minusDays(1) -> DayLabel.Yesterday
        date.year == today.year -> DayLabel.ThisYear(date)
        else -> DayLabel.OtherYear(date)
    }
}

/** Notes stay in the Trash for [KEEP_DAYS] days, then they are deleted for good. */
object Trash {
    const val KEEP_DAYS = 30
    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** Notes that went to the Trash before this moment are due to be deleted. */
    fun cutoff(now: Long): Long = now - KEEP_DAYS * DAY_MS

    /** Days until a note that went to the Trash at [deletedAt] is deleted, rounded up. */
    fun daysLeft(deletedAt: Long, now: Long): Int {
        val ms = deletedAt + KEEP_DAYS * DAY_MS - now
        return if (ms <= 0) 0 else ((ms + DAY_MS - 1) / DAY_MS).toInt().coerceAtMost(KEEP_DAYS)
    }
}
