package com.example.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Handles incoming FCM push notifications and saves refreshed device tokens
 * against the signed-in student's Firestore profile.
 */
class Mock4UMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("Mock4UFCM", "Refreshed FCM token received")
        val user = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return
        if (user.isAnonymous) return
        serviceScope.launch {
            runCatching {
                FirestoreMock4URepository(applicationContext).addFcmToken(user.uid, token)
            }.onFailure {
                Log.w("Mock4UFCM", "Failed to save refreshed token: ${it.message}")
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.notification?.title
            ?: message.data["title"]
            ?: getString(R.string.app_name)
        val body = message.notification?.body
            ?: message.data["body"]
            ?: message.data["message"]
            ?: return
        val link = message.data["link"]?.takeIf { isSafeHttpUrl(it) }
        showPushNotification(applicationContext, title, body, link)
    }

    companion object {
        const val CHANNEL_ID = "mock4u_updates"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Mock4U Updates & Daily Words",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "New mock tests, daily 10 vocab words, exam alerts and current affairs."
                }
                mgr.createNotificationChannel(channel)
            }
        }

        fun hasNotificationPermission(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        }

        fun showPushNotification(context: Context, title: String, body: String, link: String?) {
            ensureChannel(context)
            if (!hasNotificationPermission(context)) return

            val tapIntent = if (!link.isNullOrBlank() && isSafeHttpUrl(link)) {
                Intent(Intent.ACTION_VIEW, Uri.parse(link)).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
            } else {
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                (System.currentTimeMillis() and 0xFFFF).toInt(),
                tapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            runCatching {
                NotificationManagerCompat.from(context)
                    .notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), notification)
            }.onFailure {
                Log.w("Mock4UFCM", "Could not post notification: ${it.message}")
            }
        }
    }
}
