package com.jmail.android

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class JmailApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            // IMPORTANCE_HIGH makes new-mail notifications pop up as a heads-up
            // banner instead of landing silently in the shade. A channel's
            // importance is locked once created, so the bump only takes effect on
            // a new channel id — retire the old DEFAULT one.
            manager.deleteNotificationChannel(LEGACY_NEW_MAIL_CHANNEL)
            val channel = NotificationChannel(
                NEW_MAIL_CHANNEL,
                "New mail",
                NotificationManager.IMPORTANCE_HIGH,
            )
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val NEW_MAIL_CHANNEL = "new_mail_v2"
        private const val LEGACY_NEW_MAIL_CHANNEL = "new_mail"
    }
}
