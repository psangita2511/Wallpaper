package com.example.wallpaperapp.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.work.WorkInfo
import com.example.wallpaperapp.databinding.ActivityMainBinding
import com.example.wallpaperapp.utils.WallpaperPrefs
import com.example.wallpaperapp.utils.WallpaperScheduler
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: WallpaperPrefs

    // Notification permission launcher (Android 13+)
    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startAutoChange()
        } else {
            // Can still run — notifications just won't show
            startAutoChange()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = WallpaperPrefs(this)

        setupUI()
        observeWorkManager()
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun setupUI() {
        binding.btnStart.setOnClickListener {
            requestNotificationPermissionAndStart()
        }

        binding.btnStop.setOnClickListener {
            stopAutoChange()
        }

        binding.btnSetNow.setOnClickListener {
            setWallpaperNow()
        }

        // Interval chips
        binding.chip15.setOnClickListener { setInterval(15L) }
        binding.chip30.setOnClickListener { setInterval(30L) }
        binding.chip60.setOnClickListener { setInterval(60L) }
    }

    private fun requestNotificationPermissionAndStart() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasPermission = ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

            if (!hasPermission) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        startAutoChange()
    }

    private fun startAutoChange() {
        val interval = prefs.getIntervalMinutes()
        WallpaperScheduler.schedule(this, interval, replace = true)
        prefs.setRunning(true)
        refreshStatus()
        Toast.makeText(
            this,
            "Auto wallpaper started! Every $interval min",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun stopAutoChange() {
        WallpaperScheduler.cancel(this)
        prefs.setRunning(false)
        refreshStatus()
        Toast.makeText(this, "Auto wallpaper stopped", Toast.LENGTH_SHORT).show()
    }

    private fun setWallpaperNow() {
        // Trigger immediate one-time work
        binding.btnSetNow.isEnabled = false
        binding.btnSetNow.text = "Setting..."

        androidx.work.OneTimeWorkRequestBuilder<com.example.wallpaperapp.worker.WallpaperWorker>()
            .addTag("instant_wallpaper")
            .build()
            .also { request ->
                androidx.work.WorkManager.getInstance(this).enqueue(request)

                androidx.work.WorkManager.getInstance(this)
                    .getWorkInfoByIdLiveData(request.id)
                    .observe(this) { info ->
                        if (info != null && info.state.isFinished) {
                            binding.btnSetNow.isEnabled = true
                            binding.btnSetNow.text = "🔄 Set Wallpaper Now"
                            refreshStatus()

                            val msg = if (info.state == WorkInfo.State.SUCCEEDED)
                                "✅ Wallpaper changed!" else "❌ Failed to change wallpaper"
                            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                        }
                    }
            }
    }

    private fun setInterval(minutes: Long) {
        prefs.setIntervalMinutes(minutes)

        // Update chip visuals
        binding.chip15.alpha = if (minutes == 15L) 1f else 0.5f
        binding.chip30.alpha = if (minutes == 30L) 1f else 0.5f
        binding.chip60.alpha = if (minutes == 60L) 1f else 0.5f

        // If already running, reschedule with new interval
        if (prefs.isRunning()) {
            WallpaperScheduler.schedule(this, minutes, replace = true)
            Toast.makeText(this, "Interval updated to $minutes min", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * WorkManager ni state observe karo — ENQUEUED/RUNNING/CANCELLED
     */
    private fun observeWorkManager() {
        WallpaperScheduler.getWorkInfoLiveData(this).observe(this, Observer { workInfoList ->
            if (workInfoList.isNullOrEmpty()) {
                updateStatusBadge(false, "Not started")
                return@Observer
            }

            val info = workInfoList.firstOrNull()
            when (info?.state) {
                WorkInfo.State.ENQUEUED -> updateStatusBadge(true, "⏳ Scheduled — waiting for next run")
                WorkInfo.State.RUNNING  -> updateStatusBadge(true, "⚡ Running now...")
                WorkInfo.State.CANCELLED,
                WorkInfo.State.FAILED   -> updateStatusBadge(false, "Stopped")
                else                    -> updateStatusBadge(false, "Idle")
            }
        })
    }

    private fun updateStatusBadge(active: Boolean, status: String) {
        binding.tvStatus.text = status
        binding.statusDot.setBackgroundResource(
            if (active) com.example.wallpaperapp.R.drawable.dot_active
            else com.example.wallpaperapp.R.drawable.dot_inactive
        )
        binding.btnStart.isEnabled = !active
        binding.btnStop.isEnabled = active
        binding.btnStart.alpha = if (!active) 1f else 0.5f
        binding.btnStop.alpha = if (active) 1f else 0.5f
    }

    private fun refreshStatus() {
        // Last wallpaper set time
        val lastTime = prefs.getLastSetTime()
        if (lastTime > 0L) {
            val formatted = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(lastTime))
            binding.tvLastSet.text = "Last changed: $formatted"
            binding.tvLastSet.visibility = View.VISIBLE
        } else {
            binding.tvLastSet.text = "No wallpaper set yet"
            binding.tvLastSet.visibility = View.VISIBLE
        }

        // Current wallpaper index
        val idx = prefs.getCurrentIndex()
        binding.tvCurrentWallpaper.text = if (idx >= 0) "Wallpaper #${idx + 1} / 10" else "—"

        // Current interval
        val interval = prefs.getIntervalMinutes()
        binding.chip15.alpha = if (interval == 15L) 1f else 0.5f
        binding.chip30.alpha = if (interval == 30L) 1f else 0.5f
        binding.chip60.alpha = if (interval == 60L) 1f else 0.5f
    }
}
