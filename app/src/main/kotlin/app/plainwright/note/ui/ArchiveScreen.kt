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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.plainwright.note.R
import app.plainwright.note.data.Note

/**
 * Notes put away: out of the notes list and its search, but kept. Tap one to open it; long-press to select
 * notes and take them out of the Archive or move them to the Trash.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchiveScreen(
    vm: NotesViewModel,
    message: NoteMessage?,
    onMessageShown: () -> Unit,
    onOpen: (Note) -> Unit,
    onBack: () -> Unit,
) {
    val archive by vm.archive.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf(emptySet<String>()) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val res = LocalResources.current

    LaunchedEffect(message) {
        if (message != null) {
            scope.announce(message, snackbar, res, vm)
            onMessageShown()
        }
    }
    val visibleIds = archive?.map { it.id }?.toSet()
    LaunchedEffect(visibleIds) {
        if (visibleIds != null && !visibleIds.containsAll(selected)) selected = selected intersect visibleIds
    }

    val selecting = selected.isNotEmpty()
    BackHandler { if (selecting) selected = emptySet() else onBack() }

    Scaffold(
        topBar = {
            if (selecting) {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = { selected = emptySet() }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel_selection))
                        }
                    },
                    title = { SelectedCount(selected.size) },
                    actions = {
                        IconButton(onClick = { selected = archive?.map { it.id }?.toSet().orEmpty() }) {
                            Icon(Icons.Filled.SelectAll, contentDescription = stringResource(R.string.select_all))
                        }
                        IconButton(onClick = {
                            val ids = selected
                            vm.setArchived(ids, false)
                            selected = emptySet()
                            scope.announce(NoteMessage(ids, NoteMessage.Kind.UNARCHIVED), snackbar, res, vm)
                        }) {
                            Icon(Icons.Outlined.Unarchive, contentDescription = stringResource(R.string.unarchive))
                        }
                        IconButton(onClick = {
                            val ids = selected
                            val reminders = remindersOf(archive, ids)
                            vm.moveToTrash(ids)
                            selected = emptySet()
                            scope.announce(NoteMessage(ids, NoteMessage.Kind.TRASHED, reminders), snackbar, res, vm)
                        }) {
                            Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.move_to_trash))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                )
            } else {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    },
                    title = { Text(stringResource(R.string.archive), fontWeight = FontWeight.Bold) },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val notes = archive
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
                        stringResource(R.string.archive_info),
                        modifier = Modifier.padding(bottom = 4.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (notes.isEmpty()) {
                    item(key = "empty") { EmptyState(stringResource(R.string.archive_is_empty), null) }
                }
                items(notes, key = { it.id }) { note ->
                    NoteCard(
                        note = note,
                        now = now,
                        grid = false,
                        selected = note.id in selected,
                        onClickLabel = cardClickLabel(selecting, note.id in selected),
                        onLongClickLabel = stringResource(R.string.select_note),
                        onClick = {
                            if (selecting) {
                                selected = if (note.id in selected) selected - note.id else selected + note.id
                            } else {
                                onOpen(note)
                            }
                        },
                        onLongClick = { selected = selected + note.id },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}
