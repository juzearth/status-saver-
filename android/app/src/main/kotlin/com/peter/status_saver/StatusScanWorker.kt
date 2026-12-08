package com.peter.status_saver

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class StatusScanWorker(context: Context, parameters: WorkerParameters) : Worker(context, parameters) {
    override fun doWork(): Result {
        if (MonitoringPreferences.isPaused(applicationContext)) return Result.success()
        val source = StatusScanner.sourceUri(applicationContext) ?: return Result.failure()
        return try {
            val statuses = StatusScanner.scan(applicationContext, source)
            val newStatuses = MonitoringPreferences.findNewSignatures(applicationContext, statuses)
            MonitoringPreferences.setLastScanTime(applicationContext, System.currentTimeMillis())
            if (MonitoringPreferences.isEnabled(applicationContext) && newStatuses.isNotEmpty()) {
                StatusNotifications.showNewStatuses(applicationContext, newStatuses)
            }
            Result.success()
        } catch (_: SecurityException) {
            Result.failure()
        } catch (_: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}
