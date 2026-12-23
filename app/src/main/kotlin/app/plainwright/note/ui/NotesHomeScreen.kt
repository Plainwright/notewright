package app.plainwright.note.ui

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SettingsBackupRestore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.plainwright.note.R
import app.plainwright.note.data.Note
import app.plainwright.note.data.NoteKind
import app.plainwright.note.model.Backup
import app.plainwright.note.model.ViewMode
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesHomeScreen(
    vm: NotesViewModel,
    message: NoteMessage?,
    onMessageShown: () -> Unit,
    onOpen: (Note) -> Unit,
    onNew: (NoteKind) -> Unit,
    onArchive: () -> Unit,
    onTrash: () -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit,
) {
    val list by vm.list.collectAsStateWithLifecycle()
    val view by vm.view.collectAsStateWithLifecycle()
    val sort by vm.sort.collectAsStateWithLifecycle()
    val colorFilter by vm.colorFilter.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val folder by vm.folder.collectAsStateWithLifecycle()

    var searching by rememberSaveable { mutableStateOf(query.isNotEmpty()) }
    var selected by rememberSaveable { mutableStateOf(emptySet<String>()) }
    var showArrange by rememberSaveable { mutableStateOf(false) }
    var showNew by rememberSaveable { mutableStateOf(false) }
    var showSelectionColor by rememberSaveable { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    // Folders: picking one for the selected notes, naming a new one (for them, or just to have it), renaming, deleting.
    var pickingFolder by rememberSaveable { mutableStateOf(false) }
    var namingFolder by rememberSaveable { mutableStateOf(false) }
    var renamingFolder by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingFolder by rememberSaveable { mutableStateOf<String?>(null) }
    var explainImport by rememberSaveable { mutableStateOf(false) }

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val res = LocalResources.current

    LaunchedEffect(message) {
        if (message != null) {
            scope.announce(message, snackbar, res, vm)
            onMessageShown()
        }
    }

    // Backups go through Android's own file picker, so NoteWright needs no storage permission.
    val createBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(Backup.MIME_TYPE)) { uri ->
        if (uri != null) vm.backUp(uri)
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.restoreBackup(uri)
    }
    val openEvernote = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importEvernote(uri)
    }
    val importing by vm.importing.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        vm.backupMessages.collect { snackbar.showSnackbar(it, withDismissAction = true, duration = SnackbarDuration.Long) }
    }
    fun pickFile(launch: () -> Unit) {
        try {
            launch()
        } catch (e: ActivityNotFoundException) {
            scope.launch { snackbar.showSnackbar(res.getString(R.string.no_file_app)) }
        }
    }

    // Notes that disappear (deleted elsewhere, filtered out) leave the selection.
    val visibleIds = list?.notes?.map { it.id }?.toSet()
    LaunchedEffect(visibleIds) {
        if (visibleIds != null && !visibleIds.containsAll(selected)) selected = selected intersect visibleIds
    }

    val selecting = selected.isNotEmpty()
    // Back first leaves an open folder for all notes. Registered first, so selecting and searching go before it.
    BackHandler(enabled = folder != null) { vm.openFolder(null) }
    BackHandler(enabled = selecting) { selected = emptySet() }
    BackHandler(enabled = !selecting && searching) {
        searching = false
        vm.setQuery("")
    }

    Scaffold(
        topBar = {
            when {
                selecting -> SelectionBar(
                    count = selected.size,
                    allPinned = list?.notes?.filter { it.id in selected }?.all { it.pinned } == true,
                    onCancel = { selected = emptySet() },
                    onSelectAll = { selected = list?.notes?.map { it.id }?.toSet().orEmpty() },
                    onPin = { pinned ->
                        vm.setPinned(selected, pinned)
                        selected = emptySet()
                    },
                    onColor = { showSelectionColor = true },
                    onFolder = { pickingFolder = true },
                    onArchive = {
                        val ids = selected
                        vm.setArchived(ids, true)
                        selected = emptySet()
                        scope.announce(NoteMessage(ids, NoteMessage.Kind.ARCHIVED), snackbar, res, vm)
                    },
                    onTrash = {
                        val ids = selected
                        val reminders = remindersOf(list?.notes, ids)
                        vm.moveToTrash(ids)
                        selected = emptySet()
                        scope.announce(NoteMessage(ids, NoteMessage.Kind.TRASHED, reminders), snackbar, res, vm)
                    },
                )
                searching -> SearchBar(
                    query = query,
                    onQuery = vm::setQuery,
                    onClose = {
                        searching = false
                        vm.setQuery("")
                    },
                )
                else -> TopAppBar(
                    title = { Text(stringResource(R.string.app_name), fontWeight = FontWeight.ExtraBold) },
                    actions = {
                        IconButton(onClick = { searching = true }) {
                            Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.search))
                        }
                        IconButton(onClick = { showArrange = true }) {
                            Icon(Icons.Outlined.Tune, contentDescription = stringResource(R.string.arrange))
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options))
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.new_folder)) },
                                    leadingIcon = { Icon(Icons.Outlined.CreateNewFolder, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        namingFolder = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.archive)) },
                                    leadingIcon = { Icon(Icons.Outlined.Archive, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        onArchive()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.trash)) },
                                    leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        onTrash()
                                    },
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.back_up_notes)) },
                                    leadingIcon = { Icon(Icons.Outlined.Backup, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        pickFile { createBackup.launch(Backup.fileName(System.currentTimeMillis())) }
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.restore_from_backup)) },
                                    leadingIcon = { Icon(Icons.Outlined.SettingsBackupRestore, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        // Some file apps label .json files as plain text or as unknown data.
                                        pickFile { openBackup.launch(arrayOf(Backup.MIME_TYPE, "text/plain", "application/octet-stream")) }
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.import_from_evernote)) },
                                    leadingIcon = { Icon(Icons.Outlined.FileOpen, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        explainImport = true
                                    },
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.settings)) },
                                    leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        onSettings()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.about_app)) },
                                    onClick = {
                                        menuOpen = false
                                        onAbout()
                                    },
                                )
                            }
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            if (!selecting) {
                FloatingActionButton(
                    onClick = { showNew = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.new_note))
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val current = list
        if (current == null) {
            Box(Modifier.fillMaxSize().padding(padding))
            return@Scaffold
        }
        val now = System.currentTimeMillis()
        val grid = view == ViewMode.GRID
        val notes = current.notes
        val folderNames = remember(folders) { folders.associate { it.id to it.name } }
        val split = query.isBlank() && notes.any { it.pinned } && notes.any { !it.pinned }

        // The grid adds columns when the screen is wide; the list keeps one readable column in the middle.
        ReadableWidth(Modifier.fillMaxSize().padding(padding)) { side ->
            LazyVerticalStaggeredGrid(
                columns = if (grid) NoteGridCells() else StaggeredGridCells.Fixed(1),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = if (grid) 16.dp else side,
                    end = if (grid) 16.dp else side,
                    top = 4.dp,
                    bottom = 96.dp,
                ),
                verticalItemSpacing = 10.dp,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Searching looks in every folder, so the folders step aside.
                if (folders.isNotEmpty() && !searching) {
                    item(key = "folders", span = StaggeredGridItemSpan.FullLine) {
                        FolderRow(folders, selected = folder, onSelect = vm::openFolder, onNew = { namingFolder = true })
                    }
                }
                item(key = "header", span = StaggeredGridItemSpan.FullLine) {
                    ListHeader(
                        count = notes.size,
                        inFolder = folder != null && !searching,
                        onRenameFolder = { renamingFolder = folder },
                        onDeleteFolder = { deletingFolder = folder },
                        colorFilter = colorFilter,
                        onClearColor = { vm.setColorFilter(null) },
                    )
                }
                if (notes.isEmpty()) {
                    item(key = "empty", span = StaggeredGridItemSpan.FullLine) {
                        EmptyState(
                            title = when {
                                query.isNotBlank() -> stringResource(R.string.no_results, query.trim())
                                colorFilter != null && current.total > 0 -> stringResource(R.string.no_color_notes)
                                folder != null -> stringResource(R.string.empty_folder_title)
                                else -> stringResource(R.string.empty_title)
                            },
                            body = if (query.isBlank() && (colorFilter == null || current.total == 0)) {
                                stringResource(if (folder != null) R.string.empty_folder_body else R.string.empty_body)
                            } else {
                                null
                            },
                        )
                    }
                }
                val groups = if (split) {
                    listOf(R.string.pinned to notes.filter { it.pinned }, R.string.others to notes.filter { !it.pinned })
                } else {
                    listOf(null to notes)
                }
                groups.forEach { (label, group) ->
                    if (label != null) {
                        item(key = "label-$label", span = StaggeredGridItemSpan.FullLine) { SectionLabel(stringResource(label)) }
                    }
                    items(group, key = { it.id }) { note ->
                        NoteCard(
                            note = note,
                            now = now,
                            grid = grid,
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
                            // Which folder it is in, where that isn't plain already.
                            folder = if (folder == null || searching) folderNames[note.folderId] else null,
                        )
                    }
                }
            }
        }
    }

    if (explainImport) {
        AlertDialog(
            onDismissRequest = { explainImport = false },
            title = { Text(stringResource(R.string.import_from_evernote)) },
            text = { Text(stringResource(R.string.import_how)) },
            confirmButton = {
                TextButton(onClick = {
                    explainImport = false
                    // No file app knows .enex, so every file can be picked and NoteWright checks what it is.
                    pickFile { openEvernote.launch(arrayOf("*/*")) }
                }) { Text(stringResource(R.string.import_pick)) }
            },
            dismissButton = { TextButton(onClick = { explainImport = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (importing) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            text = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    CircularProgressIndicator()
                    Text(stringResource(R.string.import_reading), style = MaterialTheme.typography.bodyLarge)
                }
            },
        )
    }
    if (showNew) {
        NewNoteSheet(
            onDismiss = { showNew = false },
            onPick = { kind ->
                showNew = false
                onNew(kind)
            },
        )
    }
    if (showArrange) {
        ArrangeSheet(
            sort = sort,
            view = view,
            colorFilter = colorFilter,
            onSort = vm::setSort,
            onView = vm::setView,
            onColorFilter = {
                vm.setColorFilter(it)
                showArrange = false
            },
            onDismiss = { showArrange = false },
        )
    }
    if (pickingFolder && selecting) {
        val inFolders = list?.notes?.filter { it.id in selected }?.map { it.folderId }?.distinct()
        FolderSheet(
            folders = folders,
            // Notes from different folders: none is marked as theirs.
            current = if (inFolders?.size == 1) inFolders.single() else MIXED,
            onPick = { id ->
                vm.setFolder(selected, id)
                selected = emptySet()
                pickingFolder = false
            },
            onNew = { namingFolder = true },
            onDismiss = { pickingFolder = false },
        )
    }
    if (namingFolder) {
        FolderNameDialog(
            folders = folders,
            current = null,
            onSave = { name ->
                val id = vm.createFolder(name)
                if (selecting) {
                    vm.setFolder(selected, id)
                    selected = emptySet()
                } else {
                    vm.openFolder(id)
                }
                namingFolder = false
                pickingFolder = false
            },
            onDismiss = { namingFolder = false },
        )
    }
    folders.firstOrNull { it.id == renamingFolder }?.let { target ->
        FolderNameDialog(
            folders = folders,
            current = target,
            onSave = {
                vm.renameFolder(target.id, it)
                renamingFolder = null
            },
            onDismiss = { renamingFolder = null },
        )
    }
    folders.firstOrNull { it.id == deletingFolder }?.let { target ->
        DeleteFolderDialog(
            folder = target,
            onDelete = {
                vm.deleteFolder(target.id)
                deletingFolder = null
            },
            onDismiss = { deletingFolder = null },
        )
    }
    if (showSelectionColor) {
        ModalBottomSheet(onDismissRequest = { showSelectionColor = false }) {
            Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 32.dp)) {
                Text(
                    stringResource(R.string.color),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 16.dp),
                )
                val colors = list?.notes?.filter { it.id in selected }?.map { it.color }?.distinct()
                ColorSwatches(
                    selected = colors?.singleOrNull(),
                    onPick = { color ->
                        vm.setColor(selected, color)
                        selected = emptySet()
                        showSelectionColor = false
                    },
                )
            }
        }
    }
}

/** Stands for "more than one folder" in the folder sheet; no folder has this id. */
private const val MIXED = "/"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionBar(
    count: Int,
    allPinned: Boolean,
    onCancel: () -> Unit,
    onSelectAll: () -> Unit,
    onPin: (Boolean) -> Unit,
    onColor: () -> Unit,
    onFolder: () -> Unit,
    onArchive: () -> Unit,
    onTrash: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    TopAppBar(
        navigationIcon = {
            IconButton(onClick = onCancel) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel_selection))
            }
        },
        title = { SelectedCount(count) },
        actions = {
            IconButton(onClick = { onPin(!allPinned) }) {
                Icon(
                    Icons.Outlined.PushPin,
                    contentDescription = stringResource(if (allPinned) R.string.unpin else R.string.pin),
                )
            }
            IconButton(onClick = onColor) {
                Icon(Icons.Outlined.Palette, contentDescription = stringResource(R.string.color))
            }
            IconButton(onClick = onArchive) {
                Icon(Icons.Outlined.Archive, contentDescription = stringResource(R.string.archive_action))
            }
            IconButton(onClick = onTrash) {
                Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.move_to_trash))
            }
            // Five buttons are what fits next to the number on a narrow phone; the rest is in here.
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.move_to_folder)) },
                        leadingIcon = { Icon(Icons.Outlined.Folder, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onFolder()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.select_all)) },
                        leadingIcon = { Icon(Icons.Filled.SelectAll, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onSelectAll()
                        },
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchBar(query: String, onQuery: (String) -> Unit, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    // Opening search brings up the keyboard; coming back to the results from a note doesn't, so they stay in view.
    var focused by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!focused) {
            runCatching { focus.requestFocus() }
            focused = true
        }
    }
    TopAppBar(
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.close_search))
            }
        },
        title = {
            TextField(
                value = query,
                onValueChange = onQuery,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                placeholder = { Text(stringResource(R.string.search_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQuery("") }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear_search))
                        }
                    }
                },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )
        },
    )
}

@Composable
private fun ListHeader(
    count: Int,
    inFolder: Boolean,
    onRenameFolder: () -> Unit,
    onDeleteFolder: () -> Unit,
    colorFilter: Int?,
    onClearColor: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = pluralStringResource(R.plurals.notes_count, count, count).uppercase(),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (colorFilter != null) {
            val name = stringResource(NoteColors.all[colorFilter].name)
            InputChip(
                selected = true,
                onClick = onClearColor,
                label = { Text(stringResource(R.string.showing_color, name)) },
                leadingIcon = {
                    Surface(Modifier.size(14.dp), shape = CircleShape, color = noteBackground(colorFilter)) {}
                },
                trailingIcon = {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.show_all_colors), Modifier.size(16.dp))
                },
            )
        }
        if (inFolder) {
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreHoriz, contentDescription = stringResource(R.string.folder_options))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.rename_folder)) },
                        onClick = {
                            menuOpen = false
                            onRenameFolder()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delete_folder)) },
                        onClick = {
                            menuOpen = false
                            onDeleteFolder()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        modifier = Modifier.padding(top = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * The selection bar's title: just the number, as in the apps people know, so it fits next to five buttons on a
 * narrow phone. TalkBack still reads "3 selected".
 */
@Composable
fun SelectedCount(count: Int) {
    val spoken = pluralStringResource(R.plurals.selected_count, count, count)
    Text(
        text = count.toString(),
        modifier = Modifier.semantics { contentDescription = spoken },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** What tapping a note card does, for TalkBack: open it, or select or deselect it while selecting. */
@Composable
fun cardClickLabel(selecting: Boolean, selected: Boolean): String = stringResource(
    when {
        !selecting -> R.string.open_note
        selected -> R.string.deselect_note
        else -> R.string.select_note
    },
)

@Composable
fun EmptyState(title: String, body: String?) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 96.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        if (body != null) {
            Text(
                body,
                modifier = Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Asks what to make, like the + button in the apps people know: a note or a checklist. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewNoteSheet(onDismiss: () -> Unit, onPick: (NoteKind) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NewKindButton(
                icon = Icons.Outlined.EditNote,
                label = stringResource(R.string.kind_note),
                hint = stringResource(R.string.kind_note_hint),
                onClick = { onPick(NoteKind.TEXT) },
                modifier = Modifier.weight(1f),
            )
            NewKindButton(
                icon = Icons.Outlined.Checklist,
                label = stringResource(R.string.kind_checklist),
                hint = stringResource(R.string.kind_checklist_hint),
                onClick = { onPick(NoteKind.CHECKLIST) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun NewKindButton(icon: ImageVector, label: String, hint: String, onClick: () -> Unit, modifier: Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(20.dp)) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(12.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
