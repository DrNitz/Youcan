package com.drnitz.youcan.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.drnitz.youcan.widget.WidgetUpdateHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class WidgetSyncReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_MIDNIGHT_REFRESH,
            ACTION_HOURLY_REFRESH,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val pendingResult = goAsync()
                val appContext = context.applicationContext
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        WidgetUpdateHelper.updateAllNow(appContext)
                        WidgetUpdateHelper.scheduleAllWidgetSync(appContext)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_MIDNIGHT_REFRESH = "com.drnitz.youcan.ACTION_WIDGET_MIDNIGHT_REFRESH"
        const val ACTION_HOURLY_REFRESH = "com.drnitz.youcan.ACTION_WIDGET_HOURLY_REFRESH"
    }
}
