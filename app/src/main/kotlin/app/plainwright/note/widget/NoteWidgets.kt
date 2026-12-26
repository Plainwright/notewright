package app.plainwright.note.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.StrikethroughSpan
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.edit
import androidx.core.net.toUri
import app.plainwright.note.MainActivity
import app.plainwright.note.NoteWrightApp
import app.plainwright.note.R
import app.plainwright.note.data.Note
import app.plainwright.note.data.NoteKind
import app.plainwright.note.ui.NoteColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The note widgets on the home screen: which note each one shows, and drawing them. Each widget remembers its
 * note's id on this phone only; the note itself is read from the database every time it is drawn.
 */
object NoteWidgets {
    private const val PREFS = "widgets"
    private const val ACTION_CHOOSE = "app.plainwright.note.action.CHOOSE_WIDGET_NOTE"

    /** Watches the notes while note widgets are on the home screen. Only touched on the main thread. */
    private var watching: Job? = null

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun key(widgetId: Int) = "note_$widgetId"

    /** The id of the note widget [widgetId] shows, or null while it has none. */
    fun noteFor(context: Context, widgetId: Int): String? = prefs(context).getString(key(widgetId), null)

    fun setNote(context: Context, widgetId: Int, noteId: String) = prefs(context).edit { putString(key(widgetId), noteId) }

    /** Forgets widgets taken off the home screen. */
    fun forget(context: Context, widgetIds: IntArray) = prefs(context).edit { widgetIds.forEach { remove(key(it)) } }

    /** After moving to a new phone the launcher gives widgets new ids; each keeps its note. */
    fun move(context: Context, oldIds: IntArray, newIds: IntArray) {
        val prefs = prefs(context)
        val notes = oldIds.map { prefs.getString(key(it), null) }
        prefs.edit {
            oldIds.forEach { remove(key(it)) }
            newIds.zip(notes).forEach { (id, note) -> if (note != null) putString(key(id), note) }
        }
    }

    private fun provider(context: Context) = ComponentName(context, NoteWidget::class.java)

    /** Every note widget on the home screen. */
    fun ids(context: Context): IntArray = AppWidgetManager.getInstance(context).getAppWidgetIds(provider(context))

    /** True when [widgetId] is one of NoteWright's note widgets, so another app can't steer a different widget. */
    fun isNoteWidget(context: Context, widgetId: Int): Boolean =
        widgetId != AppWidgetManager.INVALID_APPWIDGET_ID &&
            AppWidgetManager.getInstance(context).getAppWidgetInfo(widgetId)?.provider == provider(context)

    /**
     * Keeps note widgets up to date while notes change: as you type, after a restore, when a note goes to the
     * Trash. Does nothing while no note widget is on the home screen.
     */
    fun watch(app: NoteWrightApp) {
        if (watching?.isActive == true || ids(app).isEmpty()) return
        watching = app.scope.launch {
            app.database.notes().observeAll().collectLatest { notes ->
                // A note saves often while you type; draw once it settles.
                delay(300)
                draw(app, ids(app), notes.associateBy { it.id })
            }
        }
    }

    /** The last note widget left the home screen. */
    fun stopWatching() {
        watching?.cancel()
        watching = null
    }

    /** Draws widgets [widgetIds] again from the database, then calls [done]. */
    fun update(app: NoteWrightApp, widgetIds: IntArray, done: () -> Unit = {}) {
        app.scope.launch {
            try {
                val noteIds = widgetIds.toList().mapNotNull { noteFor(app, it) }.distinct()
                val notes = if (noteIds.isEmpty()) emptyList() else app.database.notes().getMany(noteIds)
                draw(app, widgetIds, notes.associateBy { it.id })
            } finally {
                done()
            }
        }
        watch(app)
    }

    fun updateAll(app: NoteWrightApp) {
        val ids = ids(app)
        if (ids.isNotEmpty()) update(app, ids)
    }

    private suspend fun draw(app: NoteWrightApp, widgetIds: IntArray, notes: Map<String, Note>) =
        withContext(Dispatchers.Default) {
            val manager = AppWidgetManager.getInstance(app)
            val locked = app.settings.lockOn
            for (widgetId in widgetIds) {
                val noteId = noteFor(app, widgetId)
                val content = WidgetContent.of(noteId?.let { notes[it] }, chosen = noteId != null, locked = locked)
                manager.updateAppWidget(widgetId, views(app, widgetId, content))
                // Always, so a note that was just locked or swapped doesn't leave its old lines with the launcher.
                @Suppress("DEPRECATION")
                manager.notifyAppWidgetViewDataChanged(widgetId, R.id.widget_lines)
            }
        }

    private fun views(context: Context, widgetId: Int, content: WidgetContent): RemoteViews {
        val res = context.resources
        val title: String
        val body: CharSequence
        val color: Int
        when (content) {
            WidgetContent.Choose -> {
                title = res.getString(R.string.widget_choose_title)
                body = res.getString(R.string.widget_choose_body)
                color = 0
            }
            WidgetContent.Gone -> {
                title = res.getString(R.string.widget_gone_title)
                body = res.getString(R.string.widget_gone_body)
                color = 0
            }
            is WidgetContent.Trashed -> {
                title = when {
                    content.title == null -> res.getString(R.string.widget_locked_title)
                    content.title.isEmpty() -> res.getString(R.string.untitled)
                    else -> content.title
                }
                body = res.getString(R.string.widget_trashed_body)
                color = 0
            }
            is WidgetContent.Locked -> {
                title = res.getString(R.string.widget_locked_title)
                body = res.getString(R.string.widget_locked_body)
                color = content.color
            }
            is WidgetContent.Show -> {
                title = content.title
                body = ""
                color = content.color
            }
        }
        val views = RemoteViews(context.packageName, R.layout.widget_note)
        views.setTextViewText(R.id.widget_title, title)
        views.setViewVisibility(R.id.widget_title, if (title.isEmpty()) View.GONE else View.VISIBLE)
        views.setTextViewText(R.id.widget_body, body)
        views.setViewVisibility(R.id.widget_body, if (body.isEmpty()) View.GONE else View.VISIBLE)
        val scrolls = content is WidgetContent.Show && content.lines.isNotEmpty()
        views.setViewVisibility(R.id.widget_lines, if (scrolls) View.VISIBLE else View.GONE)
        if (content is WidgetContent.Show) fillLines(context, views, widgetId, content.noteId)
        paint(context, views, color, quiet = content !is WidgetContent.Show)
        val tap = when (content) {
            is WidgetContent.Show -> openNote(context, widgetId, content.noteId)
            is WidgetContent.Locked -> openNote(context, widgetId, content.noteId)
            else -> choose(context, widgetId)
        }
        views.setOnClickPendingIntent(android.R.id.background, tap)
        return views
    }

    /** One line as the widget shows it; checklist items get a box, ticked ones struck through, as in the note. */
    fun lineText(line: WidgetLine): CharSequence = when (line.checked) {
        null -> line.text
        false -> "☐ ${line.text}"
        true -> SpannableStringBuilder("☑ ").apply {
            val start = length
            append(line.text)
            setSpan(StrikethroughSpan(), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    /** Hands the widget's list to [NoteWidgetService]. The address keeps Android from sharing a list between widgets. */
    private fun fillLines(context: Context, views: RemoteViews, widgetId: Int, noteId: String) {
        val list = Intent(context, NoteWidgetService::class.java)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            .setData("notewright-widget-lines:$widgetId".toUri())
        // Deprecated from Android 15 in favour of passing the whole list at once, which needs Android 12.
        @Suppress("DEPRECATION")
        views.setRemoteAdapter(R.id.widget_lines, list)
        views.setPendingIntentTemplate(R.id.widget_lines, openNote(context, widgetId, noteId))
    }

    /**
     * The note's colour behind the text. From Android 12 the launcher picks the light or dark shade itself, so the
     * widget follows dark mode at once; before that the shade is picked now and the app redraws on a change.
     */
    private fun paint(context: Context, views: RemoteViews, color: Int, quiet: Boolean) {
        val background = NoteColors.resource(color)
        val body = if (quiet) R.color.widget_text_muted else R.color.widget_text
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            views.setColor(R.id.widget_bg, "setColorFilter", background)
            views.setColor(R.id.widget_title, "setTextColor", R.color.widget_text)
            views.setColor(R.id.widget_body, "setTextColor", body)
        } else {
            views.setInt(R.id.widget_bg, "setColorFilter", context.getColor(background))
            views.setTextColor(R.id.widget_title, context.getColor(R.color.widget_text))
            views.setTextColor(R.id.widget_body, context.getColor(body))
        }
    }

    /** Opens the note, in a fresh NoteWright with the notes list behind it. */
    private fun openNote(context: Context, widgetId: Int, noteId: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setAction(MainActivity.ACTION_OPEN_NOTE)
            .putExtra(MainActivity.EXTRA_NOTE_ID, noteId)
            // One tap target per widget, so two widgets never share one.
            .setData("notewright-widget:$widgetId".toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        return PendingIntent.getActivity(
            context, widgetId, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    /** Lets you pick the note widget [widgetId] shows. */
    private fun choose(context: Context, widgetId: Int): PendingIntent {
        val intent = Intent(context, NoteWidgetPicker::class.java)
            .setAction(ACTION_CHOOSE)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            .setData("notewright-widget:$widgetId".toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        return PendingIntent.getActivity(
            context, widgetId, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    /** Starts a new note or checklist, as the Quick add widget does. */
    fun newNote(context: Context, kind: NoteKind): PendingIntent {
        val action = when (kind) {
            NoteKind.TEXT -> MainActivity.ACTION_NEW_NOTE
            NoteKind.CHECKLIST -> MainActivity.ACTION_NEW_CHECKLIST
        }
        val intent = Intent(context, MainActivity::class.java)
            .setAction(action)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        return PendingIntent.getActivity(
            context, kind.ordinal, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    /** True when the launcher can put a widget on the home screen for you. */
    fun canPin(context: Context): Boolean = AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported

    /**
     * Asks the launcher to put a widget for note [noteId] on the home screen. The launcher asks you first; once
     * placed, [WidgetPinned] hears which widget it became and points it at the note.
     */
    fun requestPin(context: Context, noteId: String): Boolean {
        val callback = Intent(context, WidgetPinned::class.java)
            .putExtra(MainActivity.EXTRA_NOTE_ID, noteId)
            .setData("notewright-note:$noteId".toUri())
        // Mutable so the launcher can add the new widget's id; it goes to WidgetPinned and nowhere else.
        val pending = PendingIntent.getBroadcast(
            context, 0, callback, PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return AppWidgetManager.getInstance(context).requestPinAppWidget(provider(context), null, pending)
    }
}
