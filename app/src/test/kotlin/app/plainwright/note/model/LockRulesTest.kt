package app.plainwright.note.model

import androidx.biometric.BiometricPrompt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockRulesTest {
    @Test
    fun theLockOffNeverLocks() {
        assertFalse(LockRules.lockOnReturn(on = false, leftAt = 0, now = 1_000_000, after = LockAfter.RIGHT_AWAY))
    }

    @Test
    fun withoutLeavingNothingLocks() {
        assertFalse(LockRules.lockOnReturn(on = true, leftAt = null, now = 1_000_000, after = LockAfter.RIGHT_AWAY))
    }

    @Test
    fun rightAwayLocksOnAnyReturn() {
        assertTrue(LockRules.lockOnReturn(on = true, leftAt = 500, now = 500, after = LockAfter.RIGHT_AWAY))
    }

    @Test
    fun aShortTripAwayStaysUnlocked() {
        assertFalse(LockRules.lockOnReturn(on = true, leftAt = 1_000, now = 1_000 + 59_999, after = LockAfter.ONE_MINUTE))
        assertFalse(LockRules.lockOnReturn(on = true, leftAt = 1_000, now = 1_000 + 4 * 60_000, after = LockAfter.FIVE_MINUTES))
    }

    @Test
    fun beingAwayLongEnoughLocks() {
        assertTrue(LockRules.lockOnReturn(on = true, leftAt = 1_000, now = 1_000 + 60_000, after = LockAfter.ONE_MINUTE))
        assertTrue(LockRules.lockOnReturn(on = true, leftAt = 1_000, now = 1_000 + 15 * 60_000, after = LockAfter.FIFTEEN_MINUTES))
    }

    @Test
    fun aClockThatWentBackLocks() {
        assertTrue(LockRules.lockOnReturn(on = true, leftAt = 10_000, now = 5_000, after = LockAfter.FIFTEEN_MINUTES))
    }

    @Test
    fun closingThePromptJustWaits() {
        for (error in listOf(BiometricPrompt.ERROR_USER_CANCELED, BiometricPrompt.ERROR_NEGATIVE_BUTTON, BiometricPrompt.ERROR_CANCELED)) {
            assertEquals(LockFailure.CANCELLED, LockRules.afterError(error, phoneHasScreenLock = true))
        }
    }

    @Test
    fun tooManyTriesSaysSo() {
        assertEquals(LockFailure.MESSAGE, LockRules.afterError(BiometricPrompt.ERROR_LOCKOUT, phoneHasScreenLock = true))
        assertEquals(LockFailure.MESSAGE, LockRules.afterError(BiometricPrompt.ERROR_LOCKOUT_PERMANENT, phoneHasScreenLock = true))
        assertEquals(LockFailure.MESSAGE, LockRules.afterError(BiometricPrompt.ERROR_TIMEOUT, phoneHasScreenLock = true))
    }

    @Test
    fun aPromptThatCantWorkFallsBackToTheScreenLock() {
        assertEquals(LockFailure.USE_SCREEN_LOCK, LockRules.afterError(BiometricPrompt.ERROR_HW_UNAVAILABLE, phoneHasScreenLock = true))
        assertEquals(LockFailure.USE_SCREEN_LOCK, LockRules.afterError(BiometricPrompt.ERROR_NO_BIOMETRICS, phoneHasScreenLock = true))
    }

    /** Without a screen lock nothing can be asked, so the lock must never keep you from your notes. */
    @Test
    fun noScreenLockNeverLocksYouOut() {
        assertEquals(LockFailure.NO_SCREEN_LOCK, LockRules.afterError(BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL, phoneHasScreenLock = false))
        assertEquals(LockFailure.NO_SCREEN_LOCK, LockRules.afterError(BiometricPrompt.ERROR_HW_NOT_PRESENT, phoneHasScreenLock = false))
    }
}
