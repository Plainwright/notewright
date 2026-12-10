package app.plainwright.note.model

data class ChecklistItem(val text: String, val checked: Boolean = false)

/**
 * A checklist is stored as plain text, one item per line: `[ ] Milk` or `[x] Bread`.
 * Plain text survives every future change of storage or export format.
 */
object Checklist {
    private const val OPEN = "[ ] "
    private const val DONE = "[x] "

    fun parse(body: String): List<ChecklistItem> {
        if (body.isEmpty()) return emptyList()
        return body.split('\n').map { line ->
            when {
                line.startsWith(DONE) || line.startsWith("[X] ") -> ChecklistItem(line.substring(DONE.length), true)
                line.startsWith(OPEN) -> ChecklistItem(line.substring(OPEN.length), false)
                else -> ChecklistItem(line, false)
            }
        }
    }

    fun format(items: List<ChecklistItem>): String =
        items.joinToString("\n") { (if (it.checked) DONE else OPEN) + it.text.replace('\n', ' ') }

    /** Open items first, ticked items after them; each group keeps its own order. */
    fun ordered(items: List<ChecklistItem>): List<ChecklistItem> =
        items.filter { !it.checked } + items.filter { it.checked }

    /** Each non-empty line of a note becomes one open item. */
    fun fromText(text: String): List<ChecklistItem> =
        text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.map { ChecklistItem(it) }

    /** The items' words, one per line, without the ticks. */
    fun toText(items: List<ChecklistItem>): String = items.joinToString("\n") { it.text }
}
