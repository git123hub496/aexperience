package com.example.overlay

import android.service.notification.NotificationListenerService

/**
 * Empty on purpose: being an enabled notification listener is what lets the app read
 * other apps' media sessions (see ExternalMediaMonitor).
 */
class AexperienceNotificationListener : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        AexperienceController.getInstance(applicationContext).refreshPermissions()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        AexperienceController.getInstance(applicationContext).refreshPermissions()
    }
}
