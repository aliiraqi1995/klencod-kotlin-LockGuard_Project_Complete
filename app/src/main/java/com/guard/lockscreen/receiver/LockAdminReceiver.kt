package com.guard.lockscreen.receiver

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import android.os.UserHandle
import com.guard.lockscreen.service.ScreenGuardCaptureService
import com.guard.lockscreen.util.GuardPreferences

class LockAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        GuardPreferences.setLastStatus(context, "تم تفعيل مسؤول الجهاز بنجاح")
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
        GuardPreferences.setLastStatus(context, "تم إيقاف مسؤول الجهاز")
    }

    override fun onPasswordFailed(context: Context, intent: Intent, userHandle: UserHandle) {
        super.onPasswordFailed(context, intent, userHandle)
        ScreenGuardCaptureService.triggerCapture(context, "failed_unlock")
    }

    @Deprecated("Deprecated in Java")
    override fun onPasswordFailed(context: Context, intent: Intent) {
        super.onPasswordFailed(context, intent)
        ScreenGuardCaptureService.triggerCapture(context, "failed_unlock")
    }
}
