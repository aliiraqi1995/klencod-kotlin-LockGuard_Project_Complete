package com.guard.lockscreen.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.guard.lockscreen.service.ScreenGuardCaptureService
import com.guard.lockscreen.util.GuardPreferences

class ScreenWakeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val mode = GuardPreferences.getTriggerMode(context)

        // Battery-friendly: if user chose failed-unlock-only mode, ignore routine screen wakeups
        if (mode == GuardPreferences.MODE_FAILED_UNLOCK_ONLY && action == Intent.ACTION_SCREEN_ON) {
            return
        }

        if (action == Intent.ACTION_SCREEN_ON || action == Intent.ACTION_USER_PRESENT) {
            val reason = if (action == Intent.ACTION_USER_PRESENT) "user_present" else "screen_on"
            ScreenGuardCaptureService.triggerCapture(context, reason)
        }
    }
}
