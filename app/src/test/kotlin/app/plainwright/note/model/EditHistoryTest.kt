package app.plainwright.note.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditHistoryTest {
    private val history = EditHistory<String> { it.length }

    @Test
    fun undoAndRedoGoBackAndForth() {
        history.changing("", null, 0)
        history.changing("a", null, 1)
        assertEquals("a", history.undo("ab"))
        assertEquals("", history.undo("a"))
        assertNull(history.undo(""))
        assertEquals("a", history.redo(""))
        assertEquals("ab", history.redo("a"))
        assertNull(history.redo("ab"))
    }

    @Test
    fun typingOnIsOneStepUntilAPauseOrAnotherPlace() {
        history.changing("", "body", 0)
        history.changing("a", "body", 100)
        history.changing("ab", "body", 200)
        history.changing("abc", "body", 200 + EditHistory.PAUSE + 1)
        history.changing("abcd", "title", 2_000)
        assertEquals("abcd", history.undo("x"))
        assertEquals("abc", history.undo("abcd"))
        assertEquals("", history.undo("abc"))
        assertFalse(history.canUndo)
    }

    @Test
    fun aNewChangeEndsRedoAndIsNotJoinedToWhatWasUndone() {
        history.changing("", "body", 0)
        assertEquals("", history.undo("a"))
        assertTrue(history.canRedo)
        history.changing("", "body", 10)
        assertFalse(history.canRedo)
        assertEquals("", history.undo("b"))
    }

    @Test
    fun aHugeNoteKeepsFewerStepsButAlwaysOne() {
        val huge = "x".repeat(3_000_000)
        repeat(5) { history.changing(huge, null, it.toLong()) }
        assertEquals(huge, history.undo(huge))
        assertFalse(history.canUndo)
    }
}
