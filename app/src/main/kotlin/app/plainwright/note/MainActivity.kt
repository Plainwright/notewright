package app.plainwright.note

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import app.plainwright.common.about.AboutPlainwrightScreen
import app.plainwright.common.theme.PlainwrightColors
import app.plainwright.common.theme.PlainwrightTheme
import app.plainwright.note.data.NoteKind
import app.plainwright.note.ui.ArchiveScreen
import app.plainwright.note.ui.EditorScreen
import app.plainwright.note.ui.EditorViewModel
import app.plainwright.note.ui.NoteMessage
import app.plainwright.note.ui.NotesHomeScreen
import app.plainwright.note.ui.NotesViewModel
import app.plainwright.note.ui.TrashScreen
import java.util.UUID

/** NoteWright's colour: green, with ink text on top of it. */
val NoteGreen = Color(0xFF65A30D)

/** Where the app is: the list, the Archive, the Trash, About, or one note ("note/<id>/<kind for a new note>"). */
private object Routes {
    const val HOME = "home"
    const val ARCHIVE = "archive"
    const val TRASH = "trash"
    const val ABOUT = "about"
    fun note(id: String, kind: NoteKind) = "note/$id/${kind.name}"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PlainwrightTheme(accent = NoteGreen, onAccent = PlainwrightColors.Ink) {
                val notes: NotesViewModel = viewModel()
                val editor: EditorViewModel = viewModel()
                var route by rememberSaveable { mutableStateOf(Routes.HOME) }
                /** The list a note was opened from, where leaving the note goes back to. */
                var noteFrom by rememberSaveable { mutableStateOf(Routes.HOME) }
                var message by remember { mutableStateOf<NoteMessage?>(null) }
                /**
                 * Keeps each list's place (scroll position, search, selection) while a note is open, so leaving
                 * the note goes back to the same spot. Leaving the Archive or the Trash forgets it.
                 */
                val lists = rememberSaveableStateHolder()
                fun backHome(from: String) {
                    lists.removeState(from)
                    route = Routes.HOME
                }

                when {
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
                        val (_, id, kind) = route.split('/')
                        EditorScreen(
                            noteId = id,
                            newKind = NoteKind.valueOf(kind),
                            vm = editor,
                            onClose = { route = noteFrom },
                            onEmptyTrashed = { trashedId ->
                                message = NoteMessage(setOf(trashedId), NoteMessage.Kind.EMPTY_TRASHED)
                            },
                            onTrashed = { trashedId ->
                                message = NoteMessage(setOf(trashedId), NoteMessage.Kind.TRASHED)
                                route = noteFrom
                            },
                            onArchived = { archivedId, archived ->
                                val kind = if (archived) NoteMessage.Kind.ARCHIVED else NoteMessage.Kind.UNARCHIVED
                                message = NoteMessage(setOf(archivedId), kind)
                                route = noteFrom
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
                                route = Routes.note(UUID.randomUUID().toString(), kind)
                            },
                            onArchive = { route = Routes.ARCHIVE },
                            onTrash = { route = Routes.TRASH },
                            onAbout = { route = Routes.ABOUT },
                        )
                    }
                }
            }
        }
    }
}
