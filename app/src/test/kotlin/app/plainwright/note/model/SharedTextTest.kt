package app.plainwright.note.model

import app.plainwright.note.data.NoteKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SharedTextTest {
    @Test
    fun subjectBecomesTheTitleAndTextTheWords() {
        assertEquals(
            SharedNote("A page about bread", NoteKind.TEXT, "https://example.com/bread"),
            SharedText.toNote("A page about bread", "https://example.com/bread"),
        )
    }

    @Test
    fun textAloneMakesANoteWithoutTitle() {
        assertEquals(SharedNote("", NoteKind.TEXT, "Call the plumber"), SharedText.toNote(null, "  Call the plumber\n"))
    }

    @Test
    fun aSubjectRepeatedAsTheFirstLineIsKeptOnce() {
        assertEquals(
            SharedNote("Plans", NoteKind.TEXT, "Paint the fence"),
            SharedText.toNote("Plans", "Plans\n\nPaint the fence"),
        )
        assertEquals(SharedNote("Plans", NoteKind.TEXT, ""), SharedText.toNote("Plans", "Plans"))
    }

    @Test
    fun lineEndsAndSpacesAreTidied() {
        assertEquals(
            SharedNote("Two words", NoteKind.TEXT, "one\ntwo\nthree"),
            SharedText.toNote(" Two\n words ", "one\r\ntwo\rthree\r\n"),
        )
    }

    @Test
    fun nothingSharedMakesNoNote() {
        assertNull(SharedText.toNote(null, null))
        assertNull(SharedText.toNote("  ", "\n \n"))
    }

    @Test
    fun aSharedChecklistComesBackAsAChecklist() {
        // As NoteWright shares a checklist: the title, a blank line, then one ticked or open box per item.
        assertEquals(
            SharedNote("Shopping", NoteKind.CHECKLIST, "[ ] Milk\n[x] Bread"),
            SharedText.toNote("Shopping", "Shopping\n\n☐ Milk\n☑ Bread"),
        )
        assertEquals(
            SharedNote("", NoteKind.CHECKLIST, "[x] Eggs\n[ ] Tea"),
            SharedText.toNote(null, "- [x] Eggs\n- [ ] Tea"),
        )
    }

    @Test
    fun textWithSomeBoxesStaysText() {
        val text = "Shopping\n☐ Milk"
        assertEquals(SharedNote("", NoteKind.TEXT, text), SharedText.toNote(null, text))
    }
}
