package app.plainwright.note.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.plainwright.common.theme.PlainwrightColors
import app.plainwright.common.theme.PlainwrightTheme
import app.plainwright.note.NoteGreen
import app.plainwright.note.NoteWrightApp
import app.plainwright.note.R
import app.plainwright.note.data.Note
import app.plainwright.note.lock.LockGate
import app.plainwright.note.ui.EmptyState
import app.plainwright.note.ui.LockScreen
import app.plainwright.note.ui.NoteCard
import app.plainwright.note.ui.NotesViewModel
import app.plainwright.note.ui.ReadableWidth

/**
 * Picks the note a Note widget shows: when the widget is placed, when it's set up again from the launcher, or when
 * its note is gone. Lists the notes as the notes list does, pinned first. With the app lock on, it asks first.
 */
class NoteWidgetPicker : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val gate = LockGate(this)
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        // Leaving without a pick cancels: a widget being placed is then not added.
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        if (!NoteWidgets.isNoteWidget(this, widgetId)) {
            finish()
            return
        }
        enableEdgeToEdge()
        setContent {
            PlainwrightTheme(accent = NoteGreen, onAccent = PlainwrightColors.Ink) {
                val locked by gate.lock.locked.collectAsState()
                if (locked) {
                    LockScreen(gate)
                    return@PlainwrightTheme
                }
                val notes: NotesViewModel = viewModel()
                val list by notes.list.collectAsStateWithLifecycle()
                PickNoteScreen(
                    notes = list?.notes,
                    onPick = { note -> pick(widgetId, note) },
                    onClose = ::finish,
                )
            }
        }
    }

    private fun pick(widgetId: Int, note: Note) {
        NoteWidgets.setNote(this, widgetId, note.id)
        NoteWidgets.update(application as NoteWrightApp, intArrayOf(widgetId))
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickNoteScreen(notes: List<Note>?, onPick: (Note) -> Unit, onClose: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel))
                    }
                },
                title = { Text(stringResource(R.string.widget_choose_title), fontWeight = FontWeight.Bold) },
            )
        },
    ) { padding ->
        if (notes == null) {
            Box(Modifier.fillMaxSize().padding(padding))
            return@Scaffold
        }
        val now = System.currentTimeMillis()
        val pickLabel = stringResource(R.string.widget_pick_note)
        ReadableWidth(Modifier.fillMaxSize().padding(padding)) { side ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = side, end = side, top = 4.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (notes.isEmpty()) {
                    item(key = "empty") {
                        EmptyState(stringResource(R.string.empty_title), stringResource(R.string.widget_pick_empty))
                    }
                }
                items(notes, key = { it.id }) { note ->
                    NoteCard(
                        note = note,
                        now = now,
                        grid = false,
                        selected = false,
                        onClickLabel = pickLabel,
                        onClick = { onPick(note) },
                        onLongClick = null,
                    )
                }
            }
        }
    }
}
