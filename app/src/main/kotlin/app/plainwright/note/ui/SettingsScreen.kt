package app.plainwright.note.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.plainwright.note.R
import app.plainwright.note.lock.LockGate
import app.plainwright.note.model.LockAfter

/** NoteWright's settings. For now, the app lock: on or off, how soon it locks again, and what it does. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(gate: LockGate, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val lock = gate.lock
    val on by lock.on.collectAsState()
    val after by lock.after.collectAsState()
    /** You tried to turn the lock on, but the phone has no screen lock to ask for. */
    var needsScreenLock by rememberSaveable { mutableStateOf(false) }

    // A screen lock may have been set or removed in Android's settings meanwhile.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(gate) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { gate.refresh() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                title = { Text(stringResource(R.string.settings), fontWeight = FontWeight.Bold) },
            )
        },
    ) { padding ->
        ReadableWidth(Modifier.fillMaxSize().padding(padding), min = 0.dp) { side ->
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = side, end = side, bottom = 32.dp),
            ) {
                Heading(stringResource(R.string.lock_section))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = on,
                            role = Role.Switch,
                            onValueChange = { turnOn ->
                                when {
                                    !turnOn -> lock.turnOff()
                                    gate.phoneHasScreenLock -> gate.ask(turnOn = true)
                                    else -> needsScreenLock = true
                                }
                            },
                        )
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.lock_setting), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(R.string.lock_setting_detail),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = on, onCheckedChange = null)
                }

                gate.message?.let { message ->
                    Text(
                        message,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                when {
                    on && !gate.phoneHasScreenLock -> Notice(
                        title = stringResource(R.string.lock_paused_title),
                        body = stringResource(R.string.lock_paused_body),
                        action = stringResource(R.string.lock_set_screen_lock),
                        onAction = gate::openScreenLockSettings,
                    )
                    !on && needsScreenLock && !gate.phoneHasScreenLock -> Notice(
                        title = stringResource(R.string.lock_needs_screen_lock_title),
                        body = stringResource(R.string.lock_needs_screen_lock_body),
                        action = stringResource(R.string.lock_set_screen_lock),
                        onAction = gate::openScreenLockSettings,
                    )
                }

                if (on) {
                    Heading(stringResource(R.string.lock_after))
                    Column(Modifier.selectableGroup()) {
                        LockAfter.entries.forEach { choice ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .selectable(
                                        selected = choice == after,
                                        onClick = { lock.setAfter(choice) },
                                        role = Role.RadioButton,
                                    )
                                    .padding(horizontal = 24.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                Text(stringResource(label(choice)), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                                RadioButton(selected = choice == after, onClick = null)
                            }
                        }
                    }
                }

                Heading(stringResource(R.string.lock_hides_title))
                Paragraph(stringResource(R.string.lock_hides_body))
                Heading(stringResource(R.string.lock_forgot_title))
                Paragraph(stringResource(R.string.lock_forgot_body))
            }
        }
    }
}

private fun label(after: LockAfter): Int = when (after) {
    LockAfter.RIGHT_AWAY -> R.string.lock_after_right_away
    LockAfter.ONE_MINUTE -> R.string.lock_after_one_minute
    LockAfter.FIVE_MINUTES -> R.string.lock_after_five_minutes
    LockAfter.FIFTEEN_MINUTES -> R.string.lock_after_fifteen_minutes
}

@Composable
private fun Heading(text: String) {
    Text(
        text,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 4.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun Paragraph(text: String) {
    Text(
        text,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Something about the lock that needs you: what's wrong, and a button to fix it. */
@Composable
private fun Notice(title: String, body: String, action: String, onAction: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 8.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                body,
                modifier = Modifier.padding(top = 4.dp, end = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            TextButton(onClick = onAction, modifier = Modifier.align(Alignment.End)) { Text(action) }
        }
    }
}
