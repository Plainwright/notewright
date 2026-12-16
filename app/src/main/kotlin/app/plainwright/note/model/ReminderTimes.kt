package app.plainwright.note.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** How a reminder names its day: "Today", "Tomorrow", "Wed 23 Dec" or "Sun 3 Jan 2027". */
sealed interface ReminderDay {
    data object Today : ReminderDay
    data object Tomorrow : ReminderDay
    /** Another day this year (or a past day, for a reminder that is just going off): shown without the year. */
    data class ThisYear(val date: LocalDate) : ReminderDay
    /** A day in another year: shown with the year. */
    data class OtherYear(val date: LocalDate) : ReminderDay
}

fun reminderDay(at: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): ReminderDay {
    val date = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return when {
        date == today -> ReminderDay.Today
        date == today.plusDays(1) -> ReminderDay.Tomorrow
        date.year == today.year -> ReminderDay.ThisYear(date)
        else -> ReminderDay.OtherYear(date)
    }
}

/** The ready-made times the reminder sheet offers before "Pick a date and time". */
enum class QuickReminder { LATER_TODAY, TOMORROW, NEXT_WEEK }

data class ReminderChoice(val kind: QuickReminder, val at: Long)

object ReminderTimes {
    /** Morning reminders ring at 9:00, evening ones at 18:00. */
    val MORNING: LocalTime = LocalTime.of(9, 0)
    val EVENING: LocalTime = LocalTime.of(18, 0)

    /**
     * Later today at 18:00 (offered until 17:00, so it's at least an hour away), tomorrow at 9:00, and a week from
     * today at 9:00.
     */
    fun choices(now: Long, zone: ZoneId = ZoneId.systemDefault()): List<ReminderChoice> {
        val here = Instant.ofEpochMilli(now).atZone(zone)
        val today = here.toLocalDate()
        return buildList {
            if (here.toLocalTime() < EVENING.minusHours(1)) {
                add(ReminderChoice(QuickReminder.LATER_TODAY, at(today, EVENING, zone)))
            }
            add(ReminderChoice(QuickReminder.TOMORROW, at(today.plusDays(1), MORNING, zone)))
            add(ReminderChoice(QuickReminder.NEXT_WEEK, at(today.plusDays(7), MORNING, zone)))
        }
    }

    /** [time] on [date] on this phone's clock. A time skipped when the clocks go forward moves on by the gap. */
    fun at(date: LocalDate, time: LocalTime, zone: ZoneId = ZoneId.systemDefault()): Long =
        date.atTime(time).atZone(zone).toInstant().toEpochMilli()

    /** Where the date and time pickers start: the note's reminder, or else the next full hour. */
    fun suggested(current: Long?, now: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDateTime {
        if (current != null && current > now) return Instant.ofEpochMilli(current).atZone(zone).toLocalDateTime()
        return Instant.ofEpochMilli(now).atZone(zone).toLocalDateTime().truncatedTo(ChronoUnit.HOURS).plusHours(1)
    }
}

/**
 * When NoteWright asks Android to wake it for a reminder.
 *
 * With an exact alarm (always on Android 9 to 11; on Android 12 and newer while "Alarms & reminders" is allowed for
 * NoteWright, which Android 12 and 13 do by themselves) that is simply the reminder's time.
 *
 * Without one, Android delivers an alarm late by up to three quarters of the time left until it, at least 10 and
 * at most 60 minutes. So a reminder next week would come up to an hour late. Instead NoteWright first wakes at a
 * time chosen so that even the latest delivery lands before the reminder, plans again from there, and sets the last
 * alarm once the reminder is under [FINAL_LEAD] away, when Android may be at most 10 minutes late.
 */
object ReminderSchedule {
    private const val MINUTE = 60_000L

    /** From this close, the last alarm is set for the reminder's own time. */
    const val FINAL_LEAD = 13 * MINUTE

    /** An early wake must land at least this long before the reminder. */
    const val MARGIN = 2 * MINUTE

    private const val MIN_WINDOW = 10 * MINUTE
    private const val MAX_WINDOW = 60 * MINUTE

    /** A reminder this close counts as due, so a wake a moment early still shows it. */
    const val DUE_WITHIN = 1_000L

    fun isDue(now: Long, at: Long): Boolean = at - now <= DUE_WITHIN

    /** The latest Android may deliver an alarm that isn't exact, asked for at [now] to go off at [wake]. */
    fun latestDelivery(now: Long, wake: Long): Long {
        val futurity = (wake - now).coerceAtLeast(0)
        return wake + (futurity * 3 / 4).coerceIn(MIN_WINDOW, MAX_WINDOW)
    }

    /** The time to wake for a reminder at [at], asked at [now]; [exact] when Android allows exact alarms. */
    fun nextWake(now: Long, at: Long, exact: Boolean): Long {
        if (at <= now) return now
        if (exact || at - now <= FINAL_LEAD) return at
        // The wake must be delivered by `at - MARGIN` at the latest; find the latest wake for which that holds.
        val room = at - MARGIN - now
        val lead = when {
            // Far off: Android may be an hour late at most.
            room >= 80 * MINUTE + MAX_WINDOW -> room - MAX_WINDOW
            // Three quarters of the lead, at least 10 minutes: lead * 7/4 must fit in the room.
            room >= MIN_WINDOW * 7 / 3 -> room * 4 / 7
            // Close: Android may be 10 minutes late.
            else -> room - MIN_WINDOW
        }
        return now + lead.coerceAtLeast(0)
    }
}
