package app.plainwright.note.widget

import app.plainwright.note.data.Note
import app.plainwright.note.data.NoteKind
import app.plainwright.note.model.Checklist
import app.plainwright.note.model.displayTitle
import app.plainwright.note.model.previewText

/** One line of a note widget: plain text, or a checklist item with its tick. */
data class WidgetLine(val text: String, val checked: Boolean? = null)

/** What a note widget shows. Kept apart from Android's widget views so it can be tested on its own. */
sealed interface WidgetContent {
    /** The widget has no note yet: tapping it picks one. */
    data object Choose : WidgetContent

    /** Its note was deleted for good: tapping it picks another. */
    data object Gone : WidgetContent

    /**
     * Its note is in the Trash: tapping it picks another, and restoring the note brings it back. The [title] is
     * null while the app lock is on.
     */
    data class Trashed(val title: String?) : WidgetContent

    /** The app lock is on, or the note is locked: no words from the note, only its [color]. Tapping it unlocks NoteWright and opens the note. */
    data class Locked(val noteId: String, val color: Int) : WidgetContent

    /** The note itself, in its [color]; tapping it opens the note. */
    data class Show(val noteId: String, val title: String, val lines: List<WidgetLine>, val color: Int) : WidgetContent

    companion object {
        /** A widget scrolls through at most this many lines; the rest is one tap away in the note. */
        const val MAX_LINES = 200

        /** And at most this many letters. */
        const val MAX_CHARS = 20_000

        /** One line holds at most this many, so it stays small for the launcher to draw. */
        const val MAX_LINE_CHARS = 2_000

        /**
         * The content for a widget showing [note]. [chosen] is false while the widget has no note picked, and
         * [locked] is true while the app lock is on, so no note's words reach the home screen. Nor do a locked note's.
         */
        fun of(note: Note?, chosen: Boolean, locked: Boolean = false): WidgetContent = when {
            !chosen -> Choose
            note == null -> Gone
            note.deletedAt != null -> Trashed(if (locked || note.locked) null else note.displayTitle())
            locked || note.locked -> Locked(note.id, note.color)
            else -> Show(note.id, title(note), lines(note), note.color)
        }

        private fun title(note: Note): String = when (note.kind) {
            NoteKind.TEXT -> note.displayTitle()
            NoteKind.CHECKLIST -> note.title.trim()
        }

        private fun lines(note: Note): List<WidgetLine> {
            val lines = when (note.kind) {
                NoteKind.TEXT -> note.previewText().ifEmpty { null }?.lines().orEmpty().map { WidgetLine(it) }
                // Open items first, then ticked ones, as in the note.
                NoteKind.CHECKLIST -> Checklist.ordered(Checklist.parse(note.body))
                    .filter { it.text.isNotBlank() }
                    .map { WidgetLine(it.text.trim(), it.checked) }
            }
            var chars = 0
            return lines.take(MAX_LINES).takeWhile { line ->
                val fits = chars < MAX_CHARS
                chars += line.text.length + 1
                fits
            }.map { if (it.text.length > MAX_LINE_CHARS) it.copy(text = it.text.take(MAX_LINE_CHARS)) else it }
        }
    }
}
