package app.plainwright.note.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.plainwright.note.NoteWrightApp
import app.plainwright.note.data.Note
import app.plainwright.note.model.SortOrder
import app.plainwright.note.model.Trash
import app.plainwright.note.model.ViewMode
import app.plainwright.note.model.arrange
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the notes list shows: [notes] after filters, and [total], the number of notes before them. */
data class NotesList(val notes: List<Note>, val total: Int)

/** The notes list and the Trash. */
class NotesViewModel(app: Application) : AndroidViewModel(app) {
    private val nw = app as NoteWrightApp
    private val dao = nw.database.notes()
    private val settings = nw.settings

    private val _sort = MutableStateFlow(settings.sort)
    val sort: StateFlow<SortOrder> = _sort.asStateFlow()
    private val _view = MutableStateFlow(settings.view)
    val view: StateFlow<ViewMode> = _view.asStateFlow()
    private val _colorFilter = MutableStateFlow<Int?>(null)
    val colorFilter: StateFlow<Int?> = _colorFilter.asStateFlow()
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    /** Null until the notes have loaded, so the empty state doesn't flash. */
    val list: StateFlow<NotesList?> =
        combine(dao.observeNotes(), _sort, _colorFilter, _query) { all, sort, color, query ->
            NotesList(arrange(all, sort, color, query), all.size)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val trash: StateFlow<List<Note>?> =
        dao.observeTrash().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch { dao.deleteTrashedBefore(Trash.cutoff(System.currentTimeMillis())) }
    }

    fun setSort(value: SortOrder) {
        _sort.value = value
        settings.sort = value
    }

    fun setView(value: ViewMode) {
        _view.value = value
        settings.view = value
    }

    fun setColorFilter(value: Int?) {
        _colorFilter.value = value
    }

    fun setQuery(value: String) {
        _query.value = value
    }

    fun setPinned(ids: Set<String>, pinned: Boolean) = launch { dao.setPinned(ids.toList(), pinned) }

    fun setColor(ids: Set<String>, color: Int) = launch { dao.setColor(ids.toList(), color) }

    fun moveToTrash(ids: Set<String>) = launch { dao.moveToTrash(ids.toList(), System.currentTimeMillis()) }

    fun restore(ids: Set<String>) = launch { dao.restore(ids.toList()) }

    fun deleteForever(ids: Set<String>) = launch { dao.deleteForever(ids.toList()) }

    fun emptyTrash() = launch { dao.emptyTrash() }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
