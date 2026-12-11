package app.plainwright.note.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.plainwright.note.R
import app.plainwright.note.model.Trash
import app.plainwright.note.model.displayTitle

/** Notes waiting 30 days before they are deleted for good. Tap one to restore it or delete it now. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(vm: NotesViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val trash by vm.trash.collectAsStateWithLifecycle()
    var askEmpty by rememberSaveable { mutableStateOf(false) }
    var chosenId by rememberSaveable { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                title = { Text(stringResource(R.string.trash), fontWeight = FontWeight.Bold) },
                actions = {
                    if (!trash.isNullOrEmpty()) {
                        TextButton(onClick = { askEmpty = true }) {
                            Text(stringResource(R.string.empty_trash), color = MaterialTheme.colorScheme.error)
                        }
                    }
                },
            )
        },
    ) { padding ->
        val notes = trash
        if (notes == null) {
            Box(Modifier.fillMaxSize().padding(padding))
            return@Scaffold
        }
        val now = System.currentTimeMillis()
        ReadableWidth(Modifier.fillMaxSize().padding(padding)) { side ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = side, end = side, top = 4.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "info") {
                    Text(
                        stringResource(R.string.trash_info),
                        modifier = Modifier.padding(bottom = 4.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (notes.isEmpty()) {
                    item(key = "empty") { EmptyState(stringResource(R.string.trash_is_empty), null) }
                }
                items(notes, key = { it.id }) { note ->
                    val days = Trash.daysLeft(note.deletedAt ?: now, now)
                    NoteCard(
                        note = note,
                        now = now,
                        grid = false,
                        selected = false,
                        onClick = { chosenId = note.id },
                        onLongClick = null,
                        onClickLabel = stringResource(R.string.restore_or_delete),
                        footer = pluralStringResource(R.plurals.days_left, days, days),
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }

    val chosen = trash?.firstOrNull { it.id == chosenId }
    if (chosen != null) {
        AlertDialog(
            onDismissRequest = { chosenId = null },
            title = { Text(chosen.displayTitle().ifEmpty { stringResource(R.string.untitled) }) },
            text = { Text(stringResource(R.string.trashed_note_body)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.restore(setOf(chosen.id))
                    chosenId = null
                }) { Text(stringResource(R.string.restore)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    vm.deleteForever(setOf(chosen.id))
                    chosenId = null
                }) { Text(stringResource(R.string.delete_forever), color = MaterialTheme.colorScheme.error) }
            },
        )
    }

    if (askEmpty) {
        val count = trash?.size ?: 0
        AlertDialog(
            onDismissRequest = { askEmpty = false },
            title = { Text(stringResource(R.string.empty_trash_title)) },
            text = { Text(pluralStringResource(R.plurals.empty_trash_body, count, count)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.emptyTrash()
                    askEmpty = false
                }) { Text(stringResource(R.string.empty_trash_confirm), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { askEmpty = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}
