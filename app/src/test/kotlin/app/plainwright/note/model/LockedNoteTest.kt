package app.plainwright.note.model

import app.plainwright.note.data.Note
import app.plainwright.note.widget.WidgetContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LockedNoteTest {
    private val note = Note("n", title = "", body = "secret words", color = 3, createdAt = 1, updatedAt = 5, locked = true)

    @Test
    fun nothingOfALockedNoteShowsOutsideIt() {
        assertEquals("", note.displayTitle())
        assertEquals("", note.previewText())
        assertEquals("Bank", note.copy(title = "Bank").displayTitle())
        assertEquals(WidgetContent.Locked("n", 3), WidgetContent.of(note, chosen = true))
        assertEquals(WidgetContent.Trashed(null), WidgetContent.of(note.copy(deletedAt = 9), chosen = true))
    }

    @Test
    fun searchFindsItByItsTitleOnly() {
        fun found(note: Note, query: String) = arrange(listOf(note), SortOrder.CHANGED, null, query).isNotEmpty()
        assertEquals(false, found(note, "secret"))
        assertTrue(found(note.copy(title = "Bank"), "bank"))
        assertTrue(found(note.copy(locked = false), "secret"))
    }

    @Test
    fun backupsKeepTheLockAndTheFormatting() {
        val notes = listOf(note, note.copy(id = "m", locked = false, marks = "b0-6"))
        assertEquals(notes, (Backup.read(Backup.write(notes, "0.4.0", 0)) as ReadResult.Ok).notes)
    }

    @Test
    fun aRestoreNeverUnlocksANote() {
        val newer = note.copy(locked = false, updatedAt = 50, body = "newer")
        val write = planRestore(listOf(note), listOf(newer)).write.single()
        assertEquals("newer", write.body)
        assertTrue(write.locked)
    }
}
