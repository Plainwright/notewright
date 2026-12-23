package app.plainwright.note

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import app.plainwright.common.about.AboutPlainwrightScreen
import app.plainwright.common.theme.PlainwrightColors
import app.plainwright.common.theme.PlainwrightTheme
import app.plainwright.note.data.Note
import app.plainwright.note.data.NoteKind
import app.plainwright.note.lock.LockGate
import app.plainwright.note.model.SharedText
import app.plainwright.note.ui.ArchiveScreen
import app.plainwright.note.ui.EditorScreen
import app.plainwright.note.ui.EditorViewModel
import app.plainwright.note.ui.LockScreen
import app.plainwright.note.ui.NoteMessage
import app.plainwright.note.ui.NotesHomeScreen
import app.plainwright.note.ui.NotesViewModel
import app.plainwright.note.ui.SettingsScreen
import app.plainwright.note.ui.TrashScreen
import java.util.UUID

/** NoteWright's colour: green, with ink text on top of it. */
val NoteGreen = Color(0xFF65A30D)

/** Where the app is: the list, the Archive, the Trash, Settings, About, or one note ("note/<id>/<kind for a new note>"). */
private object Routes {
    const val HOME = "home"
    const val ARCHIVE = "archive"
    const val TRASH = "trash"
    const val SETTINGS = "settings"
    const val ABOUT = "about"

    /** Not a screen: a note opened for text another app shared. Leaving it goes back to that app. */
    const val SHARED = "shared"
    /** Note [id]; if it is new, of [kind] and in [folder]. */
    fun note(id: String, kind: NoteKind, folder: String? = null) = "note/$id/${kind.name}/${folder.orEmpty()}"
}

/** The screen NoteWright starts on, and where leaving it goes. */
private data class Start(val route: String, val from: String = Routes.HOME)

/** A FragmentActivity, because the phone's fingerprint and PIN prompt is built on fragments. */
class MainActivity : FragmentActivity() {
    private val editor: EditorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Made first: it hides NoteWright from Recents while the lock is on, before anything is drawn.
        val gate = LockGate(this)
        // What NoteWright was opened for: a note from a widget, a new note from a shortcut, or shared text. Only on
        // a fresh start: after a rotation the screen already shows it, and from Recents it would come twice.
        val fresh = savedInstanceState == null &&
            (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0
        val start = if (fresh) startFor(intent) else null
        if (isFinishing) return
        enableEdgeToEdge()
        setContent {
            PlainwrightTheme(accent = NoteGreen, onAccent = PlainwrightColors.Ink) {
                val notes: NotesViewModel = viewModel()
                var route by rememberSaveable { mutableStateOf(start?.route ?: Routes.HOME) }
                /** The list a note was opened from, where leaving the note goes back to. */
                var noteFrom by rememberSaveable { mutableStateOf(start?.from ?: Routes.HOME) }
                var message by remember { mutableStateOf<NoteMessage?>(null) }
                val locked by gate.lock.locked.collectAsState()
                /**
                 * Keeps each list's place (scroll position, search, selection) while a note is open, so leaving
                 * the note goes back to the same spot. Leaving the Archive or the Trash forgets it.
                 */
                val lists = rememberSaveableStateHolder()
                fun backHome(from: String) {
                    lists.removeState(from)
                    route = Routes.HOME
                }
                /** Leaves the open note; a note made from shared text goes back to the app that shared it. */
                fun leaveNote(said: String? = null) {
                    if (noteFrom == Routes.SHARED) {
                        if (said != null) Toast.makeText(this, said, Toast.LENGTH_SHORT).show()
                        finish()
                    } else {
                        route = noteFrom
                    }
                }

                when {
                    // Locked: no note, list or widget picker is drawn at all until you unlock. Where you were is kept.
                    locked -> LockScreen(gate, savedSharedText = noteFrom == Routes.SHARED && route.startsWith("note/"))
                    route == Routes.ARCHIVE -> lists.SaveableStateProvider(Routes.ARCHIVE) {
                        ArchiveScreen(
                            vm = notes,
                            message = message,
                            onMessageShown = { message = null },
                            onOpen = { note ->
                                noteFrom = Routes.ARCHIVE
                                route = Routes.note(note.id, note.kind)
                            },
                            onBack = { backHome(Routes.ARCHIVE) },
                        )
                    }
                    route == Routes.TRASH -> lists.SaveableStateProvider(Routes.TRASH) {
                        TrashScreen(vm = notes, onBack = { backHome(Routes.TRASH) })
                    }
                    route == Routes.SETTINGS -> SettingsScreen(gate, onBack = { route = Routes.HOME })
                    route == Routes.ABOUT -> {
                        BackHandler { route = Routes.HOME }
                        AboutPlainwrightScreen(
                            appName = getString(R.string.app_name),
                            versionName = BuildConfig.VERSION_NAME,
                            repo = "notewright",
                            onBack = { route = Routes.HOME },
                        )
                    }
                    route.startsWith("note/") -> {
                        val parts = route.split('/')
                        val folders by notes.folders.collectAsState()
                        EditorScreen(
                            noteId = parts[1],
                            newKind = NoteKind.valueOf(parts[2]),
                            newFolder = parts.getOrNull(3)?.ifEmpty { null },
                            vm = editor,
                            gate = gate,
                            folders = folders,
                            onNewFolder = notes::createFolder,
                            onClose = { leaveNote() },
                            onEmptyTrashed = { trashedId, reminder ->
                                message = NoteMessage(setOf(trashedId), NoteMessage.Kind.EMPTY_TRASHED, reminderOf(trashedId, reminder))
                            },
                            onTrashed = { trashedId, reminder ->
                                message = NoteMessage(setOf(trashedId), NoteMessage.Kind.TRASHED, reminderOf(trashedId, reminder))
                                leaveNote(resources.getQuantityString(R.plurals.moved_to_trash, 1))
                            },
                            onArchived = { archivedId, archived ->
                                val kind = if (archived) NoteMessage.Kind.ARCHIVED else NoteMessage.Kind.UNARCHIVED
                                message = NoteMessage(setOf(archivedId), kind)
                                val plural = if (archived) R.plurals.archived_count else R.plurals.unarchived_count
                                leaveNote(resources.getQuantityString(plural, 1))
                            },
                        )
                    }
                    else -> lists.SaveableStateProvider(Routes.HOME) {
                        NotesHomeScreen(
                            vm = notes,
                            message = message,
                            onMessageShown = { message = null },
                            onOpen = { note ->
                                noteFrom = Routes.HOME
                                route = Routes.note(note.id, note.kind)
                            },
                            onNew = { kind ->
                                noteFrom = Routes.HOME
                                // A note started in an open folder belongs in it.
                                route = Routes.note(UUID.randomUUID().toString(), kind, notes.folder.value)
                            },
                            onArchive = { route = Routes.ARCHIVE },
                            onTrash = { route = Routes.TRASH },
                            onSettings = { route = Routes.SETTINGS },
                            onAbout = { route = Routes.ABOUT },
                        )
                    }
                }
            }
        }
    }

    private fun reminderOf(id: String, at: Long?): Map<String, Long> = if (at == null) emptyMap() else mapOf(id to at)

    /** The screen to start on for [intent], or null for the notes list. */
    private fun startFor(intent: Intent): Start? = when (intent.action) {
        ACTION_OPEN_NOTE -> intent.getStringExtra(EXTRA_NOTE_ID)
            ?.takeIf { it.isNotBlank() && '/' !in it }
            ?.let { Start(Routes.note(it, NoteKind.TEXT)) }
        ACTION_NEW_NOTE -> Start(Routes.note(UUID.randomUUID().toString(), NoteKind.TEXT))
        ACTION_NEW_CHECKLIST -> Start(Routes.note(UUID.randomUUID().toString(), NoteKind.CHECKLIST))
        Intent.ACTION_SEND -> shared(intent)
        else -> null
    }

    /**
     * Saves text another app shared as a new note straight away, so it's kept even if NoteWright is closed at once,
     * and opens it. With nothing to keep, says so and goes back.
     */
    private fun shared(intent: Intent): Start? {
        val note = runCatching {
            SharedText.toNote(intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT), intent.getCharSequenceExtra(Intent.EXTRA_TEXT))
        }.getOrNull()
        if (note == null) {
            Toast.makeText(this, R.string.share_nothing, Toast.LENGTH_SHORT).show()
            finish()
            return null
        }
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        editor.saveNew(Note(id = id, kind = note.kind, title = note.title, body = note.body, createdAt = now, updatedAt = now))
        return Start(Routes.note(id, note.kind), from = Routes.SHARED)
    }

    companion object {
        /** Opens the note in [EXTRA_NOTE_ID]: a Note widget's tap, or a reminder's. */
        const val ACTION_OPEN_NOTE = "app.plainwright.note.action.OPEN_NOTE"

        /** Start a new note or checklist: the Quick add widget and the app icon's shortcuts (res/xml/shortcuts.xml). */
        const val ACTION_NEW_NOTE = "app.plainwright.note.action.NEW_NOTE"
        const val ACTION_NEW_CHECKLIST = "app.plainwright.note.action.NEW_CHECKLIST"

        const val EXTRA_NOTE_ID = "app.plainwright.note.extra.NOTE_ID"
    }
}
