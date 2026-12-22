package app.plainwright.note.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.plainwright.note.NoteWrightApp
import app.plainwright.note.data.Note
import app.plainwright.note.data.NoteKind
import app.plainwright.note.model.Checklist
import app.plainwright.note.model.ChecklistItem
import app.plainwright.note.model.ReminderTimes
import app.plainwright.note.model.Repeat
import app.plainwright.note.model.RepeatUnit
import app.plainwright.note.reminder.Reminders
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/** A checklist row while it's being edited; [key] keeps focus and animation steady while text changes. */
data class EditItem(val key: Long, val text: String, val checked: Boolean)

data class EditorState(
    val id: String = "",
    val loaded: Boolean = false,
    val kind: NoteKind = NoteKind.TEXT,
    val title: String = "",
    val body: String = "",
    val items: List<EditItem> = emptyList(),
    val color: Int = 0,
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val createdAt: Long = 0,
    /**
     * When the note's reminder goes off, or null. Shown here, but the database holds it: saving the note's words
     * never writes it, so a reminder that goes off while the note is open stays gone.
     */
    val reminderAt: Long? = null,
    /** How the reminder repeats, or null for once. Held by the database too. */
    val repeat: Repeat? = null,
    /** The folder the note is in, or null. */
    val folderId: String? = null,
    /** The note was asked for but is in the Trash (opened from a widget a moment after it was trashed). */
    val gone: Boolean = false,
) {
    val isBlank: Boolean
        get() = title.isBlank() && when (kind) {
            NoteKind.TEXT -> body.isBlank()
            NoteKind.CHECKLIST -> items.all { it.text.isBlank() }
        }

    /** The body as stored: text as typed, or the checklist without its empty rows. */
    fun storedBody(): String = when (kind) {
        NoteKind.TEXT -> body
        NoteKind.CHECKLIST -> Checklist.format(items.filter { it.text.isNotBlank() }.map { ChecklistItem(it.text, it.checked) })
    }
}

/**
 * Edits one note at a time and saves as you type. There is no Save button: leaving the note keeps it,
 * and a note left empty is not kept.
 *
 * Saves run in the app's own scope, not this screen's, so they finish even when the screen closes right after,
 * as it does when a note shared from another app is left.
 */
class EditorViewModel(app: Application) : AndroidViewModel(app) {
    private val nw = app as NoteWrightApp
    private val dao = nw.database.notes()
    private val saves = nw.scope

    /**
     * The note as it is being edited. This is Compose state, not a Flow: text fields must see each change in the
     * same frame it's typed, or fast typing and autocorrect can drop letters or move the cursor.
     */
    var state by mutableStateOf(EditorState())
        private set

    private var nextKey = 0L
    private var saveJob: Job? = null
    /** Follows the open note's reminder in the database: it clears itself when it goes off. */
    private var reminderJob: Job? = null
    private var stored = false
    private var wordsChanged = false
    private var detailsChanged = false
    /** Saves run one at a time, in order, so an older copy never overwrites a newer one. */
    private val writeLock = nw.writeLock

    /** Opens note [id]. If it doesn't exist yet, starts a new note of [newKind] with that id, in folder [newFolder]. */
    fun open(id: String, newKind: NoteKind, newFolder: String? = null) {
        if (state.id == id) return
        // Keep what was typed in the note open before, if another one opens without leaving it first.
        if (state.loaded) saveNow()
        saveJob?.cancel()
        reminderJob?.cancel()
        wordsChanged = false
        detailsChanged = false
        stored = false
        state = EditorState(id = id)
        // Opening the note answers its reminder, so the notification can go.
        Reminders.dismiss(nw, listOf(id))
        viewModelScope.launch {
            // Wait for saves still running, so a note left a moment ago opens with its latest words.
            val note = writeLock.withLock { dao.get(id) }
            if (state.id != id) return@launch
            if (note?.deletedAt != null) {
                // Never edit a trashed note here: saving it would quietly take it out of the Trash.
                state = EditorState(id = id, gone = true)
                return@launch
            }
            stored = note != null
            state = note?.toState() ?: EditorState(
                id = id,
                loaded = true,
                kind = newKind,
                items = if (newKind == NoteKind.CHECKLIST) listOf(newItem("")) else emptyList(),
                createdAt = System.currentTimeMillis(),
                folderId = newFolder,
            )
            reminderJob = viewModelScope.launch {
                dao.observeReminder(id).distinctUntilChanged().collect { reminder ->
                    val at = reminder?.reminderAt
                    val repeat = Repeat.parse(reminder?.reminderRepeat).takeIf { at != null }
                    if (state.id == id && state.loaded && (state.reminderAt != at || state.repeat != repeat)) {
                        state = state.copy(reminderAt = at, repeat = repeat)
                    }
                }
            }
        }
    }

    fun setTitle(value: String) = changeWords { it.copy(title = value) }

    fun setBody(value: String) = changeWords { it.copy(body = value) }

    fun setItemText(key: Long, text: String) =
        changeWords { s -> s.copy(items = s.items.map { if (it.key == key) it.copy(text = text) else it }) }

    fun toggleItem(key: Long) =
        changeWords { s -> s.copy(items = s.items.map { if (it.key == key) it.copy(checked = !it.checked) else it }) }

    /** Adds an empty item after [afterKey], or at the end of the open items, and returns its key. */
    fun addItem(afterKey: Long?, text: String = ""): Long {
        val item = newItem(text)
        changeWords { s ->
            val index = s.items.indexOfFirst { it.key == afterKey }
            val items = s.items.toMutableList()
            if (index >= 0) items.add(index + 1, item) else items.add(item)
            s.copy(items = items)
        }
        return item.key
    }

    /**
     * Puts typed or pasted [text] with line breaks into item [key]: its first line stays in the item and each
     * further line becomes a new item below it (see [Checklist.splitTyped]). Returns the key of the last new item,
     * where the cursor goes next.
     */
    fun splitItem(key: Long, text: String): Long {
        val lines = Checklist.splitTyped(text)
        val added = lines.drop(1).map { newItem(it) }
        changeWords { s ->
            val items = s.items.map { if (it.key == key) it.copy(text = lines.first()) else it }.toMutableList()
            val index = items.indexOfFirst { it.key == key }
            if (index >= 0) items.addAll(index + 1, added) else items.addAll(added)
            s.copy(items = items)
        }
        return added.lastOrNull()?.key ?: key
    }

    fun removeItem(key: Long) = changeWords { s -> s.copy(items = s.items.filterNot { it.key == key }) }

    fun setColor(color: Int) = changeDetails { it.copy(color = color) }

    fun setFolder(folderId: String?) = changeDetails { it.copy(folderId = folderId) }

    fun togglePinned() = changeDetails { it.copy(pinned = !it.pinned) }

    /** NoteWright has already asked once to show notifications; it asks only the first time a reminder is set. */
    var askedForNotifications: Boolean
        get() = nw.settings.askedForNotifications
        set(value) {
            nw.settings.askedForNotifications = value
        }

    /**
     * Sets the note's reminder for [first], repeating by [unit] or just once (null), or removes it with null. The note is
     * saved first, so it's there to be reminded of. A note with nothing in it gets no reminder.
     */
    fun setReminder(first: Long?, unit: RepeatUnit? = null) {
        val s = state
        if (!s.loaded || (first != null && s.isBlank)) return
        saveNow()
        val zone = ZoneId.systemDefault()
        var at = first
        var repeat: Repeat? = null
        if (first != null && unit != null) {
            val here = Instant.ofEpochMilli(first).atZone(zone)
            // Every weekday, set on a Saturday, starts on Monday.
            val day = if (unit == RepeatUnit.WEEKDAY) Repeat.weekdayOnOrAfter(here.toLocalDate()) else here.toLocalDate()
            repeat = Repeat.starting(unit, 1, day)
            at = ReminderTimes.at(day, here.toLocalTime(), zone)
        }
        state = s.copy(reminderAt = at, repeat = repeat)
        val id = s.id
        saves.launch {
            // Waits for the save just started, so a new note is in the database by now.
            val set = writeLock.withLock {
                val note = dao.get(id)
                if (note == null || note.deletedAt != null) {
                    false
                } else {
                    dao.setReminder(id, at, repeat?.encode())
                    true
                }
            }
            if (!set) return@launch
            if (at == null) Reminders.cancel(nw, id) else Reminders.schedule(nw, id, at)
        }
    }

    /** Turns a note into a checklist (one item per line) or a checklist into a note (one line per item). */
    fun convert() = changeWords { s ->
        when (s.kind) {
            NoteKind.TEXT -> s.copy(
                kind = NoteKind.CHECKLIST,
                body = "",
                items = Checklist.fromText(s.body).map { newItem(it.text) }.ifEmpty { listOf(newItem("")) },
            )
            NoteKind.CHECKLIST -> s.copy(
                kind = NoteKind.TEXT,
                body = Checklist.toText(s.items.filter { it.text.isNotBlank() }.map { ChecklistItem(it.text, it.checked) }),
                items = emptyList(),
            )
        }
    }

    /** Saves a copy of this note as a new note. */
    fun makeCopy() {
        val s = state
        if (!s.loaded || s.isBlank) return
        val now = System.currentTimeMillis()
        saves.launch {
            writeLock.withLock { dao.upsert(s.toNote(id = UUID.randomUUID().toString(), createdAt = now, updatedAt = now)) }
        }
    }

    /** Saves [note], made outside the editor from text another app shared, before the editor opens it. */
    fun saveNew(note: Note) {
        saves.launch { writeLock.withLock { dao.upsert(note) } }
    }

    /** Saves straight away, for example when the app goes to the background. */
    fun saveNow() {
        saveJob?.cancel()
        saveSnapshot()
    }

    /**
     * Leaves the note: saves it, or, when it was left empty, sends it to the Trash.
     * [onEmptyTrashed] gets the id of a saved note that was emptied and moved to the Trash, and the reminder it lost.
     */
    fun close(onEmptyTrashed: (String, Long?) -> Unit) {
        saveJob?.cancel()
        val s = state
        val wasStored = stored
        val words = wordsChanged
        val details = detailsChanged
        reset()
        if (!s.loaded) return
        saves.launch {
            if (s.isBlank) {
                if (wasStored) {
                    writeLock.withLock { dao.moveToTrash(listOf(s.id), System.currentTimeMillis()) }
                    Reminders.cancel(nw, s.id)
                    onEmptyTrashed(s.id, s.reminderAt)
                }
            } else {
                persist(s, words, details)
            }
        }
    }

    /** Sends the note to the Trash and leaves it. Returns false when there was nothing saved to move. */
    fun moveToTrash(): Boolean {
        saveJob?.cancel()
        val s = state
        val wasStored = stored
        reset()
        if (!s.loaded) return false
        if (!wasStored && s.isBlank) return false
        saves.launch {
            writeLock.withLock {
                if (!wasStored) dao.upsert(s.toNote(updatedAt = System.currentTimeMillis()))
                // The note's reminder goes with it: a note in the Trash never reminds you.
                dao.moveToTrash(listOf(s.id), System.currentTimeMillis())
            }
            Reminders.cancel(nw, s.id)
        }
        return true
    }

    /**
     * Archives the note (or takes it out of the Archive) and leaves it. Returns false when there was nothing
     * to keep, because the note was never saved and is empty.
     */
    fun setArchived(archived: Boolean): Boolean {
        saveJob?.cancel()
        val s = state
        val words = wordsChanged
        reset()
        if (!s.loaded || s.isBlank) return false
        saves.launch { persist(s.copy(archived = archived), words, details = true) }
        return true
    }

    private fun reset() {
        reminderJob?.cancel()
        stored = false
        wordsChanged = false
        detailsChanged = false
        state = EditorState()
    }

    private fun changeWords(change: (EditorState) -> EditorState) {
        if (!state.loaded) return
        state = change(state)
        wordsChanged = true
        scheduleSave()
    }

    private fun changeDetails(change: (EditorState) -> EditorState) {
        if (!state.loaded) return
        state = change(state)
        detailsChanged = true
        scheduleSave()
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(400)
            saveSnapshot()
        }
    }

    /** Saves the note as it is now. The save itself runs on its own, so leaving the note can't cut it short. */
    private fun saveSnapshot() {
        val s = state
        val words = wordsChanged
        val details = detailsChanged
        wordsChanged = false
        detailsChanged = false
        saves.launch { persist(s, words, details) }
    }

    /** Writes [s] unless it's empty or unchanged. Pinning or colouring keeps the "last changed" date. */
    private suspend fun persist(s: EditorState, words: Boolean, details: Boolean) {
        if (!s.loaded || s.isBlank || (!words && !details)) return
        writeLock.withLock {
            // Read even for a new note: a save started a moment ago, or a reminder, may have stored it already.
            val existing = dao.get(s.id)
            val now = System.currentTimeMillis()
            // The reminder stays as the database has it; only setReminder changes it.
            dao.upsert(
                s.toNote(updatedAt = if (words || existing == null) now else existing.updatedAt)
                    .copy(reminderAt = existing?.reminderAt, reminderRepeat = existing?.reminderRepeat),
            )
        }
        if (s.id == state.id) stored = true
    }

    private fun newItem(text: String) = EditItem(nextKey++, text, false)

    private fun Note.toState() = EditorState(
        id = id,
        loaded = true,
        kind = kind,
        title = title,
        body = if (kind == NoteKind.TEXT) body else "",
        items = if (kind == NoteKind.CHECKLIST) {
            Checklist.parse(body).map { EditItem(nextKey++, it.text, it.checked) }.ifEmpty { listOf(newItem("")) }
        } else {
            emptyList()
        },
        color = color,
        pinned = pinned,
        archived = archived,
        createdAt = createdAt,
        reminderAt = reminderAt,
        repeat = Repeat.parse(reminderRepeat).takeIf { reminderAt != null },
        folderId = folderId,
    )

    private fun EditorState.toNote(
        id: String = this.id,
        createdAt: Long = this.createdAt,
        updatedAt: Long,
    ) = Note(
        id = id,
        kind = kind,
        title = title,
        body = storedBody(),
        color = color,
        pinned = pinned,
        createdAt = createdAt,
        updatedAt = updatedAt,
        archived = archived,
        folderId = folderId,
    )
}
