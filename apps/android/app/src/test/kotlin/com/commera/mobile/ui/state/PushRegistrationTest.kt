package com.commera.mobile.ui.state

import com.commera.mobile.core.metrics.DemoMetricsRepository
import com.commera.mobile.core.push.DeviceTokenRegistration
import com.commera.mobile.core.push.NotificationPreferences
import com.commera.mobile.core.push.PushRepository
import com.commera.mobile.core.stores.InMemoryStoreAccountStore
import com.commera.mobile.core.stores.StoreAccount
import com.commera.mobile.core.stores.StoreAuthMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PushRegistrationTest {
    private val phones = mutableMapOf<String, DeviceTokenRegistration>()
    private val unreachable = mutableSetOf<String>()
    private val accountStore = InMemoryStoreAccountStore()

    private inner class FakePushRepository(private val store: StoreAccount) : PushRepository {
        override suspend fun registerDeviceToken(registration: DeviceTokenRegistration): DeviceTokenRegistration {
            check(store.siteOrigin !in unreachable)
            phones[store.siteOrigin] = registration
            return registration.copy(site = "${store.storeName}.site")
        }

        override suspend fun unregisterDeviceToken(token: String) {
            delay(1)
            if (phones[store.siteOrigin]?.token == token) phones.remove(store.siteOrigin)
        }
    }

    private fun account(name: String) = StoreAccount(
        siteOrigin = "https://$name.example",
        storeName = name,
        hostDisplay = "$name.example",
        clientId = "client",
        authMode = StoreAuthMode.API_TOKEN,
    )

    private fun makeController() = AppSessionController(
        accountStore = accountStore,
        metricsRepositoryFactory = { DemoMetricsRepository() },
        pushRepositoryFactory = { FakePushRepository(it) },
        pushToken = { "phone" },
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        accountStore.saveAccounts(listOf(account("one"), account("two"), StoreAccount.formaHomeDemo))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `registers with every signed in store and remembers its site name`() {
        makeController().registerPhone()

        assertEquals(setOf("https://one.example", "https://two.example"), phones.keys)
        assertEquals(listOf("one.site", "two.site", null), accountStore.loadAccounts().map { it.siteName })
    }

    @Test
    fun `an unreachable store does not stop the others`() {
        unreachable += "https://one.example"
        makeController().registerPhone()

        assertEquals(setOf("https://two.example"), phones.keys)
    }

    @Test
    fun `turning new orders off is sent to the store`() {
        makeController().updateNotificationPreferences(NotificationPreferences(newOrders = false))

        assertEquals(false, phones.getValue("https://one.example").preferences.newOrders)
    }

    @Test
    fun `signing out unregisters the phone from that store only`() = runTest {
        val controller = makeController()
        controller.registerPhone()
        controller.removeStore(controller.stores.first { it.storeName == "one" }).join()

        assertEquals(setOf("https://two.example"), phones.keys)
    }

    @Test
    fun `signing out finishes after the screen that started it closes`() = runTest {
        val controller = makeController()
        controller.registerPhone()
        val screen = launch(UnconfinedTestDispatcher(testScheduler)) {
            controller.removeStore(controller.stores.first { it.storeName == "one" })
        }
        screen.cancel()
        advanceUntilIdle()

        assertEquals(setOf("https://two.example"), phones.keys)
    }

    @Test
    fun `sales that arrive after signing out are dropped`() = runTest {
        val controller = AppSessionController(
            accountStore = accountStore,
            metricsRepositoryFactory = {
                accountStore.saveAccounts(emptyList())
                DemoMetricsRepository()
            },
        )
        controller.loadMetrics()

        assertNull(controller.homeMetrics)
    }

    @Test
    fun `a tapped order opens in its own store`() {
        val controller = makeController()
        controller.registerPhone()
        controller.openPush("two.site", "SO-1")

        assertEquals("two", controller.activeStore?.siteOrigin?.removeSurrounding("https://", ".example"))
        assertEquals("SO-1", controller.pushTarget?.orderId)
    }

    @Test
    fun `a tapped stock alert opens its store without an order`() {
        val controller = makeController()
        controller.registerPhone()
        controller.openPush("two.site", null)

        assertEquals("two", controller.activeStore?.storeName)
        assertNull(controller.pushTarget!!.orderId)
    }

    @Test
    fun `an order from an unknown store opens nothing`() {
        val controller = makeController()
        controller.openPush("gone.site", "SO-1")

        assertNull(controller.pushTarget)
    }
}
