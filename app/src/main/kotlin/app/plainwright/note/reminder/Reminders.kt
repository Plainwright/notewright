package app.plainwright.note.reminder

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import app.plainwright.note.MainActivity
import app.plainwright.note.NoteWrightApp
import app.plainwright.note.R
import app.plainwright.note.data.Note
import app.plainwright.note.data.NoteKind
import app.plainwright.note.model.Checklist
import app.plainwright.note.model.ReminderSchedule
import app.plainwright.note.model.Repeat
import app.plainwright.note.model.displayTitle
import app.plainwright.note.model.previewText
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

/**
 * Reminders: one alarm per note with a reminder, and the notification it shows.
 *
 * The note in the database is what counts. When an alarm goes off, NoteWright reads the note again: a note that
 * is gone, in the Trash, or whose reminder was removed or moved later shows nothing. So an alarm left behind does no
 * harm, and NoteWright sets every reminder's alarm again whenever it starts, after the phone restarts, and after an
 * update.
 */
object Reminders {
    const val CHANNEL = "reminders"

    /** Each note's notification is told apart by its tag, the note's id. */
    private const val NOTIFICATION_ID = 1

    private const val GREEN = 0xFF65A30D.toInt()

    /** The sync running now, if any. Only touched on the main thread. */
    private var syncing: Job? = null

    private fun alarms(context: Context): AlarmManager? = context.getSystemService(AlarmManager::class.java)

    /** True when a reminder can show now: notifications are allowed for NoteWright and for its Reminders channel. */
    fun canNotify(context: Context): Boolean {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false
        ensureChannel(context)
        val channel = manager.getNotificationChannel(CHANNEL) ?: return true
        return channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    /**
     * True when Android lets NoteWright set alarms to the minute: always on Android 9 to 11, and on Android 12 and
     * newer while "Alarms & reminders" is allowed (Android 12 and 13 allow it by themselves, 14 and newer don't).
     */
    fun onTime(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms(context)?.canScheduleExactAlarms() == true

    fun ensureChannel(context: Context) {
        val channel = NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_HIGH)
            .setName(context.getString(R.string.reminder_channel))
            .setDescription(context.getString(R.string.reminder_channel_description))
            .build()
        NotificationManagerCompat.from(context).createNotificationChannel(channel)
    }

    /** Sets, or moves, the alarm for note [noteId]'s reminder at [at]. */
    fun schedule(context: Context, noteId: String, at: Long, now: Long = System.currentTimeMillis()) {
        val alarms = alarms(context) ?: return
        val alarm = alarmIntent(context, noteId)
        if (onTime(context)) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ReminderSchedule.nextWake(now, at, exact = true), alarm)
                return
            } catch (e: SecurityException) {
                // "Alarms & reminders" was turned off a moment ago; fall through to an alarm that needs no permission.
            }
        }
        // Still goes off while the phone is idle, just not to the minute.
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ReminderSchedule.nextWake(now, at, exact = false), alarm)
    }

    /** Takes away note [noteId]'s alarm and its reminder notification, if one is showing. */
    fun cancel(context: Context, noteId: String) {
        cancelAlarms(context, listOf(noteId))
        dismiss(context, listOf(noteId))
    }

    fun cancelAlarms(context: Context, noteIds: Collection<String>) {
        val alarms = alarms(context) ?: return
        for (id in noteIds) alarms.cancel(alarmIntent(context, id))
    }

    /** Takes away the reminder notifications of notes [noteIds] that are showing. */
    fun dismiss(context: Context, noteIds: Collection<String>) {
        if (noteIds.isEmpty()) return
        val manager = NotificationManagerCompat.from(context)
        val ids = noteIds.toSet()
        manager.activeNotifications
            .filter { it.id == NOTIFICATION_ID && it.tag in ids }
            .forEach { manager.cancel(it.tag, NOTIFICATION_ID) }
    }

    /**
     * Sets every reminder's alarm again, after the phone restarts, after an update or a restored backup, or once
     * "Alarms & reminders" is allowed. A reminder whose time passed while the phone was off shows now.
     * Returns the sync, joining one that is already running.
     */
    fun sync(app: NoteWrightApp): Job {
        syncing?.takeIf { it.isActive }?.let { return it }
        return app.scope.launch {
            val notes = app.database.notes().withReminders()
            val now = System.currentTimeMillis()
            for (note in notes) {
                val at = note.reminderAt ?: continue
                if (ReminderSchedule.isDue(now, at)) show(app, note.id, at) else schedule(app, note.id, at, now)
            }
        }.also { syncing = it }
    }

    /** Note [noteId]'s alarm went off: show its reminder if it's due, or wait for it if it's still to come. */
    suspend fun onAlarm(app: NoteWrightApp, noteId: String) {
        val note = app.database.notes().get(noteId) ?: return
        val at = note.reminderAt ?: return
        if (note.deletedAt != null) return
        val now = System.currentTimeMillis()
        if (ReminderSchedule.isDue(now, at)) show(app, noteId, at) else schedule(app, noteId, at, now)
    }

    /**
     * Shows note [noteId]'s reminder for [at] and clears it from the note, or moves it on if it repeats, once: the check
     * and the change happen together, under the same lock as saving a note, so the open note can't put a reminder back
     * that went off.
     */
    private suspend fun show(app: NoteWrightApp, noteId: String, at: Long) {
        val dao = app.database.notes()
        var next: Long? = null
        val note = app.writeLock.withLock {
            val note = dao.get(noteId)
            if (note == null || note.deletedAt != null) return@withLock null
            next = Repeat.parse(note.reminderRepeat)?.nextAfter(at, System.currentTimeMillis())
            if (dao.reminderShown(noteId, at, next) == 0) null else note
        } ?: return
        next?.let { schedule(app, noteId, it) }
        notify(app, note, at)
    }

    private fun notify(app: NoteWrightApp, note: Note, at: Long) {
        if (!canNotify(app)) return
        // With the app lock on, or for a locked note, the notification never shows the note's words, on a locked phone or not.
        val builder = if (app.settings.lockOn || note.locked) {
            hidden(app, note.id, at)
        } else {
            val title = note.displayTitle().ifEmpty { app.getString(R.string.untitled) }
            val text = reminderText(note)
            base(app, note.id, at)
                .setContentTitle(title)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                // On a locked phone set to hide private content, the notification says only that a reminder is due.
                .setPublicVersion(hidden(app, note.id, at).build())
                .apply {
                    if (text.isNotEmpty()) {
                        setContentText(text.lineSequence().first())
                        setStyle(NotificationCompat.BigTextStyle().bigText(text))
                    }
                }
        }
        post(app, note.id, builder)
    }

    /**
     * The app lock was just turned on: reminders already showing lose the note's words, and say only that a
     * reminder is due. They still open their note.
     */
    fun hideTextShowing(context: Context) {
        val manager = NotificationManagerCompat.from(context)
        manager.activeNotifications
            .filter { it.id == NOTIFICATION_ID && it.tag != null }
            .forEach { post(context, it.tag, hidden(context, it.tag, it.notification.`when`).setSilent(true)) }
    }

    /** A reminder with no words from the note: "NoteWright reminder, Unlock to see the note". */
    private fun hidden(context: Context, noteId: String, at: Long): NotificationCompat.Builder =
        base(context, noteId, at)
            .setContentTitle(context.getString(R.string.reminder_public_title))
            .setContentText(context.getString(R.string.reminder_public_text))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

    private fun base(context: Context, noteId: String, at: Long): NotificationCompat.Builder =
        NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_reminder)
            .setColor(GREEN)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setWhen(at)
            .setShowWhen(true)
            .setContentIntent(openNote(context, noteId))
            .setAutoCancel(true)

    private fun post(context: Context, noteId: String, builder: NotificationCompat.Builder) {
        try {
            NotificationManagerCompat.from(context).notify(noteId, NOTIFICATION_ID, builder.build())
        } catch (e: SecurityException) {
            // Notifications were turned off a moment ago.
        }
    }

    /** A few lines of the note under its title: its text, or a checklist's items still to do. */
    private fun reminderText(note: Note): String {
        val text = when (note.kind) {
            NoteKind.TEXT -> note.previewText()
            NoteKind.CHECKLIST -> {
                val items = Checklist.parse(note.body).filter { it.text.isNotBlank() }
                // The first item already serves as the title when the checklist has none.
                val shown = if (note.title.isBlank()) items.drop(1) else items
                shown.filter { !it.checked }.joinToString("\n") { "☐ " + it.text.trim() }
            }
        }
        return text.take(MAX_TEXT)
    }

    private const val MAX_TEXT = 600

    /** The alarm for one note. Each note's alarm is its own, told apart by the note's id in its address. */
    private fun alarmIntent(context: Context, noteId: String): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java)
            .putExtra(MainActivity.EXTRA_NOTE_ID, noteId)
            .setData("notewright-reminder:$noteId".toUri())
        return PendingIntent.getBroadcast(
            context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    /** Opens the note, in a fresh NoteWright with the notes list behind it, as a note widget does. */
    private fun openNote(context: Context, noteId: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setAction(MainActivity.ACTION_OPEN_NOTE)
            .putExtra(MainActivity.EXTRA_NOTE_ID, noteId)
            .setData("notewright-reminder:$noteId".toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        return PendingIntent.getActivity(
            context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    /** Android's notification settings for NoteWright, where notifications can be turned back on. */
    fun openNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        if (!tryStart(context, intent)) {
            tryStart(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()))
        }
    }

    /** Android's "Alarms & reminders" page for NoteWright (Android 12 and newer), where on-time reminders are allowed. */
    fun openOnTimeSettings(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri())
        if (!tryStart(context, intent)) {
            tryStart(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()))
        }
    }

    private fun tryStart(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}
