package com.yardspoul.poultryyards.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.yardspoul.poultryyards.MainActivity
import com.yardspoul.poultryyards.R
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import java.net.HttpURLConnection
import java.net.URL

/**
 * Receives pushes from FCM. A push that carries a notification payload is shown by the system
 * on its own while the app is in the background; this service draws it when the app is in the
 * foreground, and also handles data-only pushes. The token itself is read fresh each launch for
 * the tracker link, so nothing needs storing here on [onNewToken].
 *
 * When the push carries an image URL (the server's `notification.image`, mirrored into
 * `data.image`), it is shown as a big-picture notification; without one it stays a text push.
 */
class PushService : FirebaseMessagingService() {

    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title ?: message.data["title"] ?: getString(R.string.app_name)
        val body = message.notification?.body ?: message.data["body"] ?: return
        val imageUrl = message.notification?.imageUrl?.toString() ?: message.data["image"]
        showNotification(this, title, body, imageUrl)
    }

    companion object {
        private const val TAG = "PushService"

        /** Creates the default channel the notifications use. Safe to call repeatedly. */
        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val id = context.getString(R.string.default_notification_channel_id)
            if (manager.getNotificationChannel(id) != null) return
            manager.createNotificationChannel(
                NotificationChannel(id, "Notifications", NotificationManager.IMPORTANCE_HIGH),
            )
        }

        private fun showNotification(context: Context, title: String, body: String, imageUrl: String?) {
            ensureChannel(context)
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pending = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val builder = NotificationCompat.Builder(
                context,
                context.getString(R.string.default_notification_channel_id),
            )
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pending)

            // onMessageReceived runs off the main thread, so the download may happen here directly.
            val image = imageUrl?.let { loadBitmap(it) }
            if (image != null) {
                builder
                    .setLargeIcon(image)
                    .setStyle(
                        NotificationCompat.BigPictureStyle()
                            .bigPicture(image)
                            .bigLargeIcon(null as Bitmap?), // hide the thumbnail when expanded
                    )
            } else {
                builder.setStyle(NotificationCompat.BigTextStyle().bigText(body))
            }

            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            manager.notify(System.currentTimeMillis().toInt(), builder.build())
        }

        /** Downloads a push image; null (→ plain text push) when it isn't reachable. */
        private fun loadBitmap(url: String): Bitmap? = try {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
                doInput = true
            }
            try {
                connection.inputStream.use { BitmapFactory.decodeStream(it) }
            } finally {
                connection.disconnect()
            }
        } catch (e: Exception) {
            Log.w(TAG, "push image load failed: $url", e)
            null
        }
    }
}
