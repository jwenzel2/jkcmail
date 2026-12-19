package com.jmail.android

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import com.jmail.android.reminders.ReminderScheduler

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
            manager.createNotificationChannel(
                NotificationChannel(NEW_MAIL_CHANNEL, "New mail", NotificationManager.IMPORTANCE_HIGH),
            )
            manager.createNotificationChannel(
                NotificationChannel(REMINDER_CHANNEL, "Calendar reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Event reminders with Dismiss and Snooze"
                    enableVibration(true)
                    setSound(
                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                },
            )
        }
        ReminderScheduler.schedulePeriodicSync(this)
    }

    companion object {
        const val NEW_MAIL_CHANNEL = "new_mail_v2"
        const val REMINDER_CHANNEL = "calendar_reminders"
        private const val LEGACY_NEW_MAIL_CHANNEL = "new_mail"
    }
}
