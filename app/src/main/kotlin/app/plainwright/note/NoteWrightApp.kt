package app.plainwright.note

import android.app.Application
import app.plainwright.note.data.NoteDatabase
import app.plainwright.note.data.Settings

/** Holds the one database and settings store the whole app shares. */
class NoteWrightApp : Application() {
    val database: NoteDatabase by lazy { NoteDatabase.create(this) }
    val settings: Settings by lazy { Settings(this) }
}
