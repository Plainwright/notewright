package app.plainwright.note

import android.app.Application
import android.content.res.Configuration
import android.os.Build
import app.plainwright.note.data.NoteDatabase
import app.plainwright.note.data.Settings
import app.plainwright.note.lock.AppLock
import app.plainwright.note.reminder.Reminders
import app.plainwright.note.widget.NoteWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.sync.Mutex

/** Holds the one database, settings store and app lock the whole app shares. */
class NoteWrightApp : Application() {
    val database: NoteDatabase by lazy { NoteDatabase.create(this) }
    val settings: Settings by lazy { Settings(this) }
    val lock: AppLock by lazy { AppLock(this) }

    /**
     * For work that must finish even when the screen that started it goes away, such as saving a note as you
     * leave it, or a note shared from another app that closes straight after.
     */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Saves to a note run one at a time, in order, across the whole app, so an older copy never wins. */
    val writeLock = Mutex()

    private var nightMode = 0

    override fun onCreate() {
        super.onCreate()
        nightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        lock.watch()
        NoteWidgets.watch(this)
        // Android drops alarms when NoteWright is force-stopped or "Alarms & reminders" is turned off; set them again.
        Reminders.sync(this)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val night = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
        if (night == nightMode) return
        nightMode = night
        // From Android 12 widgets pick their light or dark colours themselves; before that, draw them again.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) NoteWidgets.updateAll(this)
    }
}
