package com.jmail.android.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.jmail.android.JmailApplication
import com.jmail.android.data.JmailApi
import com.jmail.android.data.SessionStore
import com.jmail.android.reminders.ReminderScheduler

class JmailMessagingService : FirebaseMessagingService() {
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onNewToken(token: String) {
        val session = SessionStore(this)
        if (session.serverUrl == null || !session.isSignedIn || !session.notificationsEnabled) return
        Thread {
            runCatching { JmailApi(session).registerDevice(session.installationId, token) }
                .onFailure { android.util.Log.e("JmailPush", "onNewToken registerDevice PUT failed", it) }
        }.start()
    }

    override fun onMessageReceived(message: RemoteMessage) {
        if (message.data["type"] == "calendar") {
            // An event or reminder changed (possibly in the web app): reschedule.
            ReminderScheduler.syncAsync(this)
            MailEvents.notifyCalendarChanged()
            return
        }
        if (message.data["type"].let { it == null || it == "mail" }) {
            // Reload an open mail list now; the server cleared its listing cache before pushing.
            MailEvents.notifyNewMail(message.data["folder"] ?: "INBOX")
        }
        if (!SessionStore(this).notificationsEnabled) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "New mail", NotificationManager.IMPORTANCE_HIGH),
            )
        }
        val data = message.data
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            // Open the announced message when the push says which one it is.
            val uid = data["uid"]?.toIntOrNull()
            val folder = data["folder"]
            if (uid != null && uid > 0 && !folder.isNullOrBlank()) {
                putExtra(EXTRA_OPEN_FOLDER, folder)
                putExtra(EXTRA_OPEN_UID, uid)
            }
        }
        val notificationId = (data["messageId"] ?: System.currentTimeMillis().toString()).hashCode()
        val contentIntent = PendingIntent.getActivity(
            this,
            notificationId,
            launchIntent ?: Intent(),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle(data["sender"] ?: "New mail")
            .setContentText(data["subject"] ?: data["preview"] ?: "")
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            // PRIORITY_HIGH + a message category drive the heads-up banner on
            // pre-O devices, where the channel importance doesn't apply.
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .build()
        manager.notify(notificationId, notification)
    }

    companion object {
        private const val CHANNEL = JmailApplication.NEW_MAIL_CHANNEL
        const val EXTRA_OPEN_FOLDER = "com.jmail.android.OPEN_FOLDER"
        const val EXTRA_OPEN_UID = "com.jmail.android.OPEN_UID"
    }
}
