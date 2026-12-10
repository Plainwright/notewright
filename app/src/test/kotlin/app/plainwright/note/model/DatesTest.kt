package app.plainwright.note.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class DatesTest {
    private val zone: ZoneId = ZoneOffset.UTC
    private fun at(date: String, hour: Int = 12) = LocalDate.parse(date).atTime(hour, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    private val now = at("2026-12-10", 9)

    @Test
    fun daysAreNamedTheWayPeopleSayThem() {
        assertEquals(DayLabel.Today, dayLabel(at("2026-12-10", 0), now, zone))
        assertEquals(DayLabel.Yesterday, dayLabel(at("2026-12-09", 23), now, zone))
        assertEquals(DayLabel.ThisYear(LocalDate.parse("2026-03-01")), dayLabel(at("2026-03-01"), now, zone))
        assertEquals(DayLabel.OtherYear(LocalDate.parse("2025-12-31")), dayLabel(at("2025-12-31"), now, zone))
    }

    @Test
    fun trashKeepsNotesThirtyDays() {
        val day = 24L * 60 * 60 * 1000
        assertEquals(30, Trash.daysLeft(now, now))
        assertEquals(30, Trash.daysLeft(now - 1, now))
        assertEquals(1, Trash.daysLeft(now - 29 * day - 1, now))
        assertEquals(0, Trash.daysLeft(now - 30 * day, now))
        assertEquals(now - 30 * day, Trash.cutoff(now))
    }
}
