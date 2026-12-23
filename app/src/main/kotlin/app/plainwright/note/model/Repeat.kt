package app.plainwright.note.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** What a repeating reminder repeats by. */
enum class RepeatUnit(val key: String) {
    DAY("day"),
    /** Monday to Friday; Saturday and Sunday are skipped. */
    WEEKDAY("weekday"),
    WEEK("week"),
    MONTH("month"),
    YEAR("year"),
}

/**
 * How a reminder repeats: every [every] days, weekdays, weeks, months or years, counted from its day. NoteWright offers
 * every 1 of each; the rule is the one TaskWright uses, so a backup reads the same.
 *
 * [anchorDay] is the day of the month the reminder was set on, for months and years. One set on the 31st moves to the
 * last day of shorter months (Feb 28, Apr 30) and back to the 31st when the month has one; one set on Feb 29 is on
 * Feb 28 in other years. It is ignored for days, weekdays and weeks.
 *
 * Stored as text, such as `week:2` or `month:1:31`, so the database needs only one column.
 */
data class Repeat(val unit: RepeatUnit, val every: Int = 1, val anchorDay: Int = 1) {
    init {
        require(every in 1..MAX_EVERY) { "every must be 1 to $MAX_EVERY" }
        require(anchorDay in 1..31) { "anchorDay must be 1 to 31" }
    }

    fun encode(): String = when (unit) {
        RepeatUnit.MONTH, RepeatUnit.YEAR -> "${unit.key}:$every:$anchorDay"
        else -> "${unit.key}:$every"
    }

    /** The same rule, counted from [date]: a month or year repeat keeps that day of the month from now on. */
    fun anchoredTo(date: LocalDate): Repeat = copy(anchorDay = date.dayOfMonth)

    /** One step on from [date]. Months and years land on [anchorDay], or the month's last day when it is shorter. */
    fun step(date: LocalDate): LocalDate = when (unit) {
        RepeatUnit.DAY -> date.plusDays(every.toLong())
        RepeatUnit.WEEK -> date.plusWeeks(every.toLong())
        RepeatUnit.WEEKDAY -> {
            var d = date
            repeat(every) { d = nextWeekday(d) }
            d
        }
        RepeatUnit.MONTH -> onAnchor(date.withDayOfMonth(1).plusMonths(every.toLong()))
        RepeatUnit.YEAR -> onAnchor(date.withDayOfMonth(1).plusYears(every.toLong()))
    }

    private fun onAnchor(firstOfMonth: LocalDate): LocalDate =
        firstOfMonth.withDayOfMonth(minOf(anchorDay, firstOfMonth.lengthOfMonth()))

    /** The first date in the pattern after [due], and after [today] too, so dates that were missed are skipped. */
    fun next(due: LocalDate, today: LocalDate): LocalDate {
        val after = if (due.isAfter(today)) due else today
        var d = due
        // Whole steps can be skipped at once for days and weeks, so a task years late doesn't loop for long.
        val days = when (unit) {
            RepeatUnit.DAY -> every.toLong()
            RepeatUnit.WEEK -> 7L * every
            else -> 0L
        }
        if (days > 0) {
            val behind = ChronoUnit.DAYS.between(d, after)
            if (behind > days) d = d.plusDays((behind / days - 1) * days)
        }
        do {
            d = step(d)
        } while (!d.isAfter(after))
        return d
    }

    /**
     * When a reminder that was due at [at] rings again: at the same time of day, on the first date in the pattern still
     * to come at [now]. Ones missed while the phone was off are skipped, but one still to come today is not.
     */
    fun nextAfter(at: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
        val due = Instant.ofEpochMilli(at).atZone(zone)
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        var date = next(due.toLocalDate(), today.minusDays(1))
        while (ReminderTimes.at(date, due.toLocalTime(), zone) <= now) date = step(date)
        return ReminderTimes.at(date, due.toLocalTime(), zone)
    }

    companion object {
        const val MAX_EVERY = 99

        /** Reads a stored rule; anything it doesn't understand means no repeat, never a crash. */
        fun parse(text: String?): Repeat? {
            if (text.isNullOrBlank()) return null
            val parts = text.split(':')
            val unit = RepeatUnit.entries.firstOrNull { it.key == parts[0] } ?: return null
            // A missing part takes its default; a part that's there but isn't a number spoils the rule.
            val every = parts.getOrNull(1)?.let { it.toIntOrNull() ?: return null } ?: 1
            val anchor = parts.getOrNull(2)?.let { it.toIntOrNull() ?: return null } ?: 1
            if (every !in 1..MAX_EVERY || anchor !in 1..31) return null
            return Repeat(unit, every, anchor)
        }

        /** A new rule starting on [date]. */
        fun starting(unit: RepeatUnit, every: Int, date: LocalDate): Repeat = Repeat(unit, every, date.dayOfMonth)

        fun isWeekend(date: LocalDate): Boolean = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY

        /** [date] itself if it's a weekday, else the Monday after. */
        fun weekdayOnOrAfter(date: LocalDate): LocalDate = if (isWeekend(date)) nextWeekday(date) else date

        private fun nextWeekday(date: LocalDate): LocalDate {
            var d = date.plusDays(1)
            while (isWeekend(d)) d = d.plusDays(1)
            return d
        }
    }
}
