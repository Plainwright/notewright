package app.plainwright.note.widget

import app.plainwright.note.data.Note
import app.plainwright.note.data.NoteKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetContentTest {
    private fun note(title: String = "", body: String = "", kind: NoteKind = NoteKind.TEXT, color: Int = 0,
                     deletedAt: Long? = null) =
        Note("n", kind, title, body, color, false, 0, 0, deletedAt)

    @Test
    fun aWidgetWithoutANoteAsksForOne() {
        assertEquals(WidgetContent.Choose, WidgetContent.of(null, chosen = false))
    }

    @Test
    fun aNoteDeletedForGoodLetsYouPickAnother() {
        assertEquals(WidgetContent.Gone, WidgetContent.of(null, chosen = true))
    }

    @Test
    fun aTrashedNoteSaysSoWithItsTitle() {
        assertEquals(WidgetContent.Trashed("Plans"), WidgetContent.of(note("Plans", "x", deletedAt = 5), chosen = true))
    }

    @Test
    fun withTheLockOnANoteShowsOnlyItsColour() {
        assertEquals(WidgetContent.Locked("n", 4), WidgetContent.of(note("Plans", "Paint", color = 4), chosen = true, locked = true))
    }

    @Test
    fun withTheLockOnATrashedNoteHidesItsTitle() {
        assertEquals(WidgetContent.Trashed(null), WidgetContent.of(note("Plans", "x", deletedAt = 5), chosen = true, locked = true))
    }

    @Test
    fun withTheLockOnAWidgetWithoutANoteStillAsksForOne() {
        assertEquals(WidgetContent.Choose, WidgetContent.of(null, chosen = false, locked = true))
        assertEquals(WidgetContent.Gone, WidgetContent.of(null, chosen = true, locked = true))
    }

    @Test
    fun aNoteShowsItsTitleLinesAndColour() {
        assertEquals(
            WidgetContent.Show("n", "Plans", listOf(WidgetLine("Paint"), WidgetLine("Fence")), 4),
            WidgetContent.of(note("Plans", "Paint\nFence", color = 4), chosen = true),
        )
    }

    @Test
    fun aNoteWithoutTitleUsesItsFirstLineOnce() {
        assertEquals(
            WidgetContent.Show("n", "Paint", listOf(WidgetLine("Fence")), 0),
            WidgetContent.of(note(body = "Paint\nFence"), chosen = true),
        )
        assertEquals(
            WidgetContent.Show("n", "Paint", emptyList(), 0),
            WidgetContent.of(note(body = "Paint"), chosen = true),
        )
    }

    @Test
    fun aChecklistShowsOpenItemsFirstThenTickedOnes() {
        val list = note("Shop", "[x] Bread\n[ ] Milk\n[ ] \n[ ] Tea", kind = NoteKind.CHECKLIST)
        assertEquals(
            WidgetContent.Show(
                "n",
                "Shop",
                listOf(WidgetLine("Milk", false), WidgetLine("Tea", false), WidgetLine("Bread", true)),
                0,
            ),
            WidgetContent.of(list, chosen = true),
        )
    }

    @Test
    fun aLongNoteIsCutToWhatAWidgetCanShow() {
        val many = WidgetContent.of(note("Long", (1..500).joinToString("\n") { "line $it" }), chosen = true)
        assertEquals(WidgetContent.MAX_LINES, (many as WidgetContent.Show).lines.size)

        val wide = WidgetContent.of(note("Wide", "x".repeat(50_000)), chosen = true) as WidgetContent.Show
        assertEquals(1, wide.lines.size)
        assertEquals(WidgetContent.MAX_LINE_CHARS, wide.lines.single().text.length)

        val heavy = WidgetContent.of(note("Heavy", List(100) { "y".repeat(1_000) }.joinToString("\n")), chosen = true)
        assertTrue((heavy as WidgetContent.Show).lines.sumOf { it.text.length } <= WidgetContent.MAX_CHARS + 1_000)
    }

    @Test
    fun aLongChecklistKeepsAllItsItemsToScrollThrough() {
        val list = note("Shop", (1..120).joinToString("\n") { "[ ] item $it" }, kind = NoteKind.CHECKLIST)
        assertEquals(120, (WidgetContent.of(list, chosen = true) as WidgetContent.Show).lines.size)
    }

    @Test
    fun aLockedNoteGivesTheWidgetNoLines() {
        val secret = note("Gifts", "[ ] Scarf", kind = NoteKind.CHECKLIST).copy(locked = true)
        assertEquals(WidgetContent.Locked("n", 0), WidgetContent.of(secret, chosen = true))
    }
}
