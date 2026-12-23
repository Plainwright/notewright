package app.plainwright.note.lock

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.view.WindowManager
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import app.plainwright.note.NoteWrightApp
import app.plainwright.note.model.LockAfter
import app.plainwright.note.model.LockRules
import app.plainwright.note.reminder.Reminders
import app.plainwright.note.widget.NoteWidgets
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The app lock: when it's on, NoteWright asks for the phone's own fingerprint, face, PIN, pattern or password before
 * it shows any note, at start and after it has been out of sight for the time you chose.
 *
 * The lock only guards the screen. Notes are never encrypted with it, so forgetting a PIN or taking away the phone's
 * screen lock can never cost a note: without a screen lock there is nothing to ask, and NoteWright says so and opens.
 */
class AppLock(private val app: NoteWrightApp) : DefaultLifecycleObserver {
    private val _on = MutableStateFlow(app.settings.lockOn)

    /** The lock is turned on in Settings. */
    val on: StateFlow<Boolean> = _on.asStateFlow()

    private val _after = MutableStateFlow(app.settings.lockAfter)
    val after: StateFlow<LockAfter> = _after.asStateFlow()

    // A fresh start with the lock on starts locked.
    private val _locked = MutableStateFlow(_on.value)

    /** Notes are hidden until you unlock. */
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    private val _openNote = MutableStateFlow<String?>(null)

    /** The locked note you unlocked and have open, or null. It closes when you leave it, and as the app lock does when you leave NoteWright. */
    val openNote: StateFlow<String?> = _openNote.asStateFlow()

    private val _lockedNoteShown = MutableStateFlow(false)

    /** A locked note is on screen, so Recents and screenshots must not show it. */
    val lockedNoteShown: StateFlow<Boolean> = _lockedNoteShown.asStateFlow()

    /** When you last unlocked NoteWright itself. */
    private var passedAt: Long? = null

    /** When NoteWright went out of sight, on a clock that only moves forward; null while it's in sight. */
    private var leftAt: Long? = null

    /** The lock screen already asked by itself since NoteWright locked; after you close the prompt it waits for Unlock. */
    var askedSinceLocked = false

    /** The prompt on screen is to turn the lock on, not to unlock. Kept here so it survives turning the phone. */
    var turningOn = false

    /** The prompt on screen is to open this locked note. */
    var askingFor: String? = null

    /** Starts watching NoteWright come into sight and leave it. */
    fun watch() = ProcessLifecycleOwner.get().lifecycle.addObserver(this)

    override fun onStop(owner: LifecycleOwner) {
        leftAt = SystemClock.elapsedRealtime()
        if (_after.value == LockAfter.RIGHT_AWAY) {
            _openNote.value = null
            if (_on.value) lock()
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        val left = leftAt ?: return
        leftAt = null
        if (!LockRules.lockOnReturn(true, left, SystemClock.elapsedRealtime(), _after.value)) return
        _openNote.value = null
        if (_on.value) lock()
    }

    private fun lock() {
        if (_locked.value) return
        askedSinceLocked = false
        _locked.value = true
    }

    fun unlock() {
        _locked.value = false
    }

    /** You showed you can unlock the phone, to open NoteWright. */
    fun passed() {
        passedAt = SystemClock.elapsedRealtime()
        unlock()
    }

    /** You unlocked NoteWright a moment ago, so a locked note doesn't ask a second time right after. */
    fun justPassed(): Boolean = passedAt?.let { SystemClock.elapsedRealtime() - it in 0..JUST_NOW } == true

    /** Opens locked note [id], or closes the one that is open (null). */
    fun openNote(id: String?) {
        _openNote.value = id
    }

    fun showsLockedNote(shows: Boolean) {
        _lockedNoteShown.value = shows
    }

    /** Turns the lock on, after you showed you can unlock it. Widgets and reminders stop showing note text. */
    fun turnOn() {
        app.settings.lockOn = true
        _on.value = true
        // You just unlocked; leaving to the PIN screen a moment ago doesn't count as being away.
        leftAt = null
        _locked.value = false
        NoteWidgets.updateAll(app)
        Reminders.hideTextShowing(app)
    }

    fun turnOff() {
        app.settings.lockOn = false
        _on.value = false
        _locked.value = false
        NoteWidgets.updateAll(app)
    }

    fun setAfter(after: LockAfter) {
        app.settings.lockAfter = after
        _after.value = after
    }

    companion object {
        private const val JUST_NOW = 10_000L

        /** Fingerprint or face, or the phone's PIN, pattern or password instead. Works on every Android NoteWright runs on. */
        const val AUTHENTICATORS = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

        /** The phone has a screen lock: a PIN, pattern or password, which fingerprint and face unlock need too. */
        fun phoneHasScreenLock(context: Context): Boolean =
            context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true

        /** The phone's fingerprint or PIN prompt can ask right now. */
        fun canAsk(context: Context): Boolean =
            BiometricManager.from(context).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS
    }
}

/**
 * While the lock is on, or a locked note is open, Recents shows a blank NoteWright instead of the last screen, and screenshots and screen
 * recordings of it are blocked: notes can't be seen from outside the app without unlocking.
 */
fun Activity.hideFromRecents(hide: Boolean) {
    if (hide) {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    } else {
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(!hide)
}
