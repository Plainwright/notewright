package app.plainwright.note.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.plainwright.note.R
import app.plainwright.note.data.NoteKind
import kotlinx.coroutines.launch

/**
 * Writes one note or checklist. Back saves and leaves; the ⋯ button holds everything else,
 * with Move to Trash last and in red.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    noteId: String,
    newKind: NoteKind,
    vm: EditorViewModel,
    onClose: () -> Unit,
    onEmptyTrashed: (String) -> Unit,
    onTrashed: (String) -> Unit,
    /** The note went into the Archive (true) or came out of it (false), and the editor closed. */
    onArchived: (String, Boolean) -> Unit,
) {
    LaunchedEffect(noteId) { vm.open(noteId, newKind) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.saveNow() }

    val state by vm.state.collectAsStateWithLifecycle()
    var showActions by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun leave() {
        vm.close(onEmptyTrashed)
        onClose()
    }
    BackHandler { leave() }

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
                    IconButton(onClick = vm::togglePinned, enabled = state.loaded) {
                        Icon(
                            if (state.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = stringResource(if (state.pinned) R.string.unpin else R.string.pin),
                        )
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
            val key = focusKey ?: return@LaunchedEffect
            // A new item appears a frame or two after it's added; wait for it before moving the cursor there.
            repeat(5) {
                withFrameNanos {}
                val requester = itemFocus[key]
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

        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            PlainField(
                value = state.title,
                onValueChange = { vm.setTitle(it.replace('\n', ' ')) },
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

            when (state.kind) {
                NoteKind.TEXT -> PlainField(
                    value = state.body,
                    onValueChange = vm::setBody,
                    hint = stringResource(R.string.body_hint),
                    style = MaterialTheme.typography.bodyLarge.copy(color = textColor),
                    singleLine = false,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 320.dp).focusRequester(bodyFocus),
                )
                NoteKind.CHECKLIST -> {
                    val open = state.items.filter { !it.checked }
                    val done = state.items.filter { it.checked }
                    open.forEach { item ->
                        ItemRow(
                            item = item,
                            focus = itemFocus.getOrPut(item.key) { FocusRequester() },
                            textColor = textColor,
                            onText = { text ->
                                // Typing Enter splits the item: the rest of the line becomes a new item below.
                                val at = text.indexOf('\n')
                                if (at < 0) {
                                    vm.setItemText(item.key, text)
                                } else {
                                    vm.setItemText(item.key, text.substring(0, at))
                                    focusKey = vm.addItem(item.key, text.substring(at + 1).replace('\n', ' '))
                                }
                            },
                            onNext = { focusKey = vm.addItem(item.key) },
                            onToggle = { vm.toggleItem(item.key) },
                            onRemove = { vm.removeItem(item.key) },
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { focusKey = vm.addItem(open.lastOrNull()?.key) },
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
                            modifier = Modifier.padding(vertical = 4.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        done.forEach { item ->
                            ItemRow(
                                item = item,
                                focus = itemFocus.getOrPut(item.key) { FocusRequester() },
                                textColor = textColor,
                                onText = { vm.setItemText(item.key, it.replace('\n', ' ')) },
                                onNext = null,
                                onToggle = { vm.toggleItem(item.key) },
                                onRemove = { vm.removeItem(item.key) },
                            )
                        }
                    }
                    Spacer(Modifier.height(240.dp))
                }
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
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, state.title)
                        putExtra(Intent.EXTRA_TEXT, shareText(state))
                    }
                    context.startActivity(Intent.createChooser(send, null))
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
                HorizontalDivider()
                ActionRow(
                    icon = Icons.Outlined.Delete,
                    label = stringResource(R.string.move_to_trash),
                    color = MaterialTheme.colorScheme.error,
                ) {
                    showActions = false
                    val id = state.id
                    if (vm.moveToTrash()) onTrashed(id) else onClose()
                }
            }
        }
    }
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
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = item.checked, onCheckedChange = { onToggle() })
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
                contentDescription = stringResource(R.string.remove_item),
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
