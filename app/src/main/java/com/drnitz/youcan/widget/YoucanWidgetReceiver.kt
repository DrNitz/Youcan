package com.drnitz.youcan.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

abstract class BaseYoucanWidgetReceiver : GlanceAppWidgetReceiver() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                WidgetUpdateHelper.updateWidgetsNow(appContext, glanceAppWidget)
                WidgetUpdateHelper.scheduleAllWidgetSync(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        WidgetUpdateHelper.cleanupWidgetPrefs(context, appWidgetIds)
    }
}

class YoucanWidgetReceiver : BaseYoucanWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = YoucanGlanceWidget()
}
