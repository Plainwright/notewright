package app.plainwright.note.ui

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.AddToHomeScreen
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.NotificationAdd
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.plainwright.note.MainActivity
import app.plainwright.note.R
import app.plainwright.note.data.Folder
import app.plainwright.note.data.NoteKind
import app.plainwright.note.lock.AppLock
import app.plainwright.note.lock.LockGate
import app.plainwright.note.model.Mark
import app.plainwright.note.model.RepeatUnit
import app.plainwright.note.reminder.Reminders
import app.plainwright.note.widget.NoteWidgets
import kotlinx.coroutines.launch

/**
 * Writes one note or checklist. Back saves and leaves; Remind me, pin and Share sit in the top bar, and the ⋯
 * button holds everything else, with Move to Trash last and in red.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    noteId: String,
    newKind: NoteKind,
    /** The folder a new note goes into, or null. */
    newFolder: String?,
    vm: EditorViewModel,
    /** Asks for the fingerprint or PIN, for a locked note. */
    gate: LockGate,
    folders: List<Folder>,
    /** Makes a folder with this name and returns its id. */
    onNewFolder: (String) -> String,
    onClose: () -> Unit,
    /** A saved note was emptied and left, so it went to the Trash; with the reminder it had, for Undo. */
    onEmptyTrashed: (String, Long?) -> Unit,
    /** The note went to the Trash; with the reminder it had, for Undo. */
    onTrashed: (String, Long?) -> Unit,
    /** The note went into the Archive (true) or came out of it (false), and the editor closed. */
    onArchived: (String, Boolean) -> Unit,
) {
    LaunchedEffect(noteId) { vm.open(noteId, newKind, newFolder) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.saveNow() }

    val state = vm.state
    val unlockedNote by gate.lock.openNote.collectAsState()
    /** The note is locked and hasn't been unlocked: nothing of it is drawn. */
    val shut = state.loaded && state.locked && unlockedNote != noteId
    val activity = LocalActivity.current
    DisposableEffect(noteId) {
        // Leaving the note locks it again. Turning the phone isn't leaving.
        onDispose { if (activity?.isChangingConfigurations != true) gate.lock.openNote(null) }
    }
    DisposableEffect(state.loaded && state.locked) {
        gate.lock.showsLockedNote(state.loaded && state.locked)
        onDispose { gate.lock.showsLockedNote(false) }
    }
    var needsScreenLock by rememberSaveable { mutableStateOf(false) }
    var showActions by rememberSaveable { mutableStateOf(false) }
    var showReminder by rememberSaveable { mutableStateOf(false) }
    var pickingReminder by rememberSaveable { mutableStateOf(false) }
    var notificationsOff by rememberSaveable { mutableStateOf(false) }
    /** How the reminder about to be set repeats; picked in the sheet before the time. */
    var newRepeat by rememberSaveable { mutableStateOf<RepeatUnit?>(null) }
    var pickingFolder by rememberSaveable { mutableStateOf(false) }
    var namingFolder by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val res = LocalResources.current

    // Android 13 and newer ask before an app may show notifications. NoteWright asks once, the first time a
    // reminder is set, and says plainly what a "no" means.
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) notificationsOff = true
    }

    /** Sets the reminder; the first time, asks to show notifications, and says so if they're off. */
    fun remindAt(at: Long) {
        showReminder = false
        pickingReminder = false
        vm.setReminder(at, newRepeat)
        if (Reminders.canNotify(context)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !vm.askedForNotifications) {
            vm.askedForNotifications = true
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            notificationsOff = true
        }
    }

    fun removeReminder() {
        val old = state.reminderAt ?: return
        val oldRepeat = state.repeat?.unit
        showReminder = false
        vm.setReminder(null)
        scope.launch {
            val result = snackbar.showSnackbar(
                res.getString(R.string.reminder_removed),
                res.getString(R.string.undo),
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed && old > System.currentTimeMillis()) vm.setReminder(old, oldRepeat)
        }
    }

    fun openReminder() {
        newRepeat = state.repeat?.unit
        showReminder = true
    }

    fun leave() {
        vm.close(onEmptyTrashed)
        onClose()
    }
    BackHandler { leave() }
    // A widget can open a note a moment after it went to the Trash; then there's nothing here to edit.
    LaunchedEffect(state.gone) { if (state.gone && state.id == noteId) leave() }

    fun share() {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, state.title)
            putExtra(Intent.EXTRA_TEXT, shareText(state))
        }
        val chooser = Intent.createChooser(send, null)
            // Sharing a note to NoteWright itself would only make a copy, which ⋯ already does.
            .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(context, MainActivity::class.java)))
        context.startActivity(chooser)
    }
    val canPin = remember { NoteWidgets.canPin(context) }

    if (shut) {
        LockedNote(gate, noteId, onBack = ::leave)
        return
    }

    val background = noteBackground(state.color)
    Scaffold(
        containerColor = background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = ::leave) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                title = {},
                actions = {
                    val reminder = state.reminderAt
                    IconButton(onClick = ::openReminder, enabled = state.loaded && !state.isBlank) {
                        Icon(
                            if (reminder != null) Icons.Filled.NotificationsActive else Icons.Outlined.NotificationAdd,
                            contentDescription = if (reminder != null) {
                                stringResource(
                                    R.string.reminder_named,
                                    withRepeat(reminderText(reminder, System.currentTimeMillis()), state.repeat?.unit),
                                )
                            } else {
                                stringResource(R.string.add_reminder)
                            },
                        )
                    }
                    IconButton(onClick = vm::togglePinned, enabled = state.loaded) {
                        Icon(
                            if (state.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = stringResource(if (state.pinned) R.string.unpin else R.string.pin),
                        )
                    }
                    IconButton(onClick = ::share, enabled = state.loaded && !state.isBlank) {
                        Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.share))
                    }
                    IconButton(onClick = { showActions = true }, enabled = state.loaded) {
                        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.note_actions))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = background),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (!state.loaded || state.id != noteId) {
            Box(Modifier.fillMaxSize().padding(padding))
            return@Scaffold
        }
        val textColor = MaterialTheme.colorScheme.onSurface
        val bodyFocus = remember { FocusRequester() }
        val itemFocus = remember { mutableStateMapOf<Long, FocusRequester>() }
        var focusKey by remember { mutableStateOf<Long?>(null) }
        LaunchedEffect(focusKey) {
            val wanted = focusKey ?: return@LaunchedEffect
            // A new item appears a frame or two after it's added; wait for it before moving the cursor there.
            repeat(5) {
                withFrameNanos {}
                val requester = itemFocus[wanted]
                if (requester != null && runCatching { requester.requestFocus() }.isSuccess) {
                    focusKey = null
                    return@LaunchedEffect
                }
            }
            focusKey = null
        }
        // A new note opens ready to type: in the text, or in the first checklist item.
        LaunchedEffect(noteId) {
            if (state.isBlank) {
                when (state.kind) {
                    NoteKind.TEXT -> {
                        withFrameNanos {}
                        runCatching { bodyFocus.requestFocus() }
                    }
                    NoteKind.CHECKLIST -> focusKey = state.items.firstOrNull()?.key
                }
            }
        }

        // consumeWindowInsets: the keyboard's height already includes the navigation bar, so don't add it twice.
        // imePadding stays inside ReadableWidth, so the keyboard sliding in doesn't redraw the whole note.
        ReadableWidth(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding), min = 20.dp) { side ->
            Column(Modifier.fillMaxSize().imePadding()) {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = side),
                ) {
                    PlainField(
                        value = state.title,
                        onValueChange = { vm.setTitle(it.lines().joinToString(" ")) },
                        hint = stringResource(R.string.title_hint),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, color = textColor),
                        imeAction = ImeAction.Next,
                        onImeAction = {
                            when (state.kind) {
                                NoteKind.TEXT -> runCatching { bodyFocus.requestFocus() }
                                NoteKind.CHECKLIST -> focusKey = state.items.firstOrNull { !it.checked }?.key
                                    ?: vm.addItem(afterKey = null)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    )
                    state.reminderAt?.let { at ->
                        ReminderChip(
                            at = at,
                            repeat = state.repeat?.unit,
                            onChange = ::openReminder,
                            onRemove = ::removeReminder,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }

                    when (state.kind) {
                        NoteKind.TEXT -> BodyField(
                            value = state.bodyField,
                            marks = state.marks,
                            onValueChange = vm::setBody,
                            style = MaterialTheme.typography.bodyLarge.copy(color = textColor),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 320.dp).focusRequester(bodyFocus),
                        )
                        NoteKind.CHECKLIST -> {
                            val open = state.items.filter { !it.checked }
                            val done = state.items.filter { it.checked }
                            // Each row is keyed by its item, so ticking or removing one item never moves the cursor,
                            // or what you type, into another.
                            open.forEach { item ->
                                key(item.key) {
                                    ItemRow(
                                        item = item,
                                        focus = itemFocus.getOrPut(item.key) { FocusRequester() },
                                        textColor = textColor,
                                        onText = { text ->
                                            // Enter splits the item, and pasted lines become one item each.
                                            if ('\n' in text || '\r' in text) {
                                                focusKey = vm.splitItem(item.key, text)
                                            } else {
                                                vm.setItemText(item.key, text)
                                            }
                                        },
                                        onNext = { focusKey = vm.addItem(item.key) },
                                        onToggle = { vm.toggleItem(item.key) },
                                        onRemove = { vm.removeItem(item.key) },
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable(role = Role.Button) { focusKey = vm.addItem(open.lastOrNull()?.key) },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    stringResource(R.string.add_item),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (done.isNotEmpty()) {
                                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                                Text(
                                    pluralStringResource(R.plurals.ticked_count, done.size, done.size),
                                    modifier = Modifier.padding(vertical = 4.dp).semantics { heading() },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                done.forEach { item ->
                                    key(item.key) {
                                        ItemRow(
                                            item = item,
                                            focus = itemFocus.getOrPut(item.key) { FocusRequester() },
                                            textColor = textColor,
                                            onText = { vm.setItemText(item.key, it.lines().joinToString(" ")) },
                                            onNext = null,
                                            onToggle = { vm.toggleItem(item.key) },
                                            onRemove = { vm.removeItem(item.key) },
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(240.dp))
                        }
                    }
                }
                FormatBar(vm, Modifier.padding(horizontal = (side - 20.dp).coerceAtLeast(0.dp)))
            }
        }
    }

    if (showActions && state.loaded) {
        val copyMade = stringResource(R.string.copy_made)
        ModalBottomSheet(onDismissRequest = { showActions = false }) {
            Column(Modifier.padding(bottom = 24.dp)) {
                Text(
                    stringResource(R.string.color),
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                ColorSwatches(
                    selected = state.color,
                    onPick = vm::setColor,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
                )
                HorizontalDivider()
                ActionRow(
                    icon = if (state.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    label = stringResource(if (state.pinned) R.string.unpin else R.string.pin),
                ) {
                    vm.togglePinned()
                    showActions = false
                }
                val inFolder = folders.firstOrNull { it.id == state.folderId }
                ActionRow(
                    icon = Icons.Outlined.Folder,
                    label = if (inFolder != null) stringResource(R.string.in_folder, inFolder.name) else stringResource(R.string.move_to_folder),
                ) {
                    showActions = false
                    pickingFolder = true
                }
                ActionRow(
                    icon = if (state.kind == NoteKind.TEXT) Icons.Outlined.Checklist else Icons.AutoMirrored.Outlined.Notes,
                    label = stringResource(if (state.kind == NoteKind.TEXT) R.string.to_checklist else R.string.to_note),
                ) {
                    vm.convert()
                    showActions = false
                }
                ActionRow(Icons.Outlined.ContentCopy, stringResource(R.string.make_copy), enabled = !state.isBlank) {
                    vm.makeCopy()
                    showActions = false
                    scope.launch { snackbar.showSnackbar(copyMade) }
                }
                ActionRow(Icons.Outlined.Share, stringResource(R.string.share), enabled = !state.isBlank) {
                    showActions = false
                    share()
                }
                ActionRow(
                    icon = if (state.archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                    label = stringResource(if (state.archived) R.string.unarchive else R.string.archive_action),
                    enabled = !state.isBlank,
                ) {
                    showActions = false
                    val id = state.id
                    val archive = !state.archived
                    if (vm.setArchived(archive)) onArchived(id, archive) else onClose()
                }
                ActionRow(
                    icon = if (state.locked) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                    label = stringResource(if (state.locked) R.string.unlock_note else R.string.lock_note),
                ) {
                    showActions = false
                    when {
                        state.locked -> vm.toggleLocked()
                        !AppLock.phoneHasScreenLock(context) -> needsScreenLock = true
                        else -> {
                            // You are in it, so it stays open until you leave.
                            gate.lock.openNote(state.id)
                            vm.toggleLocked()
                            scope.launch { snackbar.showSnackbar(res.getString(R.string.note_locked)) }
                        }
                    }
                }
                if (canPin) {
                    ActionRow(
                        Icons.AutoMirrored.Outlined.AddToHomeScreen,
                        stringResource(R.string.add_to_home_screen),
                        enabled = !state.isBlank,
                    ) {
                        showActions = false
                        // Save first, so a new note is there for the widget to show.
                        vm.saveNow()
                        NoteWidgets.requestPin(context, state.id)
                    }
                }
                HorizontalDivider()
                ActionRow(
                    icon = Icons.Outlined.Delete,
                    label = stringResource(R.string.move_to_trash),
                    color = MaterialTheme.colorScheme.error,
                ) {
                    showActions = false
                    val id = state.id
                    val reminder = state.reminderAt
                    if (vm.moveToTrash()) onTrashed(id, reminder) else onClose()
                }
            }
        }
    }

    if (needsScreenLock) {
        AlertDialog(
            onDismissRequest = { needsScreenLock = false },
            title = { Text(stringResource(R.string.lock_needs_screen_lock_title)) },
            text = { Text(stringResource(R.string.lock_note_needs_screen_lock)) },
            confirmButton = {
                TextButton(onClick = {
                    needsScreenLock = false
                    gate.openScreenLockSettings()
                }) { Text(stringResource(R.string.lock_set_screen_lock)) }
            },
            dismissButton = { TextButton(onClick = { needsScreenLock = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    if (showReminder && state.loaded) {
        ReminderSheet(
            current = state.reminderAt,
            repeat = newRepeat,
            onPick = ::remindAt,
            onRepeat = { unit ->
                newRepeat = unit
                // With a reminder set, the change counts straight away and the sheet shows it.
                state.reminderAt?.let { vm.setReminder(it, unit) }
            },
            onPickDate = {
                showReminder = false
                pickingReminder = true
            },
            onRemove = ::removeReminder,
            onDismiss = { showReminder = false },
        )
    }
    if (pickingReminder && state.loaded) {
        ReminderPicker(
            current = state.reminderAt,
            onSet = ::remindAt,
            onDismiss = { pickingReminder = false },
        )
    }
    if (pickingFolder && state.loaded) {
        FolderSheet(
            folders = folders,
            current = state.folderId?.takeIf { id -> folders.any { it.id == id } },
            onPick = {
                vm.setFolder(it)
                pickingFolder = false
            },
            onNew = { namingFolder = true },
            onDismiss = { pickingFolder = false },
        )
    }
    if (namingFolder && state.loaded) {
        FolderNameDialog(
            folders = folders,
            current = null,
            onSave = { name ->
                vm.setFolder(onNewFolder(name))
                namingFolder = false
                pickingFolder = false
            },
            onDismiss = { namingFolder = false },
        )
    }
    if (notificationsOff) {
        NotificationsOffDialog(onDismiss = { notificationsOff = false })
    }
}

/** The words of a text note, shown with their bold, italic and headings. */
@Composable
private fun BodyField(
    value: TextFieldValue,
    marks: List<Mark>,
    onValueChange: (TextFieldValue) -> Unit,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        textStyle = style,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        visualTransformation = rememberMarksShown(marks),
        decorationBox = { inner ->
            Box {
                if (value.text.isEmpty()) {
                    Text(stringResource(R.string.body_hint), style = style.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                }
                inner()
            }
        },
    )
}

/** The note as plain text for other apps. */
private fun shareText(state: EditorState): String {
    val body = when (state.kind) {
        NoteKind.TEXT -> state.body.trim()
        NoteKind.CHECKLIST -> state.items.filter { it.text.isNotBlank() }
            .joinToString("\n") { (if (it.checked) "☑ " else "☐ ") + it.text }
    }
    return listOf(state.title.trim(), body).filter { it.isNotEmpty() }.joinToString("\n\n")
}

@Composable
private fun PlainField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    imeAction: ImeAction = ImeAction.Default,
    onImeAction: () -> Unit = {},
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        textStyle = style,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = imeAction),
        keyboardActions = KeyboardActions(onAny = { onImeAction() }),
        singleLine = false,
        maxLines = if (singleLine) 3 else Int.MAX_VALUE,
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(hint, style = style.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                inner()
            }
        },
    )
}

@Composable
private fun ItemRow(
    item: EditItem,
    focus: FocusRequester,
    textColor: Color,
    onText: (String) -> Unit,
    onNext: (() -> Unit)?,
    onToggle: () -> Unit,
    onRemove: () -> Unit,
) {
    // TalkBack names the item on its checkbox and remove button, not just "checkbox" and "Remove item".
    val name = item.text.trim().ifEmpty { stringResource(R.string.item_hint) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
            checked = item.checked,
            onCheckedChange = { onToggle() },
            modifier = Modifier.semantics { contentDescription = name },
        )
        BasicTextField(
            value = item.text,
            onValueChange = onText,
            modifier = Modifier.weight(1f).padding(vertical = 8.dp).focusRequester(focus),
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = if (item.checked) MaterialTheme.colorScheme.onSurfaceVariant else textColor,
                textDecoration = if (item.checked) TextDecoration.LineThrough else null,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = if (onNext != null) ImeAction.Next else ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onNext = { onNext?.invoke() }),
            decorationBox = { inner ->
                Box {
                    if (item.text.isEmpty()) {
                        Text(
                            stringResource(R.string.item_hint),
                            style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                        )
                    }
                    inner()
                }
            },
        )
        IconButton(onClick = onRemove) {
            Icon(
                Icons.Filled.Close,
                contentDescription = stringResource(R.string.remove_named_item, name),
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    label: String,
    color: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val c = if (enabled) color else color.copy(alpha = 0.38f)
        Icon(icon, contentDescription = null, tint = c)
        Text(label, style = MaterialTheme.typography.bodyLarge, color = c)
    }
}
