package app.plainwright.note.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import app.plainwright.note.BuildConfig
import app.plainwright.note.NoteWrightApp
import app.plainwright.note.R
import app.plainwright.note.data.Folder
import app.plainwright.note.data.Note
import app.plainwright.note.model.Backup
import app.plainwright.note.model.Evernote
import app.plainwright.note.model.Folders
import app.plainwright.note.model.ReadResult
import app.plainwright.note.model.SortOrder
import app.plainwright.note.model.Trash
import app.plainwright.note.model.ViewMode
import app.plainwright.note.model.arrange
import app.plainwright.note.model.planRestore
import app.plainwright.note.reminder.Reminders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.OutputStream
import java.util.UUID

/** What the notes list shows: [notes] after filters, and [total], the number of notes in the open [folder] before them. */
data class NotesList(val notes: List<Note>, val total: Int, val folder: String? = null)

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

    private val _folder = MutableStateFlow<String?>(null)

    /** The folder that is open, or null for all notes. NoteWright always starts with all of them. */
    val folder: StateFlow<String?> = _folder.asStateFlow()

    /** Every folder, by name. */
    val folders: StateFlow<List<Folder>> =
        dao.observeFolders().map { Folders.ordered(it) }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Null until the notes have loaded, so the empty state doesn't flash. */
    val list: StateFlow<NotesList?> =
        combine(dao.observeNotes(), _sort, _colorFilter, _query, _folder) { all, sort, color, query, folder ->
            NotesList(
                notes = arrange(all, sort, color, query, folder = folder),
                total = all.count { !it.archived && (folder == null || it.folderId == folder) },
                folder = folder,
            )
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

    fun openFolder(id: String?) {
        _folder.value = id
    }

    /** Makes a folder and returns its id straight away, so notes can be put in it. */
    fun createFolder(name: String): String {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        launch { dao.upsertFolders(listOf(Folder(id, name.trim(), createdAt = now, updatedAt = now))) }
        return id
    }

    fun renameFolder(id: String, name: String) = launch { dao.renameFolder(id, name.trim(), System.currentTimeMillis()) }

    /** Deletes a folder. Its notes are kept, in no folder. */
    fun deleteFolder(id: String) {
        if (_folder.value == id) _folder.value = null
        launch {
            db.withTransaction {
                dao.emptyFolder(id)
                dao.deleteFolder(id)
            }
        }
    }

    fun setFolder(ids: Set<String>, folderId: String?) = inChunks(ids) { dao.setFolder(it, folderId) }

    fun setPinned(ids: Set<String>, pinned: Boolean) = inChunks(ids) { dao.setPinned(it, pinned) }

    fun setColor(ids: Set<String>, color: Int) = inChunks(ids) { dao.setColor(it, color) }

    fun setArchived(ids: Set<String>, archived: Boolean) = inChunks(ids) { dao.setArchived(it, archived) }

    /** Moves notes to the Trash. Their reminders go: a note in the Trash never reminds you. */
    fun moveToTrash(ids: Set<String>) = launch {
        val now = System.currentTimeMillis()
        val app = getApplication<Application>()
        val hadReminders = mutableListOf<String>()
        db.withTransaction {
            ids.chunked(CHUNK).forEach {
                hadReminders += dao.idsWithReminders(it)
                dao.moveToTrash(it, now)
            }
        }
        Reminders.cancelAlarms(app, hadReminders)
        Reminders.dismiss(app, ids)
    }

    /**
     * Takes notes out of the Trash, back to where they were. [reminders] they had before they went there, when
     * moving them is undone, come back too while they are still to come.
     */
    fun restore(ids: Set<String>, reminders: Map<String, Long> = emptyMap()) = launch {
        val now = System.currentTimeMillis()
        val back = reminders.filter { (id, at) -> id in ids && at > now }
        db.withTransaction {
            ids.chunked(CHUNK).forEach { dao.restore(it) }
            back.forEach { (id, at) -> dao.putBackReminder(id, at) }
        }
        val app = getApplication<Application>()
        back.forEach { (id, at) -> Reminders.schedule(app, id, at) }
    }

    fun deleteForever(ids: Set<String>) = inChunks(ids) { dao.deleteForever(it) }

    /**
     * Runs [change] on [ids] a few hundred at a time, all in one go. Android 9 to 11 allow at most 999 values in
     * one database query, so "Select all" on a thousand notes would otherwise crash.
     */
    private fun inChunks(ids: Set<String>, change: suspend (List<String>) -> Unit) = launch {
        db.withTransaction { ids.chunked(CHUNK).forEach { change(it) } }
    }

    fun emptyTrash() = launch { dao.emptyTrash() }

    private val _backupMessages = Channel<String>(Channel.BUFFERED)

    /** One line to show after a backup or restore, ready to read. */
    val backupMessages: Flow<String> = _backupMessages.receiveAsFlow()

    /** Writes every note, archived and trashed ones too, into the file the person just created. */
    fun backUp(uri: Uri) = launch {
        val app = getApplication<Application>()
        val message = try {
            val notes = dao.all()
            val folders = dao.folders()
            val bytes = withContext(Dispatchers.Default) {
                Backup.write(notes, BuildConfig.VERSION_NAME, System.currentTimeMillis(), folders).toByteArray(Charsets.UTF_8)
            }
            withContext(Dispatchers.IO) { openForWriting(uri).use { it.write(bytes) } }
            app.resources.getQuantityString(R.plurals.backup_saved, notes.size, notes.size)
        } catch (e: Exception) {
            app.getString(R.string.backup_failed)
        } catch (e: OutOfMemoryError) {
            app.getString(R.string.backup_failed)
        }
        _backupMessages.send(message)
    }

    /** Reads a backup and merges it into the notes on the phone. Nothing on the phone is deleted. */
    fun restoreBackup(uri: Uri) = launch {
        val app = getApplication<Application>()
        val res = app.resources
        // Reading and checking the file happen off the main thread, so a big backup can't freeze the app.
        val read = try {
            val text = withContext(Dispatchers.IO) { readText(uri) }
            withContext(Dispatchers.Default) { Backup.read(text) }
        } catch (e: Exception) {
            null
        } catch (e: OutOfMemoryError) {
            null
        }
        val message = when (val result = read) {
            null -> app.getString(R.string.restore_cant_open)
            ReadResult.NotABackup -> app.getString(R.string.restore_not_backup)
            is ReadResult.OtherApp -> app.getString(R.string.restore_other_app)
            ReadResult.NewerFormat -> app.getString(R.string.restore_newer)
            ReadResult.Damaged -> app.getString(R.string.restore_damaged)
            is ReadResult.Ok -> try {
                val plan = db.withTransaction {
                    planRestore(dao.all(), result.notes, phoneFolders = dao.folders(), backupFolders = result.folders).also {
                        if (it.folders.isNotEmpty()) dao.upsertFolders(it.folders)
                        if (it.write.isNotEmpty()) dao.upsertAll(it.write)
                    }
                }
                // Restored notes may bring reminders still to come.
                if (plan.write.isNotEmpty()) Reminders.sync(nw)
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

    private val _importing = MutableStateFlow(false)

    /** An Evernote file is being read. A big one takes a while. */
    val importing: StateFlow<Boolean> = _importing.asStateFlow()

    /**
     * Adds the notes of an Evernote export, in a folder named after the file, which Evernote names after the notebook.
     * Notes that came in before are left alone, so importing a file again adds only what is new in it.
     */
    fun importEvernote(uri: Uri) {
        if (_importing.value) return
        _importing.value = true
        launch {
            val message = try {
                importedFrom(uri)
            } catch (e: Exception) {
                getApplication<Application>().getString(R.string.restore_cant_open)
            } catch (e: OutOfMemoryError) {
                getApplication<Application>().getString(R.string.import_too_big)
            } finally {
                _importing.value = false
            }
            _backupMessages.send(message)
        }
    }

    private suspend fun importedFrom(uri: Uri): String {
        val app = getApplication<Application>()
        val res = app.resources
        val now = System.currentTimeMillis()
        val file = withContext(Dispatchers.IO) {
            val input = app.contentResolver.openInputStream(uri) ?: error("Can't open the file")
            input.buffered().use { Evernote.read(it, now) }
        } ?: return app.getString(R.string.import_not_evernote)
        val name = Evernote.folderName(withContext(Dispatchers.IO) { fileName(uri) })
        val added = db.withTransaction {
            val here = dao.ids().toHashSet()
            val new = file.notes.filter { it.id !in here }.distinctBy { it.id }
            if (new.isNotEmpty()) {
                val folder = dao.folders().firstOrNull { it.name.trim().equals(name, ignoreCase = true) }
                    ?: Folder(UUID.randomUUID().toString(), name, createdAt = now, updatedAt = now).also { dao.upsertFolders(listOf(it)) }
                new.chunked(CHUNK).forEach { part -> dao.upsertAll(part.map { it.copy(folderId = folder.id) }) }
            }
            new
        }
        if (added.any { it.reminderAt != null }) Reminders.sync(nw)
        return listOfNotNull(
            when {
                file.notes.isEmpty() -> app.getString(R.string.import_empty)
                added.isEmpty() -> app.getString(R.string.import_nothing_new)
                else -> res.getQuantityString(R.plurals.import_added, added.size, added.size, name)
            },
            if (file.filesLeftOut > 0 && added.isNotEmpty()) {
                res.getQuantityString(R.plurals.import_files_left_out, file.filesLeftOut, file.filesLeftOut)
            } else {
                null
            },
            if (file.cutShort) app.getString(R.string.import_cut_short) else null,
        ).joinToString(" ")
    }

    private fun fileName(uri: Uri): String {
        val resolver = getApplication<Application>().contentResolver
        return runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
        }.getOrNull().orEmpty()
    }

    /**
     * Opens the chosen file for writing from the start. "wt" empties it first: some file apps ignore that a
     * plain "w" should, and a shorter backup written over a longer file would end in leftover bytes and be
     * damaged. A few file apps don't know "wt", so those get "w".
     */
    private fun openForWriting(uri: Uri): OutputStream {
        val resolver = getApplication<Application>().contentResolver
        val stream = try {
            resolver.openOutputStream(uri, "wt")
        } catch (e: IllegalArgumentException) {
            null
        } catch (e: FileNotFoundException) {
            null
        } catch (e: UnsupportedOperationException) {
            null
        }
        return stream ?: resolver.openOutputStream(uri, "w") ?: error("No file to write to")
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
        /**
         * Far more than any phone's notes (about 30 million letters); a bigger file isn't a NoteWright backup.
         * Kept well below what a small phone can hold in memory while reading the file.
         */
        const val MAX_BACKUP_BYTES = 32L * 1024 * 1024

        /** Notes changed per database query, safely under the 999 values older Android versions allow. */
        const val CHUNK = 500
    }
}
