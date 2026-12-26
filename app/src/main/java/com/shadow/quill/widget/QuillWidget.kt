package com.shadow.quill.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.shadow.quill.R
import com.shadow.quill.ui.MainActivity

class QuillWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) manager.updateAppWidget(id, build(context))
    }

    companion object {
        fun build(context: Context): RemoteViews {
            val v = RemoteViews(context.packageName, R.layout.widget_quill)
            v.setOnClickPendingIntent(R.id.widget_new_note, launch(context, MainActivity.ACTION_NEW_NOTE, 1))
            v.setOnClickPendingIntent(R.id.widget_new_checklist, launch(context, MainActivity.ACTION_NEW_CHECKLIST, 2))
            return v
        }

        private fun launch(context: Context, action: String, code: Int) = PendingIntent.getActivity(
            context, code,
            Intent(context, MainActivity::class.java).setAction(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
