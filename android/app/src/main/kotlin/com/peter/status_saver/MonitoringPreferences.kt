package com.peter.status_saver

import android.content.Context

object MonitoringPreferences {
    const val FILE = "status_saver_monitoring"
    const val KEY_SOURCE_URI = "status_directory_uri"
    private const val KEY_ENABLED = "monitoring_enabled"
    private const val KEY_PAUSED = "monitoring_paused"
    private const val KEY_LAST_SCAN = "last_scan_time"
    private const val KEY_KNOWN = "known_media_signatures"

    fun isEnabled(context: Context) = prefs(context).getBoolean(KEY_ENABLED, false)
    fun isPaused(context: Context) = prefs(context).getBoolean(KEY_PAUSED, false)
    fun lastScanTime(context: Context) = prefs(context).getLong(KEY_LAST_SCAN, 0L)

    fun setState(context: Context, enabled: Boolean, paused: Boolean = false) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).putBoolean(KEY_PAUSED, paused).apply()
    }

    fun setLastScanTime(context: Context, time: Long) {
        prefs(context).edit().putLong(KEY_LAST_SCAN, time).apply()
    }

    @Synchronized
    fun findNewSignatures(context: Context, statuses: List<Map<String, Any?>>): List<Map<String, Any?>> {
        val shared = prefs(context)
        val old = shared.getStringSet(KEY_KNOWN, emptySet())?.toSet().orEmpty()
        val current = statuses.associateBy(::signature)
        val firstScan = !shared.contains(KEY_KNOWN)
        shared.edit().putStringSet(KEY_KNOWN, current.keys).apply()
        return if (firstScan) emptyList() else current.filterKeys { it !in old }.values.toList()
    }

    private fun signature(item: Map<String, Any?>) =
        "${item["fileUri"]}|${item["fileSize"]}|${item["dateModified"]}"

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
