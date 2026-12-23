package app.plainwright.note.model

import app.plainwright.note.data.Note
import app.plainwright.note.data.NoteKind
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler
import java.io.InputStream
import java.io.StringReader
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.xml.parsers.SAXParserFactory

/** What came out of an Evernote export. */
data class EvernoteNotes(
    val notes: List<Note>,
    /** Pictures and other files in the notes. NoteWright keeps words, so these stay behind. */
    val filesLeftOut: Int,
    /** The file broke off or was damaged; [notes] are the ones before that. */
    val cutShort: Boolean,
)

/**
 * Reads the .enex files Evernote's own Export makes: the words of each note with bold, italic, headings and lists, its
 * checkboxes, its dates, tags (as #words at the end) and a reminder still to come. The file is read as a stream, so a big
 * one with many pictures doesn't fill the memory.
 */
object Evernote {
    /** Longer than any note people write; Android can't read back a row much bigger. A longer one is split. */
    private const val MAX_BODY = 300_000

    /** The notes in [input], or null when it isn't an Evernote export. */
    fun read(input: InputStream, now: Long): EvernoteNotes? {
        val handler = Handler(now)
        val cutShort = try {
            SAXParserFactory.newInstance().newSAXParser().parse(input, handler)
            false
        } catch (e: SAXException) {
            true
        }
        if (!handler.isEvernote) return null
        return EvernoteNotes(handler.notes, handler.files, cutShort)
    }

    /** The folder an export goes in: Evernote names the file after its notebook. */
    fun folderName(fileName: String): String =
        fileName.removeSuffix(".enex").removeSuffix(".ENEX").trim().take(Folders.MAX_NAME).trim().ifEmpty { "Evernote" }

    private class Handler(private val now: Long) : DefaultHandler() {
        val notes = mutableListOf<Note>()
        var files = 0
        var isEvernote = false

        private val open = ArrayDeque<String>()
        private var words: StringBuilder? = null
        private val fields = HashMap<String, String>()
        private val tags = mutableListOf<String>()
        private var filesHere = 0

        /** Nothing outside the file is ever read. */
        override fun resolveEntity(publicId: String?, systemId: String?) = InputSource(StringReader(""))

        override fun startElement(uri: String?, localName: String?, qName: String, attributes: Attributes?) {
            if (open.isEmpty()) {
                if (qName != "en-export") throw SAXException("Not an Evernote export")
                isEvernote = true
            }
            val parent = open.lastOrNull()
            open.addLast(qName)
            when {
                qName == "note" && parent == "en-export" -> {
                    fields.clear()
                    tags.clear()
                    filesHere = 0
                }
                qName == "resource" && parent == "note" -> filesHere++
                parent == "note" && qName in WANTED || parent == "note-attributes" && qName == "reminder-time" -> words = StringBuilder()
            }
        }

        override fun characters(ch: CharArray, start: Int, length: Int) {
            words?.append(ch, start, length)
        }

        override fun endElement(uri: String?, localName: String?, qName: String) {
            open.removeLastOrNull()
            words?.let { if (qName == "tag") tags += it.toString().trim() else fields[qName] = it.toString() }
            words = null
            if (qName == "note" && open.lastOrNull() == "en-export") {
                notes += toNotes()
                files += filesHere
            }
        }

        private fun toNotes(): List<Note> {
            val content = fields["content"].orEmpty()
            val page = EvernotePage.read(content)
            var title = fields["title"].orEmpty().replace(Regex("\\s+"), " ").trim()
            // The name Evernote gives a note you never named.
            if (title in UNNAMED && page.rich.text.isNotBlank()) title = ""
            if (title.isEmpty() && page.rich.text.isBlank() && page.items.isNullOrEmpty()) return emptyList()
            val created = time(fields["created"]) ?: now
            val updated = time(fields["updated"]) ?: created
            // The same note gets the same id each time, so importing a file twice adds nothing twice.
            val seed = "evernote\n${fields["created"]}\n${fields["title"]}\n$content"
            fun id(part: Int) = UUID.nameUUIDFromBytes("$seed\n$part".toByteArray()).toString()
            val reminder = time(fields["reminder-time"])?.takeIf { it > now }
            val tagLine = tags.filter { it.isNotEmpty() }.joinToString(" ") { "#" + it.replace(Regex("\\s+"), "-") }

            if (page.items != null) {
                val items = page.items + listOfNotNull(tagLine.ifEmpty { null }?.let { ChecklistItem(it) })
                val body = Checklist.format(items)
                if (body.length <= MAX_BODY) {
                    return listOf(
                        Note(id(0), NoteKind.CHECKLIST, title, body, createdAt = created, updatedAt = updated, reminderAt = reminder),
                    )
                }
            }
            val rich = if (tagLine.isEmpty()) {
                page.rich
            } else {
                val gap = if (page.rich.text.isEmpty()) "" else "\n\n"
                page.rich.replace(page.rich.text.length, page.rich.text.length, gap + tagLine, emptySet())
            }
            if (rich.text.length <= MAX_BODY) {
                return listOf(
                    Note(
                        id(0), NoteKind.TEXT, title, rich.text, createdAt = created, updatedAt = updated, reminderAt = reminder,
                        marks = rich.encodeMarks(),
                    ),
                )
            }
            return rich.text.chunked(MAX_BODY).mapIndexed { i, part ->
                Note(
                    id(i), NoteKind.TEXT, "$title (${i + 1})".trim(), part, createdAt = created, updatedAt = updated,
                    reminderAt = reminder.takeIf { i == 0 },
                )
            }
        }

        private fun time(text: String?): Long? =
            runCatching { LocalDateTime.parse(text!!.trim(), TIME).toInstant(ZoneOffset.UTC).toEpochMilli() }.getOrNull()
    }

    private val WANTED = setOf("title", "content", "created", "updated", "tag")
    private val UNNAMED = setOf("Untitled", "Untitled Note", "Untitled note")
    private val TIME = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
}

/**
 * One Evernote note's page, which is a kind of web page: read leniently, tag by tag, so an odd one still gives its words.
 * When every line has a checkbox, [items] is the checklist it makes.
 */
class EvernotePage private constructor(val rich: RichText, val items: List<ChecklistItem>?) {
    companion object {
        fun read(page: String): EvernotePage = Reader(page).read()

        private const val OPEN = "☐ "
        private const val DONE = "☑ "
        private val BLOCKS = setOf("div", "p", "blockquote", "pre", "section", "article", "table", "center", "en-note", "dl", "dt", "dd")
        private val EMPTY = setOf("br", "hr", "img", "en-media", "en-todo", "col", "input")
        private val TAG = Regex("""([A-Za-z_-]+)\s*=\s*("([^"]*)"|'([^']*)')""")
        private val BOLD_STYLE = Regex("""font-weight:\s*(bold|[6-9]00)""")
        private val ENTITIES = mapOf(
            "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ", "ndash" to "–", "mdash" to "—",
            "hellip" to "…", "lsquo" to "‘", "rsquo" to "’", "ldquo" to "“", "rdquo" to "”", "bull" to "•", "middot" to "·",
            "euro" to "€", "pound" to "£", "copy" to "©", "reg" to "®", "trade" to "™", "deg" to "°", "times" to "×",
            "laquo" to "«", "raquo" to "»", "rarr" to "→", "larr" to "←",
        )
    }

    private class Element(
        val name: String,
        val bold: Boolean,
        val italic: Boolean,
        val todos: Boolean = false,
        val link: String? = null,
        val from: Int = 0,
        var count: Int = 0,
    )

    private class Reader(private val page: String) {
        private val out = StringBuilder()
        private val marks = mutableListOf<Mark>()
        private val open = ArrayDeque<Element>()
        private var lineStart = 0

        /** The line has words, not only its bullet or checkbox. */
        private var hasWords = false

        /** The checkbox lines, by where they start, and whether they are ticked. */
        private val todos = HashMap<Int, Boolean>()

        fun read(): EvernotePage {
            var at = 0
            while (at < page.length) {
                val next = page.indexOf('<', at)
                if (next < 0) {
                    text(page.substring(at))
                    break
                }
                if (next > at) text(page.substring(at, next))
                if (page.startsWith("<!--", next)) {
                    at = page.indexOf("-->", next).let { if (it < 0) page.length else it + 3 }
                    continue
                }
                val end = page.indexOf('>', next)
                if (end < 0) break
                tag(page.substring(next + 1, end))
                at = end + 1
            }
            val last = out.trimEnd().length
            val words = out.substring(0, last)
            val kept = marks.filter { it.start < last || it.look == Look.HEADING && it.start <= last }.map { it.copy(end = minOf(it.end, last)) }
            // Going through the stored form checks and joins the marks.
            val rich = RichText.of(words, RichText(words, kept).encodeMarks())
            return EvernotePage(rich, checklist(words))
        }

        /** The page as a checklist, when each line with words has a checkbox. */
        private fun checklist(words: String): List<ChecklistItem>? {
            if (todos.isEmpty()) return null
            val items = mutableListOf<ChecklistItem>()
            var at = 0
            for (line in words.split('\n')) {
                val ticked = todos[at]
                when {
                    ticked != null -> line.drop(OPEN.length).trim().ifEmpty { null }?.let { items += ChecklistItem(it, ticked) }
                    line.isNotBlank() -> return null
                }
                at += line.length + 1
            }
            return items.ifEmpty { null }
        }

        private fun inside(vararg names: String) = open.any { it.name in names }

        private fun text(raw: String) {
            if (inside("style", "script", "en-crypt", "title")) return
            var words = decode(raw)
            if (inside("pre")) {
                words.split('\n').forEachIndexed { i, line ->
                    if (i > 0) breakLine()
                    put(line.trimEnd('\r'))
                }
                return
            }
            words = words.replace(Regex("[\\s\\u00a0]+"), " ")
            if (!hasWords) words = words.trimStart()
            put(words)
        }

        private fun put(words: String) {
            if (words.isEmpty()) return
            val from = out.length
            out.append(words)
            if (words.isNotBlank()) hasWords = true
            val now = open.lastOrNull() ?: return
            if (now.bold) marks += Mark(Look.BOLD, from, out.length)
            if (now.italic) marks += Mark(Look.ITALIC, from, out.length)
        }

        private fun breakLine() {
            out.append('\n')
            lineStart = out.length
            hasWords = false
        }

        /** Something starts or ends that stands on lines of its own. Inside a table cell that would tear the row apart. */
        private fun block() {
            if (!hasWords) return
            if (inside("td", "th")) {
                if (!out.endsWith(" ")) out.append(' ')
            } else {
                breakLine()
            }
        }

        private fun checkbox(ticked: Boolean) {
            if (!hasWords) {
                // A checkbox in a list item takes the place of the bullet.
                out.setLength(lineStart)
                todos[lineStart] = ticked
            }
            out.append(if (ticked) DONE else OPEN)
        }

        private fun tag(inner: String) {
            if (inner.startsWith("!") || inner.startsWith("?")) return
            if (inner.startsWith("/")) {
                close(inner.drop(1).trim().lowercase())
                return
            }
            val name = inner.takeWhile { !it.isWhitespace() && it != '/' }.lowercase()
            val attributes = TAG.findAll(inner).associate { m ->
                m.groupValues[1].lowercase() to decode(m.groupValues[3].ifEmpty { m.groupValues[4] })
            }
            start(name, attributes)
            if (name !in EMPTY && inner.endsWith("/")) close(name)
        }

        private fun start(name: String, attributes: Map<String, String>) {
            val style = attributes["style"].orEmpty().lowercase()
            when (name) {
                "br" -> if (inside("td", "th")) block() else breakLine()
                "hr" -> { block(); put("———"); breakLine() }
                "en-todo" -> checkbox(attributes["checked"] == "true")
                "input" -> if (attributes["type"] == "checkbox") checkbox("checked" in attributes)
            }
            if (name in EMPTY) return

            val heading = name.length == 2 && name[0] == 'h' && name[1] in '1'..'6'
            if (name in BLOCKS || heading || name == "ul" || name == "ol" || name == "li" || name == "tr") block()
            if ((name == "td" || name == "th") && hasWords) out.append(if (out.endsWith(" ")) "| " else " | ")
            if (name == "en-crypt") put("[encrypted in Evernote]")
            if (name == "li") {
                val list = open.lastOrNull { it.name == "ul" || it.name == "ol" }
                val ticked = "--en-checked:\\s*(true|false)".toRegex().find(style)?.let { it.groupValues[1] == "true" }
                when {
                    ticked != null -> checkbox(ticked)
                    list?.todos == true -> checkbox(false)
                    list?.name == "ol" -> out.append("${++list.count}. ")
                    else -> out.append(RichText.BULLET)
                }
            }
            val around = open.lastOrNull()
            open.addLast(
                Element(
                    name = name,
                    bold = around?.bold == true || name == "b" || name == "strong" || name == "th" || BOLD_STYLE.containsMatchIn(style),
                    italic = around?.italic == true || name == "i" || name == "em" || "font-style: italic" in style || "font-style:italic" in style,
                    todos = "--en-todo:true" in style.replace(" ", ""),
                    link = if (name == "a") attributes["href"] else null,
                    from = out.length,
                ),
            )
        }

        private fun close(name: String) {
            // A tag that was never opened is skipped; one left open inside this one ends with it.
            if (open.none { it.name == name }) return
            var element: Element
            do { element = open.removeLast() } while (element.name != name)
            val heading = name.length == 2 && name[0] == 'h' && name[1] in '1'..'6'
            val link = element.link
            if (link != null && (link.startsWith("http://") || link.startsWith("https://"))) {
                val shown = out.substring(minOf(element.from, out.length)).trim()
                // A link's address is kept when its words don't already say it.
                if (shown.trimEnd('/') != link.trimEnd('/')) out.append(if (shown.isEmpty()) link else " ($link)").also { hasWords = true }
            }
            if (heading && hasWords && !inside("td", "th")) marks += Mark(Look.HEADING, lineStart, out.length)
            when {
                // An empty list item still has its line.
                name == "li" -> if (hasWords || out.length > lineStart) breakLine()
                name in BLOCKS || heading || name == "ul" || name == "ol" || name == "tr" -> block()
            }
        }

        private fun decode(text: String): String {
            if ('&' !in text) return text
            return Regex("&(#[xX]?[0-9A-Fa-f]+|[A-Za-z]+);").replace(text) { m ->
                val name = m.groupValues[1]
                val code = when {
                    name.startsWith("#x") || name.startsWith("#X") -> name.drop(2).toIntOrNull(16)
                    name.startsWith("#") -> name.drop(1).toIntOrNull()
                    else -> null
                }
                when {
                    code != null && Character.isValidCodePoint(code) && code != 0 -> String(Character.toChars(code))
                    else -> ENTITIES[name] ?: m.value
                }
            }
        }
    }
}
