package app.plainwright.note.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.plainwright.note.R
import app.plainwright.note.lock.LockGate

/**
 * Shown instead of every note while NoteWright is locked. It asks for the fingerprint or PIN by itself once, then
 * waits for Unlock. If the phone no longer has a screen lock there is nothing to ask, so it says so and lets you in.
 *
 * [savedSharedText] is true when NoteWright was opened to keep text from another app, which is already saved.
 */
@Composable
fun LockScreen(gate: LockGate, savedSharedText: Boolean = false) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(gate) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            gate.refresh()
            if (!gate.lock.askedSinceLocked && gate.phoneHasScreenLock) {
                gate.lock.askedSinceLocked = true
                gate.ask()
            }
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            val canAsk = gate.phoneHasScreenLock
            Icon(
                if (canAsk) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(20.dp))
            Text(
                stringResource(if (canAsk) R.string.lock_title else R.string.lock_no_screen_lock_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(12.dp))
            val body = when {
                !canAsk -> stringResource(R.string.lock_no_screen_lock_body)
                gate.message != null -> gate.message.orEmpty()
                else -> stringResource(R.string.lock_body)
            }
            Text(
                body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 420.dp),
            )
            if (savedSharedText) {
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.lock_shared_saved),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 420.dp),
                )
            }
            Spacer(Modifier.height(28.dp))
            if (canAsk) {
                Button(onClick = { gate.ask() }) { Text(stringResource(R.string.unlock)) }
            } else {
                Button(onClick = { gate.lock.unlock() }) { Text(stringResource(R.string.lock_open_anyway)) }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { gate.openScreenLockSettings() }) {
                    Text(stringResource(R.string.lock_set_screen_lock))
                }
            }
        }
    }
}
