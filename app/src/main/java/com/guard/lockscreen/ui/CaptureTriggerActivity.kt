package com.guard.lockscreen.ui

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import com.guard.lockscreen.R
import com.guard.lockscreen.camera.FrontCameraCapturer
import com.guard.lockscreen.util.GuardPreferences

/**
 * Lockscreen-aware helper activity configured with showWhenLocked / turnScreenOn
 * to assist camera capture across Android versions and finish immediately afterward.
 */
class CaptureTriggerActivity : AppCompatActivity() {

    private var capturer: FrontCameraCapturer? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreenFlags()
        setContentView(R.layout.activity_capture_trigger)

        val reason = intent.getStringExtra("extra_capture_reason") ?: "failed_unlock"

        capturer = FrontCameraCapturer(this, this)
        capturer?.captureFrontPhoto(reason) { success, _ ->
            if (success) {
                GuardPreferences.setLastStatus(this, getString(R.string.msg_capture_saved))
            } else {
                GuardPreferences.setLastStatus(this, getString(R.string.msg_capture_failed))
            }
            finishCleanly()
        }

        // Safety timeout so this helper never stays alive even if a device blocks lockscreen camera
        handler.postDelayed({ finishCleanly() }, 3500L)
    }

    private fun configureLockScreenFlags() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            keyguardManager?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
    }

    private fun finishCleanly() {
        handler.removeCallbacksAndMessages(null)
        capturer?.releaseCamera()
        capturer = null
        if (!isFinishing) {
            finish()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        capturer?.releaseCamera()
        capturer = null
        super.onDestroy()
    }
}
