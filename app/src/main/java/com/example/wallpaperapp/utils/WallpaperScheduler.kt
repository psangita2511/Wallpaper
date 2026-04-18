package com.example.wallpaperapp.utils

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.wallpaperapp.worker.WallpaperWorker
import java.util.concurrent.TimeUnit

/**
 * WallpaperScheduler — WorkManager schedule/cancel handle kare che.
 *
 * PeriodicWorkRequest:
 *  - Minimum interval: 15 minutes (Android OS limit)
 *  - KEEP policy: existing work replace nahi thashe jya sudhi re-schedule na kariye
 *  - REPLACE policy: new interval sathe restart thashe
 *
 * Constraints:
 *  - CONNECTED nathi rakhyu — wallpaper local resources thi set thay che (no internet needed)
 *  - requiresBatteryNotLow = false — background e chal sake che
 */
object WallpaperScheduler {

    private const val TAG = "WallpaperScheduler"

    /**
     * WorkManager sathe periodic work schedule kare che.
     * @param intervalMinutes — minimum 15 minutes (OS limitation)
     * @param replace — true: existing work cancel kari new schedule kare
     */
    fun schedule(context: Context, intervalMinutes: Long = 15L, replace: Boolean = false) {
        val safeInterval = maxOf(intervalMinutes, 15L) // WorkManager minimum = 15 min

        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(false)    // Battery low hoy to pan chal
            .setRequiredNetworkType(NetworkType.NOT_REQUIRED) // No internet needed
            .build()

        val workRequest = PeriodicWorkRequestBuilder<WallpaperWorker>(
            safeInterval, TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .addTag(WallpaperWorker.TAG)
            .build()

        val policy = if (replace) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE
                     else ExistingPeriodicWorkPolicy.KEEP

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WallpaperWorker.WORK_NAME,
            policy,
            workRequest
        )

        Log.d(TAG, "WorkManager scheduled: every $safeInterval minutes (replace=$replace)")
    }

    /**
     * WorkManager worker cancel kare che (auto-change band kare)
     */
    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WallpaperWorker.WORK_NAME)
        Log.d(TAG, "WorkManager cancelled")
    }

    /**
     * Current work ni state LiveData return kare che — UI observe kari shake
     */
    fun getWorkInfoLiveData(context: Context) =
        WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkLiveData(WallpaperWorker.WORK_NAME)

    /**
     * Haju koi work enqueued/running che ke nahi te check kare che
     */
    fun isScheduled(context: Context): Boolean {
        val infos = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWork(WallpaperWorker.WORK_NAME)
            .get()
        return infos?.any {
            it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING
        } == true
    }
}
