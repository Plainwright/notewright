package app.plainwright.note.data

import android.content.Context
import androidx.core.content.edit
import app.plainwright.note.model.LockAfter
import app.plainwright.note.model.SortOrder
import app.plainwright.note.model.ViewMode

/** How the notes list is sorted and shown, and the app lock, remembered between visits. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var sort: SortOrder
        get() = enumOr(prefs.getString(SORT, null), SortOrder.CHANGED)
        set(value) = prefs.edit { putString(SORT, value.name) }

    var view: ViewMode
        get() = enumOr(prefs.getString(VIEW, null), ViewMode.LIST)
        set(value) = prefs.edit { putString(VIEW, value.name) }

    /** NoteWright has asked Android for permission to show notifications, once, when the first reminder was set. */
    var askedForNotifications: Boolean
        get() = prefs.getBoolean(ASKED_NOTIFICATIONS, false)
        set(value) = prefs.edit { putBoolean(ASKED_NOTIFICATIONS, value) }

    /** NoteWright asks for the phone's fingerprint, face, PIN, pattern or password before it shows any note. */
    var lockOn: Boolean
        get() = prefs.getBoolean(LOCK_ON, false)
        set(value) = prefs.edit(commit = true) { putBoolean(LOCK_ON, value) }

    /** How long NoteWright may be out of sight before it asks again. */
    var lockAfter: LockAfter
        get() = enumOr(prefs.getString(LOCK_AFTER, null), LockAfter.ONE_MINUTE)
        set(value) = prefs.edit { putString(LOCK_AFTER, value.name) }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: fallback

    private companion object {
        const val SORT = "sort"
        const val VIEW = "view"
        const val ASKED_NOTIFICATIONS = "asked_notifications"
        const val LOCK_ON = "lock_on"
        const val LOCK_AFTER = "lock_after"
    }
}
