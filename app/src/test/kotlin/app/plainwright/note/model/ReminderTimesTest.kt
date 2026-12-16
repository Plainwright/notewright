package app.plainwright.note.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

class ReminderTimesTest {
    private val utc = ZoneOffset.UTC
    private val minute = 60_000L

    private fun at(text: String, zone: ZoneId = utc): Long = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun namesTheDay() {
        val now = at("2026-12-16T10:00")
        assertEquals(ReminderDay.Today, reminderDay(at("2026-12-16T23:59"), now, utc))
        assertEquals(ReminderDay.Tomorrow, reminderDay(at("2026-12-17T00:00"), now, utc))
        assertEquals(ReminderDay.ThisYear(LocalDate.of(2026, 12, 23)), reminderDay(at("2026-12-23T09:00"), now, utc))
        assertEquals(ReminderDay.OtherYear(LocalDate.of(2027, 1, 3)), reminderDay(at("2027-01-03T09:00"), now, utc))
    }

    @Test
    fun quickChoicesInTheMorning() {
        val choices = ReminderTimes.choices(at("2026-12-16T10:30"), utc)
        assertEquals(
            listOf(
                ReminderChoice(QuickReminder.LATER_TODAY, at("2026-12-16T18:00")),
                ReminderChoice(QuickReminder.TOMORROW, at("2026-12-17T09:00")),
                ReminderChoice(QuickReminder.NEXT_WEEK, at("2026-12-23T09:00")),
            ),
            choices,
        )
    }

    @Test
    fun laterTodayIsOfferedOnlyUntilFive() {
        val kinds = { time: String -> ReminderTimes.choices(at(time), utc).map { it.kind } }
        assertEquals(QuickReminder.LATER_TODAY, kinds("2026-12-16T16:59").first())
        assertEquals(listOf(QuickReminder.TOMORROW, QuickReminder.NEXT_WEEK), kinds("2026-12-16T17:00"))
        assertEquals(listOf(QuickReminder.TOMORROW, QuickReminder.NEXT_WEEK), kinds("2026-12-16T23:30"))
    }

    @Test
    fun choicesAreOnThePhonesClockAcrossASummerTimeChange() {
        // Europe moved its clocks forward on 29 March 2026: "tomorrow at 9" is still 9:00 on the clock.
        val berlin = ZoneId.of("Europe/Berlin")
        val choices = ReminderTimes.choices(at("2026-03-28T20:00", berlin), berlin)
        assertEquals(at("2026-03-29T09:00", berlin), choices.single { it.kind == QuickReminder.TOMORROW }.at)
        // 2:30 doesn't exist that night; it moves on to 3:30.
        assertEquals(at("2026-03-29T03:30", berlin), ReminderTimes.at(LocalDate.of(2026, 3, 29), LocalTime.of(2, 30), berlin))
    }

    @Test
    fun pickerStartsAtTheReminderOrTheNextFullHour() {
        val now = at("2026-12-16T10:20")
        assertEquals(LocalDateTime.parse("2026-12-16T11:00"), ReminderTimes.suggested(null, now, utc))
        assertEquals(LocalDateTime.parse("2026-12-17T00:00"), ReminderTimes.suggested(null, at("2026-12-16T23:40"), utc))
        assertEquals(LocalDateTime.parse("2026-12-20T08:15"), ReminderTimes.suggested(at("2026-12-20T08:15"), now, utc))
        // A reminder that has just gone off doesn't count.
        assertEquals(LocalDateTime.parse("2026-12-16T11:00"), ReminderTimes.suggested(at("2026-12-16T09:00"), now, utc))
    }

    @Test
    fun exactAlarmsWakeAtTheReminder() {
        val now = at("2026-12-16T10:00")
        val later = at("2026-12-23T09:00")
        assertEquals(later, ReminderSchedule.nextWake(now, later, exact = true))
        // A reminder already due wakes straight away.
        assertEquals(now, ReminderSchedule.nextWake(now, now - minute, exact = true))
        assertEquals(now, ReminderSchedule.nextWake(now, now - minute, exact = false))
    }

    @Test
    fun aCloseReminderIsSetForItsOwnTime() {
        val now = at("2026-12-16T10:00")
        val soon = now + ReminderSchedule.FINAL_LEAD
        assertEquals(soon, ReminderSchedule.nextWake(now, soon, exact = false))
        // Android may then be 10 minutes late at most.
        assertTrue(ReminderSchedule.latestDelivery(now, soon) <= soon + 10 * minute)
    }

    @Test
    fun anEarlyWakeAlwaysLandsBeforeTheReminder() {
        val now = at("2026-12-16T10:00")
        val leads = (14L..600L).map { it * minute } + listOf(24 * 60 * minute, 7 * 24 * 60 * minute, 365L * 24 * 60 * minute)
        for (lead in leads) {
            val reminder = now + lead
            val wake = ReminderSchedule.nextWake(now, reminder, exact = false)
            assertTrue("lead $lead: wake after now", wake > now)
            assertTrue("lead $lead: wake before the reminder", wake < reminder)
            assertTrue(
                "lead $lead: latest delivery before the reminder",
                ReminderSchedule.latestDelivery(now, wake) <= reminder - ReminderSchedule.MARGIN,
            )
        }
    }

    @Test
    fun earlyWakesReachTheReminderInAFewSteps() {
        // However Android delivers each wake, early or late, the last alarm is set within a few wakes.
        for (late in listOf(false, true)) {
            for (lead in listOf(14 * minute, 90 * minute, 24 * 60 * minute, 30L * 24 * 60 * minute)) {
                var now = at("2026-12-16T10:00")
                val reminder = now + lead
                var steps = 0
                while (true) {
                    val wake = ReminderSchedule.nextWake(now, reminder, exact = false)
                    if (wake == reminder) break
                    now = if (late) ReminderSchedule.latestDelivery(now, wake) else wake
                    assertFalse("late=$late lead=$lead: due before the last alarm", ReminderSchedule.isDue(now, reminder))
                    steps++
                    assertTrue("late=$late lead=$lead: $steps steps", steps <= 5)
                }
                assertTrue(ReminderSchedule.latestDelivery(now, reminder) <= reminder + 10 * minute)
            }
        }
    }

    @Test
    fun aWakeAMomentEarlyCountsAsDue() {
        val reminder = at("2026-12-16T10:00")
        assertTrue(ReminderSchedule.isDue(reminder - 500, reminder))
        assertTrue(ReminderSchedule.isDue(reminder + minute, reminder))
        assertFalse(ReminderSchedule.isDue(reminder - 5_000, reminder))
    }
}
