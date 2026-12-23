package app.plainwright.note.data

import androidx.room.ColumnInfo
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
    /**
     * Archived notes leave the notes list and its search but are kept. Added in database version 2; notes from
     * version 1 get 0, so they stay normal notes. A trashed note keeps this, so restoring puts it back where it was.
     */
    @ColumnInfo(defaultValue = "0")
    val archived: Boolean = false,
    /**
     * When to remind you of this note, or null for no reminder. Added in database version 3. Cleared once the
     * reminder has gone off, and when the note goes to the Trash. Like pinning, it doesn't change [updatedAt].
     */
    val reminderAt: Long? = null,
    /** The [Folder] this note is in, or null for none. Added in database version 4. Moving a note doesn't change [updatedAt]. */
    val folderId: String? = null,
    /**
     * How the reminder repeats, as [app.plainwright.note.model.Repeat] writes it, or null for once. Added in database
     * version 4. Only counts while there is a [reminderAt]; a trashed note keeps it, so Undo can put the reminder back whole.
     */
    val reminderRepeat: String? = null,
    /**
     * Bold, italic and headings in [body], as [app.plainwright.note.model.RichText] writes them, or null for none. Added in
     * database version 5. The words in [body] never depend on it. A checklist has none.
     */
    val marks: String? = null,
    /**
     * The note asks for the phone's fingerprint or PIN before it opens, and shows only its title anywhere else. Added in
     * database version 5. Like the app lock, it guards the screen and doesn't encrypt the note.
     */
    @ColumnInfo(defaultValue = "0")
    val locked: Boolean = false,
)
