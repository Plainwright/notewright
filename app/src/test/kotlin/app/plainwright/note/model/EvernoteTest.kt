package app.plainwright.note.model

import app.plainwright.note.data.Note
import app.plainwright.note.data.NoteKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class EvernoteTest {
    private val now = Instant.parse("2026-12-23T10:00:00Z").toEpochMilli()

    private fun page(inner: String) = EvernotePage.read("<?xml version=\"1.0\"?><!DOCTYPE en-note SYSTEM \"http://xml.evernote.com/pub/enml2.dtd\"><en-note>$inner</en-note>")

    private fun export(vararg notes: String) =
        "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<!DOCTYPE en-export SYSTEM \"http://xml.evernote.com/pub/evernote-export4.dtd\">\n" +
            "<en-export export-date=\"20261220T101500Z\" application=\"Evernote\" version=\"10\">${notes.joinToString("")}</en-export>"

    private fun note(title: String, inner: String, more: String = "") =
        "<note><title>$title</title><created>20240131T083000Z</created><updated>20240201T090000Z</updated>$more" +
            "<content><![CDATA[<en-note>$inner</en-note>]]></content></note>"

    private fun read(text: String): EvernoteNotes? = Evernote.read(text.byteInputStream(), now)

    private fun one(text: String): Note = read(text)!!.notes.single()

    @Test
    fun aNoteKeepsItsWordsDatesAndTags() {
        val n = one(export(note("Trip &amp; hotel", "<div>Pack bags</div><div><br/></div><div>Book&nbsp;room</div>", "<tag>travel</tag><tag>next year</tag>")))
        assertEquals("Trip & hotel", n.title)
        assertEquals("Pack bags\n\nBook room\n\n#travel #next-year", n.body)
        assertEquals(Instant.parse("2024-01-31T08:30:00Z").toEpochMilli(), n.createdAt)
        assertEquals(Instant.parse("2024-02-01T09:00:00Z").toEpochMilli(), n.updatedAt)
        assertEquals(NoteKind.TEXT, n.kind)
        assertNull(n.reminderAt)
    }

    @Test
    fun boldItalicHeadingsAndListsComeAlong() {
        val rich = page("<h1>Plan</h1><div>Buy <b>good</b> <span style=\"font-style: italic;\">bread</span></div><ul><li><div>one</div></li><li><div>two</div></li></ul><ol><li>first</li><li>second</li></ol>").rich
        assertEquals("Plan\nBuy good bread\n• one\n• two\n1. first\n2. second", rich.text)
        assertEquals("h0-4;b9-13;i14-19", rich.encodeMarks())
    }

    @Test
    fun aPageOfCheckboxesBecomesAChecklist() {
        val old = page("<div><en-todo checked=\"true\"/>Milk</div><div><en-todo/>Bread</div>")
        assertEquals(listOf(ChecklistItem("Milk", true), ChecklistItem("Bread", false)), old.items)
        val new = page("<ul style=\"--en-todo:true;\"><li style=\"--en-checked:false;\"><div>Milk</div></li><li style=\"--en-checked:true;\"><div>Bread</div></li></ul>")
        assertEquals(listOf(ChecklistItem("Milk", false), ChecklistItem("Bread", true)), new.items)
        val mixed = page("<div>For Sunday</div><div><en-todo/>Bread</div>")
        assertNull(mixed.items)
        assertEquals("For Sunday\n☐ Bread", mixed.rich.text)
        assertEquals("[x] Milk\n[ ] Bread", one(export(note("Shop", "<div><en-todo checked=\"true\"/>Milk</div><div><en-todo/>Bread</div>"))).body)
    }

    @Test
    fun linksTablesAndOddMarkupLoseNoWords() {
        assertEquals("see here (https://example.org/a?b=1&c)", page("<div>see <a href=\"https://example.org/a?b=1&amp;c\">here</a></div>").rich.text)
        assertEquals("https://example.org", page("<a href=\"https://example.org/\">https://example.org</a>").rich.text)
        assertEquals("a | b\nc | d", page("<table><tr><td><div>a</div></td><td><div>b</div></td></tr><tr><td>c</td><td>d</td></tr></table>").rich.text.lines().joinToString("\n") { it.replace(Regex(" +"), " ").trim() })
        assertEquals("open bold and < more", page("<div>open <b>bold and &lt; more</div>").rich.text)
        assertEquals("😀 é", page("&#128512; &#xE9;").rich.text)
        assertEquals("[encrypted in Evernote]", page("<en-crypt hint=\"x\">c2VjcmV0</en-crypt>").rich.text)
    }

    @Test
    fun picturesAreCountedAndSkipped() {
        val picture = "<resource><data encoding=\"base64\">${"QUJD".repeat(50_000)}</data><mime>image/png</mime><resource-attributes><file-name>a.png</file-name></resource-attributes></resource>"
        val r = read(export(note("Photo", "<div>Look</div><en-media hash=\"x\" type=\"image/png\"/>").replace("</note>", "$picture$picture</note>")))!!
        assertEquals(2, r.filesLeftOut)
        assertEquals("Look", r.notes.single().body)
    }

    @Test
    fun importingTwiceGivesTheSameIdsAndDifferentNotesDifferentOnes() {
        val file = export(note("A", "x"), note("B", "x"))
        val first = read(file)!!.notes
        assertEquals(first.map { it.id }, read(file)!!.notes.map { it.id })
        assertNotEquals(first[0].id, first[1].id)
    }

    @Test
    fun onlyAReminderStillToComeIsKept() {
        fun at(time: String) = one(export(note("A", "x", "<note-attributes><reminder-order>1</reminder-order><reminder-time>$time</reminder-time></note-attributes>"))).reminderAt
        assertEquals(Instant.parse("2027-01-05T07:00:00Z").toEpochMilli(), at("20270105T070000Z"))
        assertNull(at("20200105T070000Z"))
    }

    @Test
    fun aFileThatBreaksOffGivesTheNotesBeforeThat() {
        val r = read(export(note("A", "x"), note("B", "y")).substringBeforeLast("<content>"))!!
        assertTrue(r.cutShort)
        assertEquals(listOf("A"), r.notes.map { it.title })
        assertFalse(read(export(note("A", "x")))!!.cutShort)
    }

    @Test
    fun otherFilesAreTurnedDown() {
        assertNull(read("{\"format\": \"plainwright-backup\"}"))
        assertNull(read("<html><body>hi</body></html>"))
        assertNull(read(""))
        assertEquals(emptyList<Note>(), read(export())!!.notes)
    }

    @Test
    fun unnamedEmptyAndVeryLongNotes() {
        assertEquals("", one(export(note("Untitled Note", "<div>words</div>"))).title)
        assertEquals(emptyList<Note>(), read(export(note("", "<div><br/></div>")))!!.notes)
        val parts = read(export(note("Log", "<div>${"word ".repeat(130_000)}</div>")))!!.notes
        assertEquals(listOf("Log (1)", "Log (2)", "Log (3)"), parts.map { it.title })
        assertEquals(3, parts.map { it.id }.distinct().size)
    }

    @Test
    fun theFolderIsNamedAfterTheFile() {
        assertEquals("Work", Evernote.folderName("Work.enex"))
        assertEquals("Evernote", Evernote.folderName(".enex"))
        assertEquals("Evernote", Evernote.folderName(""))
    }
}
