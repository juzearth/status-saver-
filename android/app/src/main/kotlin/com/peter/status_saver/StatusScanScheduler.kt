package com.peter.status_saver

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object StatusScanScheduler {
    private const val PERIODIC_NAME = "status_saver_periodic_scan"
    private const val MANUAL_NAME = "status_saver_manual_scan"

    fun start(context: Context) {
        val request = PeriodicWorkRequestBuilder<StatusScanWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
        MonitoringPreferences.setState(context, enabled = true)
    }

    fun stop(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC_NAME)
        MonitoringPreferences.setState(context, enabled = false)
    }

    fun pause(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC_NAME)
        MonitoringPreferences.setState(context, enabled = true, paused = true)
    }

    fun resume(context: Context) = start(context)

    fun triggerManualScan(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            MANUAL_NAME,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<StatusScanWorker>().build(),
        )
    }
}
