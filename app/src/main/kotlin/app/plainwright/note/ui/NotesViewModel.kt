package app.plainwright.note.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import app.plainwright.note.BuildConfig
import app.plainwright.note.NoteWrightApp
import app.plainwright.note.R
import app.plainwright.note.data.Note
import app.plainwright.note.model.Backup
import app.plainwright.note.model.ReadResult
import app.plainwright.note.model.SortOrder
import app.plainwright.note.model.Trash
import app.plainwright.note.model.ViewMode
import app.plainwright.note.model.arrange
import app.plainwright.note.model.planRestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** What the notes list shows: [notes] after filters, and [total], the number of notes before them. */
data class NotesList(val notes: List<Note>, val total: Int)

/** The notes list, the Archive, the Trash, and backups. */
class NotesViewModel(app: Application) : AndroidViewModel(app) {
    private val nw = app as NoteWrightApp
    private val db = nw.database
    private val dao = db.notes()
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
            NotesList(arrange(all, sort, color, query), all.count { !it.archived })
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Archived notes, in the same order as the notes list. */
    val archive: StateFlow<List<Note>?> =
        combine(dao.observeNotes(), _sort) { all, sort -> arrange(all, sort, null, "", archived = true) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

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

    fun setArchived(ids: Set<String>, archived: Boolean) = launch { dao.setArchived(ids.toList(), archived) }

    fun moveToTrash(ids: Set<String>) = launch { dao.moveToTrash(ids.toList(), System.currentTimeMillis()) }

    fun restore(ids: Set<String>) = launch { dao.restore(ids.toList()) }

    fun deleteForever(ids: Set<String>) = launch { dao.deleteForever(ids.toList()) }

    fun emptyTrash() = launch { dao.emptyTrash() }

    private val _backupMessages = Channel<String>(Channel.BUFFERED)

    /** One line to show after a backup or restore, ready to read. */
    val backupMessages: Flow<String> = _backupMessages.receiveAsFlow()

    /** Writes every note, archived and trashed ones too, into the file the person just created. */
    fun backUp(uri: Uri) = launch {
        val app = getApplication<Application>()
        val message = try {
            val notes = dao.all()
            val text = Backup.write(notes, BuildConfig.VERSION_NAME, System.currentTimeMillis())
            withContext(Dispatchers.IO) {
                val out = app.contentResolver.openOutputStream(uri, "w") ?: error("No file to write to")
                out.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            }
            app.resources.getQuantityString(R.plurals.backup_saved, notes.size, notes.size)
        } catch (e: Exception) {
            app.getString(R.string.backup_failed)
        }
        _backupMessages.send(message)
    }

    /** Reads a backup and merges it into the notes on the phone. Nothing on the phone is deleted. */
    fun restoreBackup(uri: Uri) = launch {
        val app = getApplication<Application>()
        val res = app.resources
        val text = try {
            withContext(Dispatchers.IO) { readText(uri) }
        } catch (e: Exception) {
            null
        }
        val message = when (val result = if (text == null) null else Backup.read(text)) {
            null -> app.getString(R.string.restore_cant_open)
            ReadResult.NotABackup -> app.getString(R.string.restore_not_backup)
            is ReadResult.OtherApp -> app.getString(R.string.restore_other_app)
            ReadResult.NewerFormat -> app.getString(R.string.restore_newer)
            ReadResult.Damaged -> app.getString(R.string.restore_damaged)
            is ReadResult.Ok -> try {
                val plan = db.withTransaction {
                    planRestore(dao.all(), result.notes).also { if (it.write.isNotEmpty()) dao.upsertAll(it.write) }
                }
                if (result.notes.isEmpty()) {
                    app.getString(R.string.restore_empty)
                } else {
                    res.getQuantityString(R.plurals.restore_summary, plan.added, plan.added, plan.updated, plan.unchanged)
                }
            } catch (e: Exception) {
                app.getString(R.string.restore_failed)
            }
        }
        _backupMessages.send(message)
    }

    /** The file's text, or "" when it's too big to be a NoteWright backup. */
    private fun readText(uri: Uri): String {
        val input = getApplication<Application>().contentResolver.openInputStream(uri) ?: error("Can't open the file")
        input.use { stream ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = stream.read(buffer)
                if (n < 0) break
                out.write(buffer, 0, n)
                if (out.size() > MAX_BACKUP_BYTES) return "" // read as "not a backup"
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    private companion object {
        /** Far more than any phone's notes; a bigger file isn't a NoteWright backup. */
        const val MAX_BACKUP_BYTES = 100L * 1024 * 1024
    }
}
