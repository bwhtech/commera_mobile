package com.commera.mobile.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import com.commera.mobile.BuildConfig
import com.commera.mobile.MainActivity
import com.commera.mobile.R
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class CommeraMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        if (BuildConfig.DEBUG) Log.d("CommeraPush", "Device token: $token")
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val content = message.notification ?: return
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, getString(R.string.orders_channel_id))
            .setSmallIcon(R.drawable.ic_commera_bell)
            .setContentTitle(content.title)
            .setContentText(content.body)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()
        getSystemService(NotificationManager::class.java)
            .notify(message.messageId.hashCode(), notification)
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
