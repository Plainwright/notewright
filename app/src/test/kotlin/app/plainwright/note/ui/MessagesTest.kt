package app.plainwright.note.ui

import app.plainwright.note.data.Note
import org.junit.Assert.assertEquals
import org.junit.Test

class MessagesTest {
    @Test
    fun undoRemembersOnlyTheTrashedNotesReminders() {
        val notes = listOf(
            Note("a", createdAt = 1, updatedAt = 1, reminderAt = 100),
            Note("b", createdAt = 1, updatedAt = 1),
            Note("c", createdAt = 1, updatedAt = 1, reminderAt = 300),
        )
        assertEquals(mapOf("a" to 100L), remindersOf(notes, setOf("a", "b")))
        assertEquals(emptyMap<String, Long>(), remindersOf(null, setOf("a")))
    }
}
