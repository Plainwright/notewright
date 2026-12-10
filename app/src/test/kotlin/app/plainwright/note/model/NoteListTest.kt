package app.plainwright.note.model

import app.plainwright.note.data.Note
import app.plainwright.note.data.NoteKind
import org.junit.Assert.assertEquals
import org.junit.Test

class NoteListTest {
    private fun note(id: String, title: String = "", body: String = "", created: Long = 0, updated: Long = 0,
                     color: Int = 0, pinned: Boolean = false, kind: NoteKind = NoteKind.TEXT) =
        Note(id, kind, title, body, color, pinned, created, updated)

    private val notes = listOf(
        note("a", title = "banana", created = 1, updated = 30, color = 3),
        note("b", title = "Apple", created = 2, updated = 10),
        note("c", body = "cherry pie\nwith cream", created = 3, updated = 20, color = 1),
        note("d", title = "", body = "", created = 4, updated = 5),
        note("e", title = "Shopping", body = "[ ] Milk\n[x] Dates", created = 5, updated = 1, kind = NoteKind.CHECKLIST),
    )

    @Test
    fun pinnedNotesComeFirst() {
        val pinned = notes.map { if (it.id == "e") it.copy(pinned = true) else it }
        assertEquals(listOf("e", "a", "c", "b", "d"), arrange(pinned, SortOrder.CHANGED, null, "").map { it.id })
    }

    @Test
    fun everySortOrderWorks() {
        assertEquals(listOf("a", "c", "b", "d", "e"), arrange(notes, SortOrder.CHANGED, null, "").map { it.id })
        assertEquals(listOf("e", "d", "c", "b", "a"), arrange(notes, SortOrder.CREATED, null, "").map { it.id })
        // A to Z by what the list shows; untitled notes go last.
        assertEquals(listOf("b", "a", "c", "e", "d"), arrange(notes, SortOrder.TITLE, null, "").map { it.id })
        // By colour, notes without a colour last.
        assertEquals(listOf("c", "a", "b", "d", "e"), arrange(notes, SortOrder.COLOR, null, "").map { it.id })
    }

    @Test
    fun colourFilterAndSearch() {
        assertEquals(listOf("c"), arrange(notes, SortOrder.CHANGED, 1, "").map { it.id })
        assertEquals(listOf("c"), arrange(notes, SortOrder.CHANGED, null, " CREAM ").map { it.id })
        // Search reads checklist words, not the tick marks.
        assertEquals(listOf("e"), arrange(notes, SortOrder.CHANGED, null, "milk").map { it.id })
        assertEquals(emptyList<String>(), arrange(notes, SortOrder.CHANGED, null, "[x]").map { it.id })
    }

    @Test
    fun archivedNotesOnlyShowInTheArchive() {
        val withArchived = notes.map { if (it.id == "c" || it.id == "e") it.copy(archived = true) else it }
        assertEquals(listOf("a", "b", "d"), arrange(withArchived, SortOrder.CHANGED, null, "").map { it.id })
        // Not in search either.
        assertEquals(emptyList<String>(), arrange(withArchived, SortOrder.CHANGED, null, "cream").map { it.id })
        assertEquals(listOf("c", "e"), arrange(withArchived, SortOrder.CHANGED, null, "", archived = true).map { it.id })
        // A trashed note shows in neither list.
        val trashed = withArchived.map { if (it.id == "c") it.copy(deletedAt = 99) else it }
        assertEquals(listOf("e"), arrange(trashed, SortOrder.CHANGED, null, "", archived = true).map { it.id })
    }

    @Test
    fun untitledNotesUseTheirFirstLine() {
        val c = notes.first { it.id == "c" }
        assertEquals("cherry pie", c.displayTitle())
        assertEquals("with cream", c.previewText())
        assertEquals("Milk\nDates", notes.first { it.id == "e" }.plainText())
    }
}
