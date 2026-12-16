package app.plainwright.note.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.plainwright.note.MainActivity
import app.plainwright.note.NoteWrightApp
import kotlinx.coroutines.launch

/** A reminder's alarm went off. Not exported: only NoteWright's own alarms reach it. */
class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val noteId = intent.getStringExtra(MainActivity.EXTRA_NOTE_ID) ?: return
        val app = context.applicationContext as NoteWrightApp
        val pending = goAsync()
        app.scope.launch {
            try {
                Reminders.onAlarm(app, noteId)
            } finally {
                pending.finish()
            }
        }
    }
}

/**
 * Sets every reminder's alarm again when Android has dropped them or can now make them exact: after the phone
 * restarts, after NoteWright is updated, and when "Alarms & reminders" is allowed for NoteWright. Not exported:
 * these broadcasts come from Android itself, which reaches it anyway.
 */
class ReminderRestartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in ACTIONS) return
        val app = context.applicationContext as NoteWrightApp
        val pending = goAsync()
        Reminders.sync(app).invokeOnCompletion { pending.finish() }
    }

    private companion object {
        val ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            // AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED, Android 12 and newer.
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
    }
}
