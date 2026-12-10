package app.plainwright.note.data

import android.content.Context
import androidx.core.content.edit
import app.plainwright.note.model.SortOrder
import app.plainwright.note.model.ViewMode

/** How the notes list is sorted and shown, remembered between visits. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var sort: SortOrder
        get() = enumOr(prefs.getString(SORT, null), SortOrder.CHANGED)
        set(value) = prefs.edit { putString(SORT, value.name) }

    var view: ViewMode
        get() = enumOr(prefs.getString(VIEW, null), ViewMode.LIST)
        set(value) = prefs.edit { putString(VIEW, value.name) }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: fallback

    private companion object {
        const val SORT = "sort"
        const val VIEW = "view"
    }
}
