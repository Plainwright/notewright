package app.plainwright.note.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class NoteKind { TEXT, CHECKLIST }

/**
 * One note. A checklist keeps its items in [body], one per line, as `[ ] text` or `[x] text`
 * (see [app.plainwright.note.model.Checklist]), so turning a note into a checklist and back keeps the text.
 */
@Entity(tableName = "notes", indices = [Index("deletedAt")])
data class Note(
    @PrimaryKey val id: String,
    val kind: NoteKind = NoteKind.TEXT,
    val title: String = "",
    val body: String = "",
    /** 0 is no colour; 1 to 8 pick one of [app.plainwright.note.ui.NoteColors]. */
    val color: Int = 0,
    val pinned: Boolean = false,
    val createdAt: Long,
    /** Last time the words changed. Pinning or colouring a note doesn't count. */
    val updatedAt: Long,
    /** When the note went to the Trash, or null for a normal note. */
    val deletedAt: Long? = null,
)
