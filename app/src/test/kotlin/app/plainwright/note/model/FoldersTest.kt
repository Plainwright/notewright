package app.plainwright.note.model

import app.plainwright.note.data.Folder
import app.plainwright.note.data.Note
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FoldersTest {
    private fun folder(id: String, name: String, updated: Long = 1) = Folder(id, name, 1, updated)
    private fun note(id: String, folder: String?, updated: Long = 10) = Note(id, title = id, createdAt = 1, updatedAt = updated, folderId = folder)

    @Test
    fun aFolderShowsOnlyItsNotesAndSearchLooksInAll() {
        val notes = listOf(note("a", "work"), note("b", "home"), note("c", null))
        assertEquals(listOf("a"), arrange(notes, SortOrder.TITLE, null, "", folder = "work").map { it.id })
        assertEquals(listOf("a", "b", "c"), arrange(notes, SortOrder.TITLE, null, "").map { it.id })
        assertEquals(listOf("b"), arrange(notes, SortOrder.TITLE, null, "b", folder = "work").map { it.id })
    }

    @Test
    fun namesAreOrderedAndCantRepeat() {
        val folders = listOf(folder("1", "work"), folder("2", "Bills"), folder("3", "Zoo"))
        assertEquals(listOf("Bills", "work", "Zoo"), Folders.ordered(folders).map { it.name })
        assertTrue(Folders.isTaken(" WORK ", folders))
        assertFalse(Folders.isTaken("work", folders, except = "1"))
        assertFalse(Folders.isTaken("Wor", folders))
    }

    @Test
    fun backupsCarryFoldersAndRepeats() {
        val folders = listOf(folder("w", "Work", 5))
        val notes = listOf(note("a", "w").copy(reminderAt = 2_000_000_000_000, reminderRepeat = "month:1:31"), note("b", null))
        val read = Backup.read(Backup.write(notes, "0.3.0", 0, folders)) as ReadResult.Ok
        assertEquals(notes, read.notes)
        assertEquals(folders, read.folders)
    }

    @Test
    fun backupsFromBeforeFoldersStillOpen() {
        val old = """{"format":"plainwright-backup","formatVersion":1,"app":"notewright","notes":[{"id":"a","createdAt":1,"updatedAt":2}]}"""
        val read = Backup.read(old) as ReadResult.Ok
        assertNull(read.notes.single().folderId)
        // Restoring one never takes a note out of the folder it is in now.
        val plan = planRestore(listOf(note("a", "w", 1)), read.notes, 0, listOf(folder("w", "Work")), read.folders)
        assertEquals("w", plan.write.single().folderId)
    }

    @Test
    fun restoringBringsFoldersAndNeverMakesTwoOfOneName() {
        val phone = listOf(folder("mine", "Work"), folder("both", "Old name", 1))
        val backup = listOf(folder("theirs", "work"), folder("both", "New name", 2), folder("new", "Trips"))
        val plan = planRestore(
            emptyList(),
            listOf(note("a", "theirs"), note("b", "both"), note("c", "new"), note("d", "lost")),
            0, phone, backup,
        )
        assertEquals(listOf("New name", "Trips"), plan.folders.map { it.name })
        assertEquals(mapOf("a" to "mine", "b" to "both", "c" to "new", "d" to null), plan.write.associate { it.id to it.folderId })
    }

    @Test
    fun aRestoredRepeatingReminderMovesOnAndAPassedOneGoes() {
        val hour = 3_600_000L
        val now = 1_800_000_000_000
        val notes = listOf(
            note("daily", null).copy(reminderAt = now - hour, reminderRepeat = "day:1"),
            note("once", null).copy(reminderAt = now - hour),
        )
        val plan = planRestore(emptyList(), notes, now).write.associateBy { it.id }
        assertEquals(now + 23 * hour, plan.getValue("daily").reminderAt)
        assertEquals("day:1", plan.getValue("daily").reminderRepeat)
        assertNull(plan.getValue("once").reminderAt)
    }
}
