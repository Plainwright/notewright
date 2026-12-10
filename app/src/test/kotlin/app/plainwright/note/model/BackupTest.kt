package app.plainwright.note.model

import app.plainwright.note.data.Note
import app.plainwright.note.data.NoteKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class BackupTest {
    private val notes = listOf(
        Note("a", NoteKind.TEXT, "Ideas", "line one\n\"quoted\" and ünïcode ✓", color = 3, pinned = true, createdAt = 1, updatedAt = 10),
        Note("b", NoteKind.CHECKLIST, "Shopping", "[ ] Milk\n[x] Bread", createdAt = 2, updatedAt = 20, archived = true),
        Note("c", NoteKind.TEXT, "", "old", createdAt = 3, updatedAt = 30, deletedAt = 40),
    )

    @Test
    fun roundTripKeepsEveryNoteAndField() {
        val text = Backup.write(notes, "0.0.3", now = 1_765_324_800_000)
        val result = Backup.read(text)
        assertTrue(result is ReadResult.Ok)
        assertEquals(notes, (result as ReadResult.Ok).notes)
        assertTrue(text.contains("\"format\": \"plainwright-backup\""))
        assertTrue(text.contains("\"formatVersion\": 1"))
        assertTrue(text.contains("\"app\": \"notewright\""))
        assertTrue(text.contains("\"appVersion\": \"0.0.3\""))
        assertTrue(text.contains("\"exportedAt\": \"2025-12-10T00:00:00Z\""))
    }

    @Test
    fun fileNameHasTheDate() {
        assertEquals("NoteWright backup 2025-12-10.json", Backup.fileName(1_765_324_800_000, ZoneOffset.UTC))
    }

    @Test
    fun restoreAddsMissingNotesAndKeepsTheNewerCopy() {
        val phone = listOf(
            Note("a", title = "phone, older", createdAt = 1, updatedAt = 5),
            Note("b", title = "phone, newer", createdAt = 2, updatedAt = 50),
            Note("c", title = "same", createdAt = 3, updatedAt = 30),
            Note("x", title = "only on phone", createdAt = 4, updatedAt = 1),
        )
        val backup = listOf(
            Note("a", title = "backup, newer", createdAt = 1, updatedAt = 10),
            Note("b", title = "backup, older", createdAt = 2, updatedAt = 20),
            Note("c", title = "same", createdAt = 3, updatedAt = 30),
            Note("n", title = "new", createdAt = 5, updatedAt = 60, archived = true),
        )
        val plan = planRestore(phone, backup)
        assertEquals(1, plan.added)
        assertEquals(1, plan.updated)
        assertEquals(2, plan.unchanged)
        assertEquals(listOf("backup, newer", "new"), plan.write.map { it.title })
        // Restoring never deletes: "x" isn't in the backup and isn't touched.
        assertTrue(plan.write.none { it.id == "x" })
    }

    @Test
    fun restoringTheSameBackupTwiceChangesNothing() {
        val first = planRestore(emptyList(), notes)
        assertEquals(3, first.added)
        val second = planRestore(first.write, notes)
        assertEquals(RestorePlan(emptyList(), 0, 0, 3), second)
    }

    @Test
    fun rejectsFilesThatArentNoteWrightBackups() {
        assertEquals(ReadResult.NotABackup, Backup.read(""))
        assertEquals(ReadResult.NotABackup, Backup.read("not json at all"))
        assertEquals(ReadResult.NotABackup, Backup.read("[1, 2, 3]"))
        assertEquals(ReadResult.NotABackup, Backup.read("""{"notes": []}"""))
        assertEquals(ReadResult.NotABackup, Backup.read("""{"format": "something-else", "app": "notewright", "formatVersion": 1}"""))
        assertEquals(
            ReadResult.OtherApp("taskwright"),
            Backup.read("""{"format": "plainwright-backup", "formatVersion": 1, "app": "taskwright", "tasks": []}"""),
        )
        assertEquals(
            ReadResult.NewerFormat,
            Backup.read("""{"format": "plainwright-backup", "formatVersion": 2, "app": "notewright", "notes": []}"""),
        )
    }

    @Test
    fun damagedBackupsDontCrash() {
        val head = """"format": "plainwright-backup", "app": "notewright""""
        assertEquals(ReadResult.Damaged, Backup.read("""{$head}"""))
        assertEquals(ReadResult.Damaged, Backup.read("""{$head, "formatVersion": "one"}"""))
        assertEquals(ReadResult.Damaged, Backup.read("""{$head, "formatVersion": 1, "notes": "oops"}"""))
        assertEquals(ReadResult.Damaged, Backup.read("""{$head, "formatVersion": 1, "notes": [{"id": "a"}]}"""))
        // A backup cut short, for example by a full disk.
        assertEquals(ReadResult.Damaged, Backup.read("""{$head, "formatVersion": 1, "notes": ["""))
    }

    @Test
    fun readsWhatItCanAndSkipsWhatItDoesntKnow() {
        val text = """
            {"format": "plainwright-backup", "formatVersion": 1, "app": "notewright", "futureField": true,
             "notes": [
               {"id": "a", "kind": "drawing", "color": 99, "createdAt": 1, "updatedAt": 2, "mood": "happy"},
               {"id": "", "createdAt": 1, "updatedAt": 2},
               {"id": "b", "body": "older", "createdAt": 1, "updatedAt": 2},
               {"id": "b", "body": "newer", "createdAt": 1, "updatedAt": 3}
             ]}
        """.trimIndent()
        val notes = (Backup.read(text) as ReadResult.Ok).notes
        assertEquals(listOf("a", "b"), notes.map { it.id })
        assertEquals(NoteKind.TEXT, notes[0].kind)
        assertEquals(0, notes[0].color)
        assertEquals("newer", notes[1].body)
    }
}
