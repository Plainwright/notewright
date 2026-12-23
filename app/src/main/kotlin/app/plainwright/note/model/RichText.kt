package app.plainwright.note.model

/** How part of a note's text looks. [code] is how it is stored. */
enum class Look(val code: Char) { BOLD('b'), ITALIC('i'), HEADING('h') }

/** [look] from [start] up to, not including, [end]. A heading covers one whole line, which may be empty. */
data class Mark(val look: Look, val start: Int, val end: Int)

/** What the formatting buttons show for the cursor or the selected text. */
data class LookNow(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val heading: Boolean = false,
    val bullets: Boolean = false,
    val numbers: Boolean = false,
)

/** Text after an edit, and where the cursor or selection goes. */
data class Edited(val rich: RichText, val start: Int, val end: Int = start)

/**
 * A note's words and how they look. The words stay plain text, so search, widgets, sharing and older versions read them as
 * before; bold, italic and headings are kept beside them as [marks]. Lists are part of the words: a line that starts with
 * "• " or "1. ".
 */
data class RichText(val text: String, val marks: List<Mark> = emptyList()) {

    /**
     * Puts [inserted] where [start] to [end] was and moves the marks along. New text gets [looks], or, when that is null, the
     * looks of what it replaces or follows. A new line after a heading is ordinary text again.
     */
    fun replace(start: Int, end: Int, inserted: String, looks: Set<Look>? = null): RichText {
        val now = text.replaceRange(start, end, inserted)
        val delta = inserted.length - (end - start)
        val moved = ArrayList<Mark>(marks.size + 2)
        for (m in marks) {
            if (m.look == Look.HEADING) {
                headingAfter(m, start, end, inserted, now)?.let { moved += it }
                continue
            }
            if (m.start < start) moved += m.copy(end = minOf(m.end, start))
            if (m.end > end) moved += m.copy(start = maxOf(m.start, end) + delta, end = m.end + delta)
        }
        if (inserted.isNotEmpty()) {
            for (look in looks ?: looksFor(start, end)) {
                if (look != Look.HEADING) moved += Mark(look, start, start + inserted.length)
            }
        }
        return RichText(now, tidy(now, moved))
    }

    private fun headingAfter(m: Mark, start: Int, end: Int, inserted: String, now: String): Mark? {
        val newLine = inserted.lastIndexOf('\n')
        val at = when {
            m.start > end -> m.start + inserted.length - (end - start)
            m.start < start -> m.start
            // The whole line went, with the line break after it.
            end > m.end -> return null
            // Enter in front of a heading pushes the heading down. In an empty one it leaves the heading where it is.
            m.start == start -> if (start == end && newLine >= 0 && m.start != m.end) start + newLine + 1 else start
            // Joined onto the line above, unless the new text ends that line.
            newLine >= 0 -> start + newLine + 1
            else -> return null
        }
        return if (at == 0 || now[at - 1] == '\n') Mark(Look.HEADING, at, lineEnd(now, at)) else null
    }

    /** The bold and italic that text put at [start], in place of what is up to [end], gets by itself. */
    fun looksFor(start: Int, end: Int = start): Set<Look> {
        val at = if (end > start) start else start - 1
        return marks.filter { it.look != Look.HEADING && at >= it.start && at < it.end }.mapTo(HashSet()) { it.look }
    }

    private fun covers(look: Look, start: Int, end: Int) = marks.any { it.look == look && it.start <= start && it.end >= end }

    /** Bold or italic on or off for the text from [start] to [end]. */
    fun toggle(look: Look, start: Int, end: Int): RichText {
        if (start >= end) return this
        val rest = marks.filter { it.look != look }
        val same = marks.filter { it.look == look }
        val changed = if (covers(look, start, end)) {
            same.flatMap { m ->
                listOf(m.copy(end = minOf(m.end, start)), m.copy(start = maxOf(m.start, end))).filter { it.start < it.end }
            }
        } else {
            same + Mark(look, start, end)
        }
        return RichText(text, tidy(text, rest + changed))
    }

    /** Headings on or off for every line the selection touches. */
    fun toggleHeading(start: Int, end: Int): RichText {
        val lines = lineStarts(start, end)
        val headings = marks.filter { it.look == Look.HEADING }.mapTo(HashSet()) { it.start }
        val rest = marks.filterNot { it.look == Look.HEADING && it.start in lines }
        val added = if (lines.all { it in headings }) emptyList() else lines.map { Mark(Look.HEADING, it, lineEnd(text, it)) }
        return RichText(text, tidy(text, rest + added))
    }

    /** Bullets, or numbers, on or off for every line the selection touches. */
    fun toggleList(numbered: Boolean, start: Int, end: Int): Edited {
        val touched = lineStarts(start, end)
        // Empty lines between the others stay empty; an empty line by itself starts a list.
        val lines = touched.filter { lineEnd(text, it) > it }.ifEmpty { touched }
        val off = lines.all { line -> prefixAt(text, line)?.let { it.isNumber == numbered } == true }
        var rich = this
        var from = start
        var to = end
        // From the last line up, so the places of the lines above stay right.
        lines.asReversed().forEachIndexed { i, line ->
            val old = prefixAt(rich.text, line)?.length ?: 0
            val new = when {
                off -> ""
                numbered -> "${lines.size - i}. "
                else -> BULLET
            }
            rich = rich.replace(line, line + old, new, emptySet())
            fun moved(at: Int) = when {
                at >= line + old -> at + new.length - old
                at >= line -> line + new.length
                else -> at
            }
            from = moved(from)
            to = moved(to)
        }
        return Edited(rich, from, to)
    }

    /**
     * What typing, deleting, pasting or autocorrect made of this text: [now], with the cursor at [cursor]. Enter in a list
     * starts the next item, Enter in an empty item ends the list, and backspace right after a bullet or number takes it away.
     */
    fun typed(now: String, cursor: Int, looks: Set<Look>? = null): Edited {
        val change = Change.between(text, now, cursor)
        val rich = replace(change.start, change.end, change.inserted, looks)
        val lineStart = lineStart(text, change.start)
        val prefix = prefixAt(text, lineStart)
        if (prefix != null && change.start == change.end && change.inserted == "\n" && change.start >= lineStart + prefix.length) {
            val words = text.substring(lineStart + prefix.length, lineEnd(text, lineStart))
            if (words.isBlank()) return Edited(rich.replace(lineStart, change.start + 1, ""), lineStart)
            val next = if (prefix.isNumber) "${prefix.number + 1}. " else BULLET
            val at = change.start + 1
            val more = rich.replace(at, at, next, emptySet())
            return Edited(if (prefix.isNumber) more.renumbered(at) else more, at + next.length)
        }
        if (prefix != null && change.inserted.isEmpty() && change.end - change.start == 1 && change.end == lineStart + prefix.length) {
            return Edited(rich.replace(lineStart, change.start, ""), lineStart)
        }
        return Edited(rich, cursor)
    }

    /** Counts on from the numbered line at [line] through the numbered lines right below it. */
    private fun renumbered(line: Int): RichText {
        var rich = this
        var number = prefixAt(text, line)?.number ?: return this
        var at = lineEnd(text, line) + 1
        while (at <= rich.text.length) {
            val prefix = prefixAt(rich.text, at)?.takeIf { it.isNumber } ?: break
            number++
            if (prefix.number != number) rich = rich.replace(at, at + prefix.length, "$number. ", emptySet())
            at = lineEnd(rich.text, at) + 1
        }
        return rich
    }

    /** What the formatting buttons show; [looks] is what was picked for the text typed next, if anything was. */
    fun lookNow(start: Int, end: Int, looks: Set<Look>? = null): LookNow {
        val inline = looks ?: if (start == end) looksFor(start) else Look.entries.filterTo(HashSet()) { covers(it, start, end) }
        val lines = lineStarts(start, end)
        val prefixes = lines.map { prefixAt(text, it) }
        return LookNow(
            bold = Look.BOLD in inline,
            italic = Look.ITALIC in inline,
            heading = lines.all { line -> marks.any { it.look == Look.HEADING && it.start == line } },
            bullets = prefixes.all { it != null && !it.isNumber },
            numbers = prefixes.all { it != null && it.isNumber },
        )
    }

    private fun lineStarts(start: Int, end: Int): List<Int> {
        val lines = mutableListOf(lineStart(text, start))
        while (true) {
            val next = lineEnd(text, lines.last()) + 1
            // A selection that ends right at the start of a line doesn't touch that line.
            if (next > text.length || next >= end) return lines
            lines += next
        }
    }

    /** The marks as they are stored, such as "b0-5;h12-20", or null for none. */
    fun encodeMarks(): String? = marks.ifEmpty { null }?.joinToString(";") { "${it.look.code}${it.start}-${it.end}" }

    companion object {
        const val BULLET = "• "

        /** The text with its stored marks. Marks that don't fit the text, or that a newer version wrote, are left out. */
        fun of(text: String, stored: String?): RichText {
            if (stored.isNullOrEmpty()) return RichText(text)
            val marks = stored.split(';').mapNotNull { part ->
                val look = Look.entries.firstOrNull { it.code == part.firstOrNull() } ?: return@mapNotNull null
                val start = part.drop(1).substringBefore('-').toIntOrNull() ?: return@mapNotNull null
                val end = part.substringAfter('-', "").toIntOrNull() ?: return@mapNotNull null
                if (start < 0 || end < start || end > text.length) return@mapNotNull null
                when {
                    look != Look.HEADING -> Mark(look, start, end)
                    start == 0 || text[start - 1] == '\n' -> Mark(look, start, lineEnd(text, start))
                    else -> null
                }
            }
            return RichText(text, tidy(text, marks))
        }

        /** Marks in order, with pieces of the same look that touch or overlap made into one. */
        private fun tidy(text: String, marks: List<Mark>): List<Mark> {
            val done = ArrayList<Mark>(marks.size)
            for (look in Look.entries) {
                val same = marks.filter { it.look == look }
                if (look == Look.HEADING) {
                    done += same.distinctBy { it.start }.map { it.copy(end = lineEnd(text, it.start)) }
                    continue
                }
                var open: Mark? = null
                for (m in same.filter { it.start < it.end }.sortedBy { it.start }) {
                    val last = open
                    open = if (last != null && m.start <= last.end) {
                        last.copy(end = maxOf(last.end, m.end))
                    } else {
                        if (last != null) done += last
                        m
                    }
                }
                open?.let { done += it }
            }
            return done.sortedWith(compareBy({ it.start }, { it.look }))
        }

        private fun lineStart(text: String, at: Int) = if (at <= 0) 0 else text.lastIndexOf('\n', at - 1) + 1

        private fun lineEnd(text: String, at: Int) = text.indexOf('\n', at).let { if (it < 0) text.length else it }

        /** The "• " or "12. " that starts the line at [line], or null. */
        private fun prefixAt(text: String, line: Int): Prefix? {
            if (text.startsWith(BULLET, line)) return Prefix(BULLET.length, 0)
            var at = line
            while (at < text.length && at - line < 4 && text[at] in '0'..'9') at++
            if (at == line || !text.startsWith(". ", at)) return null
            return Prefix(at - line + 2, text.substring(line, at).toInt(), isNumber = true)
        }
    }

    private data class Prefix(val length: Int, val number: Int, val isNumber: Boolean = false)
}

/** The one stretch in which two texts differ: [start] to [end] of the old one became [inserted]. */
data class Change(val start: Int, val end: Int, val inserted: String) {
    companion object {
        /**
         * With [cursor], where the cursor stands after the change, the right one of several same letters is found: typing a
         * third "a" at the front of "aa" puts it at the front.
         */
        fun between(old: String, new: String, cursor: Int): Change {
            val kept = new.length - cursor
            if (cursor in 0..new.length && kept <= old.length && old.regionMatches(old.length - kept, new, cursor, kept)) {
                val oldEnd = old.length - kept
                val start = commonStart(old, new, minOf(oldEnd, cursor))
                return Change(start, oldEnd, new.substring(start, cursor))
            }
            val start = commonStart(old, new, minOf(old.length, new.length))
            var same = 0
            val most = minOf(old.length, new.length) - start
            while (same < most && old[old.length - 1 - same] == new[new.length - 1 - same]) same++
            return Change(start, old.length - same, new.substring(start, new.length - same))
        }

        private fun commonStart(a: String, b: String, most: Int): Int {
            var i = 0
            while (i < most && a[i] == b[i]) i++
            return i
        }
    }
}
