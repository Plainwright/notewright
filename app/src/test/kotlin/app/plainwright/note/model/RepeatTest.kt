package app.plainwright.note.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class RepeatTest {
    private val addis = ZoneId.of("Africa/Addis_Ababa")
    private val berlin = ZoneId.of("Europe/Berlin")

    private fun ms(text: String, zone: ZoneId = addis) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    private fun next(unit: RepeatUnit, at: String, now: String, zone: ZoneId = addis): String {
        val rule = Repeat.starting(unit, 1, LocalDateTime.parse(at).toLocalDate())
        return java.time.Instant.ofEpochMilli(rule.nextAfter(ms(at, zone), ms(now, zone), zone)).atZone(zone).toLocalDateTime().toString()
    }

    @Test
    fun ringsAgainAtTheSameTime() {
        assertEquals("2026-12-23T09:00", next(RepeatUnit.DAY, "2026-12-22T09:00", "2026-12-22T09:00"))
        assertEquals("2026-12-29T09:00", next(RepeatUnit.WEEK, "2026-12-22T09:00", "2026-12-22T09:00"))
        assertEquals("2027-01-22T09:00", next(RepeatUnit.MONTH, "2026-12-22T09:00", "2026-12-22T09:00"))
        assertEquals("2027-12-22T09:00", next(RepeatUnit.YEAR, "2026-12-22T09:00", "2026-12-22T09:00"))
    }

    @Test
    fun weekdaysSkipTheWeekend() {
        // 25 Dec 2026 is a Friday.
        assertEquals("2026-12-28T07:30", next(RepeatUnit.WEEKDAY, "2026-12-25T07:30", "2026-12-25T07:30"))
        assertEquals(LocalDate.of(2026, 12, 28), Repeat.weekdayOnOrAfter(LocalDate.of(2026, 12, 26)))
    }

    @Test
    fun aMomentEarlyStillMovesOn() {
        // Android may wake NoteWright up to a second before the time; that ring must not come twice.
        val at = ms("2026-12-22T09:00")
        assertEquals(ms("2026-12-23T09:00"), Repeat(RepeatUnit.DAY).nextAfter(at, at - 1_000, addis))
    }

    @Test
    fun missedOnesAreSkippedButNotOneStillToComeToday() {
        assertEquals("2026-12-30T18:00", next(RepeatUnit.DAY, "2026-12-22T18:00", "2026-12-30T10:00"))
        assertEquals("2026-12-31T18:00", next(RepeatUnit.DAY, "2026-12-22T18:00", "2026-12-30T18:00"))
        assertEquals("2027-01-05T18:00", next(RepeatUnit.WEEK, "2026-12-22T18:00", "2026-12-30T10:00"))
        assertEquals("2036-12-22T18:00", next(RepeatUnit.DAY, "2006-12-22T18:00", "2036-12-22T10:00"))
    }

    @Test
    fun theThirtyFirstFallsBackAndComesBack() {
        val rule = Repeat(RepeatUnit.MONTH, 1, 31)
        val feb = rule.nextAfter(ms("2027-01-31T09:00"), ms("2027-01-31T09:00"), addis)
        assertEquals(ms("2027-02-28T09:00"), feb)
        assertEquals(ms("2027-03-31T09:00"), rule.nextAfter(feb, feb, addis))
    }

    @Test
    fun theClockTimeStaysWhenTheClocksChange() {
        // Clocks go forward in Berlin on 28 March 2027.
        assertEquals("2027-03-28T09:00", next(RepeatUnit.DAY, "2027-03-27T09:00", "2027-03-27T09:00", berlin))
        // 02:30 doesn't exist that night: it rings at 03:30, and at 02:30 again the day after.
        assertEquals("2027-03-28T03:30", next(RepeatUnit.DAY, "2027-03-27T02:30", "2027-03-27T02:30", berlin))
    }

    @Test
    fun rulesReadBackAndNonsenseIsNoRepeat() {
        for (rule in listOf(Repeat(RepeatUnit.DAY), Repeat(RepeatUnit.WEEKDAY), Repeat(RepeatUnit.WEEK, 2), Repeat(RepeatUnit.YEAR, 1, 29))) {
            assertEquals(rule, Repeat.parse(rule.encode()))
        }
        for (text in listOf(null, "", "often", "week:x", "week:0", "month:1:40")) assertNull(Repeat.parse(text))
    }
}
