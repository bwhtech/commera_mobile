package com.commera.mobile.push

import android.app.Notification
import android.app.NotificationManager
import android.graphics.Bitmap
import androidx.core.os.bundleOf
import com.google.firebase.messaging.RemoteMessage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class CommeraMessagingServiceTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun receive(image: String): Notification {
        val service = Robolectric.setupService(CommeraMessagingService::class.java)
        service.onMessageReceived(
            RemoteMessage(
                bundleOf(
                    "gcm.n.e" to "1",
                    "gcm.n.title" to "New order at Acme",
                    "gcm.n.body" to "Blue T-shirt",
                    "gcm.n.tag" to "ORD-1",
                    "gcm.n.image" to image,
                ),
            ),
        )
        return shadowOf(service.getSystemService(NotificationManager::class.java)).allNotifications.single()
    }

    private fun Notification.template() = extras.getString(Notification.EXTRA_TEMPLATE)

    @Test
    fun showsTheImageOfAMessage() {
        val photo = folder.newFile("photo.png")
        photo.outputStream().use {
            Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        assertEquals(Notification.BigPictureStyle::class.java.name, receive(photo.toURI().toString()).template())
    }

    @Test
    fun showsTheTextWhenTheImageFails() {
        val notification = receive(File(folder.root, "missing.png").toURI().toString())
        assertEquals(null, notification.template())
        assertEquals("New order at Acme", notification.extras.getString(Notification.EXTRA_TITLE))
    }
}
