package app.plainwright.note.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import app.plainwright.note.NoteWrightApp
import app.plainwright.note.R
import kotlinx.coroutines.runBlocking

/** Fills the lines of a [NoteWidget], so a long note or checklist scrolls. Runs inside NoteWright, only when a widget asks. */
class NoteWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = Lines(
        applicationContext as NoteWrightApp,
        intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID),
    )

    private class Lines(private val app: NoteWrightApp, private val widgetId: Int) : RemoteViewsFactory {
        private var lines: List<WidgetLine> = emptyList()

        override fun onCreate() = Unit

        // Called on a background thread, so waiting for the database is fine here. It goes through WidgetContent like
        // the rest of the widget, so with the app lock on, or for a locked note, there are no lines to give.
        override fun onDataSetChanged() {
            val noteId = NoteWidgets.noteFor(app, widgetId)
            val note = noteId?.let { runBlocking { app.database.notes().getMany(listOf(it)) }.firstOrNull() }
            val content = WidgetContent.of(note, chosen = noteId != null, locked = app.settings.lockOn)
            lines = (content as? WidgetContent.Show)?.lines.orEmpty()
        }

        override fun onDestroy() {
            lines = emptyList()
        }

        override fun getCount(): Int = lines.size

        override fun getViewAt(position: Int): RemoteViews {
            val row = RemoteViews(app.packageName, R.layout.widget_note_line)
            val line = lines.getOrNull(position) ?: return row
            row.setTextViewText(R.id.widget_line, NoteWidgets.lineText(line))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) row.setColor(R.id.widget_line, "setTextColor", R.color.widget_text)
            // A tap anywhere on the lines opens the note; the widget says which one.
            row.setOnClickFillInIntent(R.id.widget_line, Intent())
            return row
        }

        override fun getLoadingView(): RemoteViews = RemoteViews(app.packageName, R.layout.widget_note_line)

        override fun getViewTypeCount(): Int = 1

        override fun getItemId(position: Int): Long = position.toLong()

        override fun hasStableIds(): Boolean = false
    }
}
