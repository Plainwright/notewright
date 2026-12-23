package app.plainwright.note.model

import app.plainwright.note.data.Note
import app.plainwright.note.data.NoteKind

enum class SortOrder { CHANGED, CREATED, TITLE, COLOR }

enum class ViewMode { LIST, GRID }

/** The note's words without checklist ticks. */
fun Note.plainText(): String = when (kind) {
    NoteKind.TEXT -> body
    NoteKind.CHECKLIST -> Checklist.toText(Checklist.parse(body))
}

/** The name a note shows in lists: its title, or else its first line of text. A locked note shows only its title. */
fun Note.displayTitle(): String = title.trim().ifEmpty {
    if (locked) "" else plainText().lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
}

/** The text a list shows under the title, without repeating a first line already used as the title. */
fun Note.previewText(): String {
    if (locked) return ""
    val text = body.trim()
    if (title.isNotBlank()) return text
    val lines = text.lines()
    val first = lines.indexOfFirst { it.isNotBlank() }
    return if (first < 0) "" else lines.drop(first + 1).joinToString("\n").trim()
}

/**
 * The notes a list shows: the normal notes, or with [archived] the Archive; only those in [folder] and of [color] when set,
 * only matches for [query] when it isn't blank; pinned notes first, then in [sort] order.
 * A locked note is found only by its title. Archived notes never show in the notes list or its search. A search looks in every folder, as you may not know which.
 */
fun arrange(
    notes: List<Note>,
    sort: SortOrder,
    color: Int?,
    query: String,
    archived: Boolean = false,
    folder: String? = null,
): List<Note> {
    val q = query.trim()
    val order: Comparator<Note> = when (sort) {
        SortOrder.CHANGED -> compareByDescending { it.updatedAt }
        SortOrder.CREATED -> compareByDescending { it.createdAt }
        SortOrder.TITLE -> compareBy<Note> { it.displayTitle().isEmpty() }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.displayTitle() }
        SortOrder.COLOR -> compareBy<Note> { if (it.color == 0) Int.MAX_VALUE else it.color }
            .thenByDescending { it.updatedAt }
    }
    return notes
        .filter { it.archived == archived && it.deletedAt == null }
        .filter { folder == null || q.isNotEmpty() || it.folderId == folder }
        .filter { color == null || it.color == color }
        .filter { q.isEmpty() || it.title.contains(q, ignoreCase = true) || !it.locked && it.plainText().contains(q, ignoreCase = true) }
        .sortedWith(compareByDescending<Note> { it.pinned }.then(order))
}
