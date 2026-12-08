package com.example.overlay

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.ContextCompat

/** Brings the notch back after a reboot or app update, if the user had it turned on. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        if (!BootPrefs.isOverlayEnabled(context)) return
        if (!Settings.canDrawOverlays(context)) return
        val start = Intent(context, NotchOverlayService::class.java).apply {
            this.action = NotchOverlayService.ACTION_START
        }
        runCatching { ContextCompat.startForegroundService(context, start) }
    }
}
