package com.example.wallpaperapp.utils

import android.content.Context
import android.content.SharedPreferences

/**
 * WallpaperPrefs — SharedPreferences wrapper
 * Worker ane MainActivity vacche state share kare che
 */
class WallpaperPrefs(context: Context) {

    companion object {
        private const val PREFS_NAME = "wallpaper_prefs"
        private const val KEY_CURRENT_INDEX = "current_index"
        private const val KEY_LAST_SET_TIME = "last_set_time"
        private const val KEY_IS_RUNNING = "is_running"
        private const val KEY_INTERVAL_MINUTES = "interval_minutes"
        const val DEFAULT_INTERVAL = 15L
    }

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getCurrentIndex(): Int = prefs.getInt(KEY_CURRENT_INDEX, -1)
    fun saveCurrentIndex(index: Int) = prefs.edit().putInt(KEY_CURRENT_INDEX, index).apply()

    fun getLastSetTime(): Long = prefs.getLong(KEY_LAST_SET_TIME, 0L)
    fun saveLastSetTime(time: Long) = prefs.edit().putLong(KEY_LAST_SET_TIME, time).apply()

    fun isRunning(): Boolean = prefs.getBoolean(KEY_IS_RUNNING, false)
    fun setRunning(running: Boolean) = prefs.edit().putBoolean(KEY_IS_RUNNING, running).apply()

    fun getIntervalMinutes(): Long = prefs.getLong(KEY_INTERVAL_MINUTES, DEFAULT_INTERVAL)
    fun setIntervalMinutes(minutes: Long) = prefs.edit().putLong(KEY_INTERVAL_MINUTES, minutes).apply()
}
