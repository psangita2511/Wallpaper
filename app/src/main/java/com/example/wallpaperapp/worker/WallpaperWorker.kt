package com.example.wallpaperapp.worker

import android.app.WallpaperManager
import android.content.Context
import android.graphics.BitmapFactory
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.wallpaperapp.utils.WallpaperPrefs

/**
 * WallpaperWorker — WorkManager thi dar 15 minute e automatically run thashe.
 *
 * CoroutineWorker use karyo che karan:
 *  - IO operations (bitmap load + WallpaperManager) blocking hoi sake che
 *  - CoroutineWorker automatically background thread pe run kare che
 *  - doWork() suspend function che — coroutine-safe
 */
class WallpaperWorker(
    private val context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        const val TAG = "WallpaperWorker"
        const val WORK_NAME = "wallpaper_auto_changer"

        // Raw resource names — wallpaper_01 to wallpaper_10
        private val WALLPAPER_RAW_NAMES = listOf(
            "wallpaper_01", "wallpaper_02", "wallpaper_03",
            "wallpaper_04", "wallpaper_05", "wallpaper_06",
            "wallpaper_07", "wallpaper_08", "wallpaper_09",
            "wallpaper_10"
        )
    }

    override suspend fun doWork(): Result {
        return try {
            Log.d(TAG, "doWork() started — setting wallpaper")

            val prefs = WallpaperPrefs(context)

            // Get next index (cycle through all wallpapers)
            val currentIndex = prefs.getCurrentIndex()
            val nextIndex = (currentIndex + 1) % WALLPAPER_RAW_NAMES.size

            // Load bitmap from raw resource
            val resName = WALLPAPER_RAW_NAMES[nextIndex]
            val resId = context.resources.getIdentifier(resName, "raw", context.packageName)

            if (resId == 0) {
                Log.e(TAG, "Resource not found: $resName")
                return Result.failure()
            }

            val bitmap = context.resources.openRawResource(resId).use { stream ->
                BitmapFactory.decodeStream(stream)
            }

            if (bitmap == null) {
                Log.e(TAG, "Failed to decode bitmap: $resName")
                return Result.failure()
            }

            // Set wallpaper using WallpaperManager
            val wallpaperManager = WallpaperManager.getInstance(context)
            wallpaperManager.setBitmap(bitmap)
            bitmap.recycle()

            // Save next index & timestamp
            prefs.saveCurrentIndex(nextIndex)
            prefs.saveLastSetTime(System.currentTimeMillis())

            Log.d(TAG, "Wallpaper set successfully: $resName (index $nextIndex)")
            Result.success()

        } catch (e: Exception) {
            Log.e(TAG, "Error setting wallpaper: ${e.message}", e)
            // Retry once on failure
            Result.retry()
        }
    }
}
