package app.plainwright.note.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import app.plainwright.note.MainActivity
import app.plainwright.note.NoteWrightApp
import app.plainwright.note.R
import app.plainwright.note.data.NoteKind

/** The Note widget: one note or checklist on the home screen, in its colour. */
class NoteWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
        val pending = goAsync()
        NoteWidgets.update(context.applicationContext as NoteWrightApp, widgetIds) { pending.finish() }
    }

    override fun onDeleted(context: Context, widgetIds: IntArray) = NoteWidgets.forget(context, widgetIds)

    override fun onDisabled(context: Context) = NoteWidgets.stopWatching()

    override fun onRestored(context: Context, oldWidgetIds: IntArray, newWidgetIds: IntArray) =
        NoteWidgets.move(context, oldWidgetIds, newWidgetIds)
}

/** The Quick add widget: start a note or a checklist in one tap. */
class QuickAddWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.widget_quick_add)
        views.setOnClickPendingIntent(R.id.quick_add_note, NoteWidgets.newNote(context, NoteKind.TEXT))
        views.setOnClickPendingIntent(R.id.quick_add_checklist, NoteWidgets.newNote(context, NoteKind.CHECKLIST))
        manager.updateAppWidget(widgetIds, views)
    }
}

/**
 * Hears that a note widget asked for with Add to home screen was placed, and points it at its note. Not exported:
 * only the launcher's answer to NoteWright's own request, sent on NoteWright's behalf, reaches it.
 */
class WidgetPinned : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val noteId = intent.getStringExtra(MainActivity.EXTRA_NOTE_ID) ?: return
        if (!NoteWidgets.isNoteWidget(context, widgetId)) return
        NoteWidgets.setNote(context, widgetId, noteId)
        val pending = goAsync()
        NoteWidgets.update(context.applicationContext as NoteWrightApp, intArrayOf(widgetId)) { pending.finish() }
    }
}
