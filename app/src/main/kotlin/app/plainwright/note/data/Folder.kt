package app.plainwright.note.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A folder for notes. A note is in one folder at most ([Note.folderId]). Added in database version 4. */
@Entity(tableName = "folders")
data class Folder(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long,
    /** Last time it was renamed. */
    val updatedAt: Long,
)
