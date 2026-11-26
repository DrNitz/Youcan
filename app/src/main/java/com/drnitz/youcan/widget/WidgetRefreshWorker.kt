package com.drnitz.youcan.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class WidgetRefreshWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            WidgetUpdateHelper.updateAllNow(applicationContext)
            WidgetUpdateHelper.scheduleHourlyRefresh(applicationContext)
            WidgetUpdateHelper.scheduleMidnightRefresh(applicationContext)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
