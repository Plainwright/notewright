package app.plainwright.note.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    /** Every note outside the Trash, archived ones included. */
    @Query("SELECT * FROM notes WHERE deletedAt IS NULL")
    fun observeNotes(): Flow<List<Note>>

    /** Every note, archived and trashed ones too, as it changes: what the home-screen widgets watch. */
    @Query("SELECT * FROM notes")
    fun observeAll(): Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun get(id: String): Note?

    /** The notes with these [ids] that exist, in any order. Only for a few ids, such as the notes on widgets. */
    @Query("SELECT * FROM notes WHERE id IN (:ids)")
    suspend fun getMany(ids: List<String>): List<Note>

    /** Every note, archived and trashed ones too, for a backup. */
    @Query("SELECT * FROM notes")
    suspend fun all(): List<Note>

    @Upsert
    suspend fun upsert(note: Note)

    @Upsert
    suspend fun upsertAll(notes: List<Note>)

    @Query("UPDATE notes SET archived = :archived WHERE id IN (:ids)")
    suspend fun setArchived(ids: List<String>, archived: Boolean)

    /** Moves notes to the Trash. Their reminders go: a note in the Trash never reminds you. */
    @Query("UPDATE notes SET deletedAt = :at, reminderAt = NULL WHERE id IN (:ids)")
    suspend fun moveToTrash(ids: List<String>, at: Long)

    /** Notes outside the Trash that have a reminder, gone off or not. */
    @Query("SELECT * FROM notes WHERE reminderAt IS NOT NULL AND deletedAt IS NULL")
    suspend fun withReminders(): List<Note>

    /** Which of these [ids] have a reminder. */
    @Query("SELECT id FROM notes WHERE id IN (:ids) AND reminderAt IS NOT NULL")
    suspend fun idsWithReminders(ids: List<String>): List<String>

    /** Sets or removes ([at] null) a note's reminder. A note in the Trash keeps none. */
    @Query("UPDATE notes SET reminderAt = :at WHERE id = :id AND deletedAt IS NULL")
    suspend fun setReminder(id: String, at: Long?)

    /**
     * Clears the reminder at [at] once it has gone off. Returns 0 when the reminder was already cleared or
     * changed in the meantime, so one reminder never shows twice.
     */
    @Query("UPDATE notes SET reminderAt = NULL WHERE id = :id AND reminderAt = :at")
    suspend fun clearReminder(id: String, at: Long): Int

    /** The note's reminder as it changes, for the open note. */
    @Query("SELECT reminderAt FROM notes WHERE id = :id")
    fun observeReminder(id: String): Flow<Long?>

    @Query("UPDATE notes SET deletedAt = NULL WHERE id IN (:ids)")
    suspend fun restore(ids: List<String>)

    @Query("UPDATE notes SET pinned = :pinned WHERE id IN (:ids)")
    suspend fun setPinned(ids: List<String>, pinned: Boolean)

    @Query("UPDATE notes SET color = :color WHERE id IN (:ids)")
    suspend fun setColor(ids: List<String>, color: Int)

    @Query("DELETE FROM notes WHERE id IN (:ids) AND deletedAt IS NOT NULL")
    suspend fun deleteForever(ids: List<String>)

    @Query("DELETE FROM notes WHERE deletedAt IS NOT NULL")
    suspend fun emptyTrash()

    @Query("DELETE FROM notes WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun deleteTrashedBefore(before: Long)
}
