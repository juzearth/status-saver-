package com.peter.status_saver

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.work.WorkManager
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {
    companion object {
        private const val METHOD_CHANNEL = "com.juzearth.status_saver/methods"
        private const val EVENT_CHANNEL = "com.juzearth.status_saver/events"
        private const val SELECT_DIRECTORY_REQUEST = 4101
        private const val NOTIFICATION_PERMISSION_REQUEST = 4102
    }

    private var pendingResult: MethodChannel.Result? = null
    private var eventSink: EventChannel.EventSink? = null

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        StatusNotifications.createChannel(this)

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, METHOD_CHANNEL)
            .setMethodCallHandler { call, result ->
                when (call.method) {
                    "selectStatusDirectory" -> selectStatusDirectory(result)
                    "scanStatuses" -> scanStatuses(result)
                    "triggerManualScan" -> runCommand(result) { StatusScanScheduler.triggerManualScan(this) }
                    "getMonitoringStatus" -> result.success(monitoringStatus())
                    "getLastScanTime" -> result.success(MonitoringPreferences.lastScanTime(this))
                    "startMonitoring" -> runCommand(result) { StatusScanScheduler.start(this) }
                    "stopMonitoring" -> runCommand(result) { StatusScanScheduler.stop(this) }
                    "pauseMonitoring" -> runCommand(result) { StatusScanScheduler.pause(this) }
                    "resumeMonitoring" -> runCommand(result) { StatusScanScheduler.resume(this) }
                    "canPostNotifications" -> result.success(StatusNotifications.hasPermission(this))
                    "requestNotificationPermission" -> requestNotificationPermission(result)
                    else -> result.notImplemented()
                }
            }

        EventChannel(flutterEngine.dartExecutor.binaryMessenger, EVENT_CHANNEL)
            .setStreamHandler(object : EventChannel.StreamHandler {
                override fun onListen(arguments: Any?, events: EventChannel.EventSink?) { eventSink = events }
                override fun onCancel(arguments: Any?) { eventSink = null }
            })
    }

    private fun selectStatusDirectory(result: MethodChannel.Result) {
        if (pendingResult != null) {
            result.error("already_selecting", "A folder selection is already active.", null)
            return
        }
        pendingResult = result
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent, SELECT_DIRECTORY_REQUEST)
    }

    @Deprecated("Deprecated in Android, retained for Flutter activity-result compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == SELECT_DIRECTORY_REQUEST) {
            val result = pendingResult
            pendingResult = null
            if (resultCode != Activity.RESULT_OK || data?.data == null) {
                result?.success(null)
                return
            }
            val uri = data.data!!
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                getSharedPreferences(MonitoringPreferences.FILE, Context.MODE_PRIVATE).edit()
                    .putString(MonitoringPreferences.KEY_SOURCE_URI, uri.toString())
                    .apply()
                result?.success(mapOf("uri" to uri.toString(), "name" to getDisplayName(uri)))
                emit("sourceAccessChanged", mapOf("granted" to true))
            } catch (error: SecurityException) {
                result?.error("permission_denied", "Android did not grant persistent folder access.", error.message)
            }
            return
        }
        super.onActivityResult(requestCode, resultCode, data)
    }

    private fun scanStatuses(result: MethodChannel.Result) {
        val source = StatusScanner.sourceUri(this)
        if (source == null) {
            result.error("source_unavailable", "Select a media folder before scanning.", null)
            return
        }
        emit("scanStarted")
        try {
            val statuses = StatusScanner.scan(this, source)
            val newStatuses = MonitoringPreferences.findNewSignatures(this, statuses)
            MonitoringPreferences.setLastScanTime(this, System.currentTimeMillis())
            if (newStatuses.isNotEmpty() && MonitoringPreferences.isEnabled(this)) {
                StatusNotifications.showNewStatuses(this, newStatuses)
            }
            emit("scanCompleted", mapOf("count" to statuses.size, "newCount" to newStatuses.size))
            result.success(statuses)
        } catch (error: SecurityException) {
            emit("sourceAccessChanged", mapOf("granted" to false))
            result.error("permission_denied", "Access to the selected folder was revoked.", error.message)
        } catch (error: Exception) {
            emit("error", mapOf("message" to (error.message ?: "Scan failed.")))
            result.error("scan_failed", "The selected folder could not be scanned.", error.message)
        }
    }

    private fun requestNotificationPermission(result: MethodChannel.Result) {
        if (Build.VERSION.SDK_INT < 33 || StatusNotifications.hasPermission(this)) {
            result.success(StatusNotifications.hasPermission(this))
            return
        }
        ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), NOTIFICATION_PERMISSION_REQUEST)
        result.success(true) // Request was launched; query canPostNotifications for the user's decision.
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == NOTIFICATION_PERMISSION_REQUEST) {
            emit("notificationPermissionChanged", mapOf("granted" to StatusNotifications.hasPermission(this)))
        }
    }

    private fun runCommand(result: MethodChannel.Result, block: () -> Unit) {
        try {
            block()
            result.success(null)
            emit("monitoringStateChanged", monitoringStatus())
        } catch (error: Exception) {
            result.error("monitoring_failed", "Monitoring could not be updated.", error.message)
        }
    }

    private fun monitoringStatus(): Map<String, Any> {
        val sourceSelected = StatusScanner.sourceUri(this) != null
        val state = when {
            !sourceSelected -> "SOURCE_UNAVAILABLE"
            MonitoringPreferences.isPaused(this) -> "PAUSED"
            MonitoringPreferences.isEnabled(this) -> "ACTIVE"
            else -> "PAUSED"
        }
        return mapOf(
            "state" to state,
            "lastScanTime" to MonitoringPreferences.lastScanTime(this),
            "sourceSelected" to sourceSelected,
            "notificationPermission" to StatusNotifications.hasPermission(this),
        )
    }

    private fun emit(type: String, payload: Map<String, Any?> = emptyMap()) {
        eventSink?.success(mapOf("type" to type, "payload" to payload))
    }

    private fun getDisplayName(uri: Uri): String {
        val segment = uri.lastPathSegment ?: "Selected folder"
        return segment.substringAfterLast(':').ifBlank { segment }
    }
}
