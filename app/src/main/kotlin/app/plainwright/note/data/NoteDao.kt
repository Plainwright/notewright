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

    @Query("UPDATE notes SET deletedAt = :at WHERE id IN (:ids)")
    suspend fun moveToTrash(ids: List<String>, at: Long)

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
