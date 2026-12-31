package com.commera.mobile.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.app.NotificationCompat
import com.commera.mobile.MainActivity
import com.commera.mobile.R
import com.commera.mobile.ui.state.AppSessionController
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import java.net.URL

class CommeraMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        AppSessionController(applicationContext).registerPhone()
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val content = message.notification ?: return
        val openApp = PendingIntent.getActivity(
            this,
            content.tag.hashCode(),
            Intent(this, MainActivity::class.java).apply {
                message.data.forEach { (key, value) -> putExtra(key, value) }
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(this, getString(R.string.orders_channel_id))
            .setSmallIcon(R.drawable.ic_commera_notification)
            .setColor(getColor(R.color.commera_launcher_bg))
            .setContentTitle(content.title)
            .setContentText(content.body)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .apply { content.imageUrl?.let(::downloadImage)?.let { showImage(it) } }
            .build()
        getSystemService(NotificationManager::class.java)
            .notify(content.tag, 0, notification)
    }

    private fun downloadImage(url: Uri): Bitmap? = runCatching {
        val connection = URL(url.toString()).openConnection().apply {
            connectTimeout = IMAGE_TIMEOUT_MS
            readTimeout = IMAGE_TIMEOUT_MS
        }
        connection.getInputStream().use(BitmapFactory::decodeStream)
    }.getOrNull()

    private fun NotificationCompat.Builder.showImage(image: Bitmap) {
        setLargeIcon(image)
        setStyle(NotificationCompat.BigPictureStyle().bigPicture(image).bigLargeIcon(null as Bitmap?))
    }

    private companion object {
        const val IMAGE_TIMEOUT_MS = 5_000
    }
}

fun Context.createOrdersChannel() {
    getSystemService(NotificationManager::class.java).createNotificationChannel(
        NotificationChannel(
            getString(R.string.orders_channel_id),
            getString(R.string.orders_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ),
    )
}
