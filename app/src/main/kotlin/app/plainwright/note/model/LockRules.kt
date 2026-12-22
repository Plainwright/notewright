package app.plainwright.note.model

import androidx.biometric.BiometricPrompt

/** How long NoteWright may be out of sight before the app lock asks again. */
enum class LockAfter(val millis: Long) {
    RIGHT_AWAY(0),
    ONE_MINUTE(60_000),
    FIVE_MINUTES(5 * 60_000),
    FIFTEEN_MINUTES(15 * 60_000),
}

/** What the lock screen does after the phone's fingerprint or PIN prompt ends without unlocking. */
enum class LockFailure {
    /** You closed the prompt: wait for a tap on Unlock. */
    CANCELLED,

    /** Show the prompt's own words (too many tries, timed out), then wait for a tap on Unlock. */
    MESSAGE,

    /** The prompt can't work on this phone right now, but the phone has a screen lock: ask for that instead. */
    USE_SCREEN_LOCK,

    /** The phone has no screen lock any more, so nothing can be asked: say so, and let you in. */
    NO_SCREEN_LOCK,
}

/** The app lock's decisions, kept apart from Android so they can be tested on their own. */
object LockRules {
    /**
     * True when NoteWright, coming back into sight at [now], must ask before it shows notes again: the lock is
     * [on] and NoteWright has been out of sight since [leftAt] for at least [after]. Times are from a clock that
     * only moves forward; if it seems to have gone back anyway, NoteWright locks.
     */
    fun lockOnReturn(on: Boolean, leftAt: Long?, now: Long, after: LockAfter): Boolean =
        on && leftAt != null && (now < leftAt || now - leftAt >= after.millis)

    /** What to do after the prompt ended with [error], one of BiometricPrompt's ERROR_ codes. */
    fun afterError(error: Int, phoneHasScreenLock: Boolean): LockFailure = when (error) {
        BiometricPrompt.ERROR_USER_CANCELED,
        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
        BiometricPrompt.ERROR_CANCELED -> LockFailure.CANCELLED

        BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL,
        BiometricPrompt.ERROR_NO_BIOMETRICS,
        BiometricPrompt.ERROR_HW_NOT_PRESENT,
        BiometricPrompt.ERROR_HW_UNAVAILABLE,
        BiometricPrompt.ERROR_SECURITY_UPDATE_REQUIRED,
        BiometricPrompt.ERROR_UNABLE_TO_PROCESS,
        BiometricPrompt.ERROR_NO_SPACE,
        BiometricPrompt.ERROR_VENDOR ->
            if (phoneHasScreenLock) LockFailure.USE_SCREEN_LOCK else LockFailure.NO_SCREEN_LOCK

        // Too many tries, timed out, and anything newer: say what Android said and let you try again.
        else -> LockFailure.MESSAGE
    }
}
