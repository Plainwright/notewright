package app.plainwright.note.model

import app.plainwright.note.data.NoteKind

/** A note made from what another app shared: its [title], and its [body] as stored for its [kind]. */
data class SharedNote(val title: String, val kind: NoteKind, val body: String)

/** Turns text another app shares with NoteWright into a note. */
object SharedText {
    /** A checklist line: `☐ Milk`, `☑ Bread`, `[ ] Milk`, `- [x] Bread`. */
    private val ITEM = Regex("""^(?:[-*]\s+)?(?:\[([ xX])]|([☐☑☒]))\s*(.*)$""")

    /**
     * The note for [subject] (a page's or an email's title, when the app sends one) and [text]. The subject becomes
     * the title, unless it's just the text's first line again; the text becomes the words. Lines that are all
     * checklist items, as NoteWright itself shares a checklist, come back as a checklist.
     * Returns null when nothing was shared.
     */
    fun toNote(subject: CharSequence?, text: CharSequence?): SharedNote? {
        val title = subject?.toString().orEmpty().replace(Regex("\\s+"), " ").trim()
        var body = text?.toString().orEmpty().replace("\r\n", "\n").replace('\r', '\n').trim()
        // Many apps repeat the subject as the text's first line; keep it once, as the title.
        if (title.isNotEmpty()) {
            val lines = body.lines()
            if (lines.first().trim() == title) body = lines.drop(1).joinToString("\n").trim()
        }
        if (title.isEmpty() && body.isEmpty()) return null
        val items = checklist(body)
        return if (items != null) {
            SharedNote(title, NoteKind.CHECKLIST, Checklist.format(items))
        } else {
            SharedNote(title, NoteKind.TEXT, body)
        }
    }

    /** The items, when every line of [body] is a checklist item; otherwise null. */
    private fun checklist(body: String): List<ChecklistItem>? {
        val lines = body.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return null
        val items = lines.map { line ->
            val match = ITEM.matchEntire(line.trim()) ?: return null
            val (box, mark, words) = match.destructured
            ChecklistItem(words.trim(), checked = box.equals("x", ignoreCase = true) || mark == "☑" || mark == "☒")
        }
        return items.filter { it.text.isNotEmpty() }.ifEmpty { null }
    }
}
