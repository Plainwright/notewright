package app.plainwright.note.ui

import android.content.res.Resources
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import app.plainwright.note.R
import app.plainwright.note.data.Note
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Something a list announces once, with Undo to take it back. [reminders] are the reminders the notes lost by going
 * to the Trash, which Undo puts back while they are still to come.
 */
data class NoteMessage(val ids: Set<String>, val kind: Kind, val reminders: Map<String, Long> = emptyMap()) {
    enum class Kind { TRASHED, EMPTY_TRASHED, ARCHIVED, UNARCHIVED }
}

/** Shows [message] in [snackbar]; Undo puts the notes back where they were. */
fun CoroutineScope.announce(message: NoteMessage, snackbar: SnackbarHostState, res: Resources, vm: NotesViewModel) {
    launch {
        val count = message.ids.size
        val text = when (message.kind) {
            NoteMessage.Kind.TRASHED -> res.getQuantityString(R.plurals.moved_to_trash, count, count)
            NoteMessage.Kind.EMPTY_TRASHED -> res.getString(R.string.empty_note_trashed)
            NoteMessage.Kind.ARCHIVED -> res.getQuantityString(R.plurals.archived_count, count, count)
            NoteMessage.Kind.UNARCHIVED -> res.getQuantityString(R.plurals.unarchived_count, count, count)
        }
        val result = snackbar.showSnackbar(text, res.getString(R.string.undo), duration = SnackbarDuration.Short)
        if (result == SnackbarResult.ActionPerformed) {
            when (message.kind) {
                NoteMessage.Kind.TRASHED, NoteMessage.Kind.EMPTY_TRASHED -> vm.restore(message.ids, message.reminders)
                NoteMessage.Kind.ARCHIVED -> vm.setArchived(message.ids, false)
                NoteMessage.Kind.UNARCHIVED -> vm.setArchived(message.ids, true)
            }
        }
    }
}

/** The reminders of [notes] among [ids], to put back if moving them to the Trash is undone. */
fun remindersOf(notes: List<Note>?, ids: Set<String>): Map<String, Long> =
    notes.orEmpty().mapNotNull { note -> note.reminderAt?.takeIf { note.id in ids }?.let { note.id to it } }.toMap()
