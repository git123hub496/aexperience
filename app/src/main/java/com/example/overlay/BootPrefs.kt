package com.example.overlay

import android.content.Context

object BootPrefs {
    private const val FILE = "aexperience_boot"
    private const val KEY_ENABLED = "overlay_enabled"

    fun setOverlayEnabled(context: Context, enabled: Boolean) {
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun isOverlayEnabled(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false)
}
