package com.guard.lockscreen.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.guard.lockscreen.R
import com.guard.lockscreen.camera.FrontCameraCapturer
import com.guard.lockscreen.ui.CaptureTriggerActivity
import com.guard.lockscreen.util.GuardPreferences

/**
 * Event-driven service: starts only when an event occurs (failed unlock / screen event / manual test),
 * captures via front camera, releases camera immediately, and stops itself to preserve battery.
 */
class ScreenGuardCaptureService : Service(), LifecycleOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private var capturer: FrontCameraCapturer? = null

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override fun onCreate() {
        super.onCreate()
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val reason = intent?.getStringExtra(EXTRA_REASON) ?: "manual_test"
        startForeground(NOTIFICATION_ID, buildNotification())

        lifecycleRegistry.currentState = Lifecycle.State.STARTED
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED

        // Launch lockscreen-aware helper activity if needed to attach camera lifecycle cleanly
        val triggerActivityIntent = Intent(this, CaptureTriggerActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            putExtra(EXTRA_REASON, reason)
        }
        try {
            startActivity(triggerActivityIntent)
        } catch (_: Exception) {
        }

        capturer = FrontCameraCapturer(this, this)
        capturer?.captureFrontPhoto(reason) { success, _ ->
            if (success) {
                GuardPreferences.setLastStatus(this, getString(R.string.msg_capture_saved))
            } else {
                GuardPreferences.setLastStatus(this, getString(R.string.msg_capture_failed))
            }
            cleanupAndStop()
        }

        return START_NOT_STICKY
    }

    private fun cleanupAndStop() {
        capturer?.releaseCamera()
        capturer = null
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        capturer?.releaseCamera()
        capturer = null
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.channel_desc)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield_guard)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.notif_capturing))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val EXTRA_REASON = "extra_capture_reason"
        private const val CHANNEL_ID = "lock_guard_instant_capture_channel"
        private const val NOTIFICATION_ID = 7041

        fun triggerCapture(context: Context, reason: String) {
            val serviceIntent = Intent(context, ScreenGuardCaptureService::class.java).apply {
                putExtra(EXTRA_REASON, reason)
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(serviceIntent)
                } else {
                    context.startService(serviceIntent)
                }
            } catch (_: Exception) {
                GuardPreferences.setLastStatus(context, context.getString(R.string.msg_capture_failed))
            }
        }
    }
}
