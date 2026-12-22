package app.plainwright.note.lock

import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import app.plainwright.note.NoteWrightApp
import app.plainwright.note.R
import app.plainwright.note.model.LockFailure
import app.plainwright.note.model.LockRules
import kotlinx.coroutines.launch

/**
 * One screen's way to ask for the phone's fingerprint, face, PIN, pattern or password: to unlock NoteWright, or to
 * turn the lock on. Make it in the activity's onCreate, so a prompt on screen survives turning the phone. It also
 * keeps the activity out of Recents and screenshots while the lock is on.
 */
class LockGate(private val activity: FragmentActivity) {
    val lock: AppLock = (activity.application as NoteWrightApp).lock

    /** What went wrong the last time, in Android's words, or null. */
    var message by mutableStateOf<String?>(null)
        private set

    /** The phone has a screen lock. Checked again each time the lock screen or Settings comes back into sight. */
    var phoneHasScreenLock by mutableStateOf(AppLock.phoneHasScreenLock(activity))
        private set

    private val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = succeeded()

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                val turningOn = lock.turningOn
                lock.turningOn = false
                refresh()
                when (LockRules.afterError(errorCode, phoneHasScreenLock)) {
                    LockFailure.CANCELLED -> Unit
                    LockFailure.MESSAGE -> message = errString.toString()
                    LockFailure.USE_SCREEN_LOCK -> askScreenLock(turningOn)
                    // The lock screen and Settings say this themselves, with what to do.
                    LockFailure.NO_SCREEN_LOCK -> Unit
                }
            }
        },
    )

    /** The phone's own screen-lock check, for when the fingerprint and PIN prompt can't work. */
    private val screenLock = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == FragmentActivity.RESULT_OK) succeeded() else lock.turningOn = false
    }

    init {
        // Collected at once in onCreate, so the first frame is already hidden from Recents.
        activity.lifecycleScope.launch { lock.on.collect { activity.hideFromRecents(it) } }
    }

    /** Checks again whether the phone has a screen lock, which can change while NoteWright is out of sight. */
    fun refresh() {
        phoneHasScreenLock = AppLock.phoneHasScreenLock(activity)
    }

    /** Asks for the fingerprint or PIN to unlock NoteWright, or with [turnOn] to turn the lock on. */
    fun ask(turnOn: Boolean = false) {
        message = null
        refresh()
        if (!phoneHasScreenLock) return
        lock.turningOn = turnOn
        if (!AppLock.canAsk(activity)) {
            askScreenLock(turnOn)
            return
        }
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(activity.getString(if (turnOn) R.string.lock_prompt_turn_on else R.string.lock_prompt_title))
            .setSubtitle(activity.getString(R.string.lock_prompt_subtitle))
            .setAllowedAuthenticators(AppLock.AUTHENTICATORS)
            .setConfirmationRequired(false)
            .build()
        prompt.authenticate(info)
    }

    private fun askScreenLock(turnOn: Boolean) {
        val keyguard = activity.getSystemService(KeyguardManager::class.java)
        val title = activity.getString(if (turnOn) R.string.lock_prompt_turn_on else R.string.lock_prompt_title)
        // The older way to ask for the screen lock, kept only for phones where the prompt above doesn't work.
        @Suppress("DEPRECATION")
        val intent = keyguard?.createConfirmDeviceCredentialIntent(title, activity.getString(R.string.lock_prompt_subtitle))
        if (intent == null) {
            lock.turningOn = false
            refresh()
            return
        }
        lock.turningOn = turnOn
        try {
            screenLock.launch(intent)
        } catch (e: ActivityNotFoundException) {
            lock.turningOn = false
            message = activity.getString(R.string.lock_cant_ask)
        }
    }

    private fun succeeded() {
        message = null
        if (lock.turningOn) lock.turnOn() else lock.unlock()
        lock.turningOn = false
    }

    /** Opens Android's settings where a screen lock is set, or Android's settings if that page can't be found. */
    fun openScreenLockSettings() {
        for (action in listOf(Settings.ACTION_SECURITY_SETTINGS, Settings.ACTION_SETTINGS)) {
            try {
                activity.startActivity(Intent(action))
                return
            } catch (e: ActivityNotFoundException) {
                // Try the next one.
            }
        }
    }
}
