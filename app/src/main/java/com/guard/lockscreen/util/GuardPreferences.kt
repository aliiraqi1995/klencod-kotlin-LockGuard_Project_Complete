package com.guard.lockscreen.util

import android.content.Context

object GuardPreferences {
    private const val PREFS_NAME = "lock_guard_prefs"
    private const val KEY_TRIGGER_MODE = "trigger_mode"
    private const val KEY_LAST_STATUS = "last_status"

    const val MODE_FAILED_UNLOCK_ONLY = "failed_unlock_only"
    const val MODE_SCREEN_ON_AND_FAILED = "screen_on_and_failed"

    fun setTriggerMode(context: Context, mode: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TRIGGER_MODE, mode)
            .apply()
    }

    fun getTriggerMode(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TRIGGER_MODE, MODE_FAILED_UNLOCK_ONLY)
            ?: MODE_FAILED_UNLOCK_ONLY
    }

    fun setLastStatus(context: Context, status: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_STATUS, status)
            .apply()
    }

    fun getLastStatus(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_STATUS, "جاهز بانتظار الأحداث بدون استنزاف للبطارية")
            ?: "جاهز بانتظار الأحداث بدون استنزاف للبطارية"
    }
}
