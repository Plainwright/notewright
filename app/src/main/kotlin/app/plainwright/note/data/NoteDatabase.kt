package app.plainwright.note.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * The notes, stored only on this phone.
 *
 * Every version's layout is kept in app/schemas. Never change an old version: add a migration instead, so the
 * notes people already have move forward. Version 2 (NoteWright 0.0.3) added the `archived` column, version 3
 * (NoteWright 0.0.6) the `reminderAt` column, version 4 (NoteWright 0.3.0) folders and repeating reminders,
 * version 5 (NoteWright 0.4.0) text formatting and locked notes.
 */
@Database(
    entities = [Note::class, Folder::class],
    version = 5,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
    ],
)
abstract class NoteDatabase : RoomDatabase() {
    abstract fun notes(): NoteDao

    companion object {
        fun create(context: Context): NoteDatabase =
            Room.databaseBuilder(context, NoteDatabase::class.java, "notes.db").build()
    }
}
