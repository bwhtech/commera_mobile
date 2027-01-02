package com.commera.mobile.core

import com.commera.mobile.core.catalog.CatalogRepositoryException
import com.commera.mobile.core.catalog.DemoCatalogRepository
import com.commera.mobile.core.catalog.DemoCatalogSeed
import com.commera.mobile.core.catalog.LiveCatalogRepository
import com.commera.mobile.core.catalog.StockAdjustMode
import com.commera.mobile.core.metrics.DemoMetricsRepository
import com.commera.mobile.core.metrics.LiveMetricsRepository
import com.commera.mobile.core.metrics.MetricKind
import com.commera.mobile.core.metrics.MetricsRange
import com.commera.mobile.core.models.AdminOverviewResponse
import com.commera.mobile.core.networking.CommeraApiClient
import com.commera.mobile.core.networking.CommeraClientConfiguration
import com.commera.mobile.core.orders.AdminStateLabel
import com.commera.mobile.core.orders.DeliveryCollectionOption
import com.commera.mobile.core.orders.LiveOrdersRepository
import com.commera.mobile.core.orders.OrderDetail
import com.commera.mobile.core.orders.OrderListQuery
import com.commera.mobile.core.orders.OrderPackage
import com.commera.mobile.core.orders.OrderShipmentPick
import com.commera.mobile.core.orders.OrderTabFilter
import com.commera.mobile.core.orders.OrderWording
import com.commera.mobile.core.orders.DemoOrdersRepository
import com.commera.mobile.core.orders.OrdersRepositoryException
import com.commera.mobile.core.stores.StoreAccount
import com.commera.mobile.core.support.CommeraJson
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RepositoriesTest {
    @Test
    fun `home figures for today and the last 7 days come from the daily values`() = runTest {
        val month = DemoMetricsRepository().fetchMetrics(StoreAccount.formaHomeDemo, MetricsRange.LAST_30_DAYS)
        val days = month.metrics[0].days.map { it.value!! }

        val week = month.showing(MetricsRange.LAST_7_DAYS)
        val lastWeek = days.dropLast(7).takeLast(7).sum()
        assertEquals(days.takeLast(7).sum(), week.metrics[0].value, 0.001)
        assertEquals((week.metrics[0].value - lastWeek) / lastWeek * 100, week.metrics[0].deltaPercent!!, 0.001)
        assertEquals(7, week.metrics[0].series.size)
        assertEquals(4, week.axisLabels.size)
        assertEquals(listOf("Revenue", "Orders", "Average order", "Visits"), week.metrics.map { it.label })
        assertEquals(week.metrics[0].value / week.metrics[1].value, week.metrics[2].value, 0.001)
        assertTrue(week.metrics.all { it.series.size == 7 && it.days.size == 7 })

        assertEquals(days.last(), month.showing(MetricsRange.TODAY).metrics[0].value, 0.001)
        assertEquals(month, month.showing(MetricsRange.LAST_30_DAYS))
        val withoutDays = month.copy(metrics = month.metrics.map { it.copy(days = emptyList()) })
        assertEquals(withoutDays, withoutDays.showing(MetricsRange.TODAY))
    }

    @Test
    fun `demo metrics, orders, and catalog support full merchant mutations`() = runTest {
        val metricsRepo = DemoMetricsRepository()
        val payload = metricsRepo.fetchMetrics(StoreAccount.formaHomeDemo, MetricsRange.LAST_30_DAYS)
        assertEquals(4, payload.metrics.size)
        assertEquals(MetricKind.TOTAL_SALES, payload.metrics[0].kind)
        assertEquals(6, payload.attention.ordersToShip)

        val ordersRepo = DemoOrdersRepository()
        val unpaidPage = ordersRepo.fetchOrders(OrderListQuery(tab = OrderTabFilter.UNPAID))
        assertEquals(2, unpaidPage.orders.size)
        val firstUnpaid = unpaidPage.orders.first()
        val paid = ordersRepo.markPaid(firstUnpaid.name, amount = null, method = "Cash")
        assertTrue(paid.isPaid)
        assertEquals(OrderTabFilter.TO_SHIP, paid.tabStatus)

        // Partial multi-package shipment on #1048 (4 units across 3 lines)
        val detail1048 = ordersRepo.fetchOrder("1048")
        val firstLine = detail1048.items[0]
        val partial = ordersRepo.shipOrder(
            id = "1048",
            carrier = "UPS",
            trackingNumber = "1Z999",
            items = listOf(OrderShipmentPick(firstLine.id, 1)),
        )
        assertEquals(1, partial.packages.size)
        assertTrue(partial.canShip)
        assertEquals(OrderTabFilter.TO_SHIP, partial.tabStatus)

        val delivered = ordersRepo.markPackageDelivered(
            orderId = "1048",
            deliveryNote = partial.packages[0].deliveryNote,
            collected = DeliveryCollectionOption.NOT_COLLECTED,
        )
        assertEquals("delivered", delivered.packages[0].status)

        val catalogRepo = DemoCatalogRepository()
        assertEquals(14, catalogRepo.fetchListings().size)
        assertEquals(21, DemoCatalogSeed.makeSkus().size)
        val sku = catalogRepo.lookupSKU("8901003110")!!
        assertEquals(12, sku.stock)
        val updatedSku = catalogRepo.adjustStock(sku, StockAdjustMode.ADD, 5)
        assertEquals(17, updatedSku.stock)

        val listing = catalogRepo.fetchListings().first()
        val repriced = catalogRepo.updatePrice(listing, defaultRate = 140.0, saleRate = null)
        assertEquals(140.0, repriced.price, 0.01)
        val unpublished = catalogRepo.setPublished(repriced, false)
        assertFalse(unpublished.isPublished)
        val received = catalogRepo.receiveStock(unpublished, 3)
        assertEquals(20, received.sizes[0].stock)
    }

    @Test
    fun `live metrics repository falls back cleanly when mobile get_metrics returns 404`() = runTest {
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.contains("mobile.get_metrics") -> MockResponse().setResponseCode(404)
                    path.contains("home.get_home") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"published":true,"can_publish":true,"store_name":"Forma Live","cod_enabled":true,"preview":{"image":"/files/x.webp"},"tasks":{"products":true}}}""",
                    )
                    path.contains("orders.get_overview") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"currency":"INR","window_days":30,"stats":[{"key":"revenue","label":"Revenue","value":107100,"format":"currency","delta":40.5},{"key":"orders","label":"Orders","value":15,"format":"number","delta":66.7},{"key":"to_fulfil","label":"Orders to ship","value":19,"format":"number","delta":null},{"key":"products_live","label":"Products live","value":18,"format":"number","delta":100.0}]}}""",
                    )
                    path.contains("catalog.get_top_products") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"products":[{"name":"Dutch Oven","title":"Dutch Oven","image":"/files/oven.jpg","units":13,"revenue":63050,"stock":67}],"currency":"INR"}}""",
                    )
                    path.contains("orders.get_orders") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"orders":[],"total":38,"tab_counts":{"to_ship":19,"unpaid":2,"shipped":8,"closed":10}}}""",
                    )
                    path.contains("analytics.get_revenue_report") && path.contains("days=30") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"currency":"INR","months":[{"month":"2026-11","label":"Nov","revenue":50000,"orders":7},{"month":"2026-12","label":"Dec","revenue":79650,"orders":12}],"stats":{"revenue":{"value":129650,"previous":87601},"orders":{"value":19,"previous":9}}}}""",
                    )
                    path.contains("inventory.get_inventory") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"rows":[],"total":5,"low_stock_threshold":5}}""",
                    )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start()
        try {
            val baseUrl = server.url("").toString().trimEnd('/')
            val store = StoreAccount(
                siteOrigin = baseUrl,
                storeName = "Local",
                hostDisplay = "localhost",
                clientId = "api_token",
                currencyCode = "INR",
            )
            val repo = LiveMetricsRepository {
                CommeraApiClient(CommeraClientConfiguration(it.siteOrigin))
            }
            val payload = repo.fetchMetrics(store, MetricsRange.LAST_30_DAYS)
            assertEquals("Forma Live", payload.storeName)
            assertEquals("INR", payload.currency)
            assertEquals(19, payload.attention.ordersToShip)
            assertEquals(2, payload.attention.unpaidOrders)
            assertEquals(5, payload.attention.lowStock)
            assertEquals(79650.0, payload.salesToday)
            assertEquals("Revenue", payload.metrics[0].label)
            assertEquals(2, payload.metrics[0].series.size)
            assertEquals(listOf("Nov", "Dec"), payload.metrics[0].days.map { it.label })
            assertEquals(listOf("7", "12"), payload.metrics[1].days.map { it.formattedValue })
            assertTrue(payload.metrics[3].series.isEmpty())
            assertTrue(payload.metrics.all { it.priorSeries.isEmpty() })
            assertEquals(listOf("Nov", "Nov", "Nov", "Dec"), payload.axisLabels)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `live catalog handles UPC-A 13 digit retry, and 403 scan fallback`() = runTest {
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.contains("scan_barcode") && path.contains("0123456789012") ->
                        MockResponse().setResponseCode(200).setBody("""{"data":{}}""")
                    path.contains("scan_barcode") && path.contains("123456789012") ->
                        MockResponse().setResponseCode(200).setBody("""{"data":{"barcode":"123456789012","item_code":"SKU-1"}}""")
                    path.contains("scan_barcode") && path.contains("FALLBACK-SKU") ->
                        MockResponse().setResponseCode(403).setBody("""{"errors":[{"type":"PermissionError","message":"Denied"}]}""")
                    path.contains("inventory.get_inventory") ->
                        MockResponse().setResponseCode(200).setBody(
                            """{"data":{"rows":[{"item_code":"SKU-1","product":"Cup","product_name":"ITEM-CUP","option":"Jade","variant":"SAV-CUP-JADE","size":"One Size","stock":5,"committed":0,"is_published":true,"low_stock_level":5,"availability":"Low"},{"item_code":"FALLBACK-SKU","product":"Mug","product_name":"ITEM-MUG","option":"Standard","variant":"SAV-MUG","size":"One Size","stock":8,"committed":1,"is_published":true,"low_stock_level":5,"availability":"In stock"}],"total":2}}""",
                        )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start()
        try {
            val baseUrl = server.url("").toString().trimEnd('/')
            val client = CommeraApiClient(CommeraClientConfiguration(baseUrl))
            val repo = LiveCatalogRepository(client, "USD")

            val upcFound = repo.lookupSKU("0123456789012")
            assertNotNull(upcFound)
            assertEquals("SKU-1", upcFound!!.itemCode)

            val fallbackFound = repo.lookupSKU("FALLBACK-SKU")
            assertNotNull(fallbackFound)
            assertEquals("FALLBACK-SKU", fallbackFound!!.itemCode)
            assertNull(fallbackFound.optionLabel)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `a retry after a lost reply cannot book the same stock twice`() = withLostReplies { client, posts ->
        val repo = LiveCatalogRepository(client, "INR")
        val sku = repo.lookupSKU("SKU-1")!!

        assertTrue(runCatching { repo.adjustStock(sku, StockAdjustMode.ADD, 5) }.isFailure)
        repo.adjustStock(sku, StockAdjustMode.ADD, 5)
        repo.adjustStock(sku, StockAdjustMode.ADD, 5)

        val keys = posts.map { it.getValue("request_key") }
        assertEquals(keys[0], keys[1])
        assertNotEquals(keys[1], keys[2])
    }

    @Test
    fun `a retry after a lost reply cannot ship the same items twice`() = withLostReplies { client, posts ->
        val repo = LiveOrdersRepository(client)
        suspend fun shipOne() = repo.shipOrder("SO-1", null, null, null, listOf(OrderShipmentPick("line-1", 1)))

        assertTrue(runCatching { shipOne() }.isFailure)
        assertEquals(OrdersRepositoryException.ShipmentWentThrough, runCatching { shipOne() }.exceptionOrNull())
        assertEquals(1, posts.size)
        shipOne()
        assertEquals(2, posts.size)
    }

    @Test
    fun `lowering stock sends the new count and the count it replaces`() = withLostReplies { client, posts ->
        val repo = LiveCatalogRepository(client, "INR")
        val sku = repo.lookupSKU("SKU-1")!!

        runCatching { repo.adjustStock(sku, StockAdjustMode.SET_EXACT, 2) }
        assertEquals("""[{"item_code":"SKU-1","quantity":2,"expected_quantity":5}]""", posts.single().getValue("counts").toString())
    }

    @Test
    fun `setting an exact count stops when the stock moved`() = withLostReplies { client, posts ->
        val repo = LiveCatalogRepository(client, "INR")
        val sku = repo.lookupSKU("SKU-1")!!.copy(stock = 2)

        assertEquals(CatalogRepositoryException.StockChanged(5), runCatching { repo.adjustStock(sku, StockAdjustMode.SET_EXACT, 9) }.exceptionOrNull())
        assertTrue(posts.isEmpty())
    }

    /** A store that books the first write but loses its reply. */
    private fun withLostReplies(check: suspend (CommeraApiClient, List<JsonObject>) -> Unit) = runTest {
        val posts = mutableListOf<JsonObject>()
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                val body = when {
                    request.method == "POST" -> {
                        posts += CommeraJson.decodeObjectOrNull(request.body.readUtf8())!!
                        if (posts.size == 1) return MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)
                        """{"delivery_note":"DN-${posts.size}"}"""
                    }
                    path.contains("scan_barcode") -> """{"item_code":"SKU-1","barcode":"SKU-1"}"""
                    path.contains("get_inventory") ->
                        """{"rows":[{"item_code":"SKU-1","product":"Cup","product_name":"CUP","option":"Jade","variant":"CUP-JADE","size":"S","stock":5,"committed":0,"is_published":true,"low_stock_level":5}],"total":1}"""
                    path.contains("get_product") ->
                        """{"name":"CUP","title":"Cup","variants":[{"name":"CUP-JADE","option":"Jade","is_published":true,"sizes":[{"size":"S","item_code":"SKU-1","stock":5,"committed":0}]}]}"""
                    else -> {
                        val packages = posts.indices.joinToString { """{"id":"DN-$it","no":${it + 1},"status":"fulfilled","lines":[]}""" }
                        """{"name":"SO-1","customer":"A","currency":"INR","can_fulfil":true,"state":{"key":"to_fulfil","label":"To fulfil"},"payment_state":{"key":"paid","label":"Paid"},"items":[{"so_detail":"line-1","item_code":"SKU-1","title":"Cup","qty":3,"delivered_qty":0,"rate":1,"amount":3}],"packages":[$packages]}"""
                    }
                }
                return MockResponse().setBody("""{"data":$body}""")
            }
        }
        server.start()
        try {
            check(CommeraApiClient(CommeraClientConfiguration(server.url("").toString().trimEnd('/'))), posts)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `home shows no change and no unpaid count when the store cannot tell`() {
        val overview = CommeraJson.codec.decodeFromString<AdminOverviewResponse>(
            """{"currency":"INR","needs_attention_total":7,"stats":[{"key":"revenue","label":"Revenue","value":500,"delta":null},{"key":"orders","label":"Orders","value":2,"delta":null}]}""",
        )
        val payload = LiveMetricsRepository.composePayload(
            store = StoreAccount.formaHomeDemo,
            range = MetricsRange.LAST_30_DAYS,
            overview = overview,
            topProducts = null,
        )

        assertEquals(0, payload.attention.unpaidOrders)
        assertTrue(payload.metrics.all { it.deltaPercent == null })
        assertEquals(250.0, payload.metric(MetricKind.CONVERSION)!!.value, 0.001)
    }

    @Test
    fun `a big catalog loads every size and a missing price is never shown as zero`() = runTest {
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                val row = { n: Int -> """{"item_code":"S$n","product":"P$n","product_name":"T$n","option":"Red","variant":"V$n","size":"S","stock":1,"committed":0,"is_published":true}""" }
                return MockResponse().setBody(
                    when {
                        path.contains("get_pricing_rows") -> """{"data":{"rows":[{"name":"V1","sku":"S1","default_rate":null},{"name":"V2","sku":"S2","default_rate":90}],"total":2,"currency":"INR"}}"""
                        path.contains("page_length=2&") -> """{"data":{"rows":[${row(1)},${row(2)}],"total":2}}"""
                        else -> """{"data":{"rows":[${row(1)}],"total":2}}"""
                    },
                )
            }
        }
        server.start()
        try {
            val client = CommeraApiClient(CommeraClientConfiguration(server.url("").toString().trimEnd('/')))
            val listings = LiveCatalogRepository(client, "INR").fetchListings()
            assertEquals(listOf("No price", "₹90"), listings.map { it.priceText })
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `order package decodes held as either boolean or json object`() {
        val heldBoolJson = """{"id":"DN-1","no":1,"status":"fulfilled","held":true,"lines":[]}"""
        val heldObjJson = """{"id":"DN-2","no":2,"status":"fulfilled","held":{"reason":"Manual"},"lines":[]}"""
        val pkg1 = CommeraJson.codec.decodeFromString<OrderPackage>(heldBoolJson)
        val pkg2 = CommeraJson.codec.decodeFromString<OrderPackage>(heldObjJson)
        assertTrue(pkg1.isHeld)
        assertTrue(pkg2.isHeld)
        assertEquals("On hold", pkg2.statusLabel(OrderWording.DELIVERY))
    }

    @Test
    fun `an order owes its rounded total`() {
        fun due(totals: String) = CommeraJson.codec.decodeFromString<OrderDetail>("""{"name":"SO-1","paid_amount":500,$totals}""").amountDue
        assertEquals(1000.0, due(""""grand_total":1500.4,"payable_total":1500"""), 0.001)
        assertEquals(1000.4, due(""""grand_total":1500.4"""), 0.001)
    }

    @Test
    fun `a pickup order says where and how it is collected`() {
        val order = CommeraJson.codec.decodeFromString<OrderDetail>(
            """{"name":"SO-1","is_store_pickup":true,"is_cod":true,"payment_state":{"key":"cod","label":"Cash on delivery"},
            "pickup_store":{"title":"Bandra shop","lines":["12 Hill Road","Mumbai"]},"shipping_address":"Home",
            "order_discounts":[{"label":"SAVE10","amount":150},{"label":null,"amount":20}],"shipping_discounts":[{"label":"FREESHIP","amount":50}]}""",
        )
        assertEquals(OrderWording.PICKUP, order.wording)
        assertEquals("Pay at pickup", order.paymentLabel)
        assertEquals(listOf("Bandra shop", "12 Hill Road", "Mumbai"), order.shippingAddressLines)
        assertEquals(listOf("Discount · SAVE10", "Discount", "Shipping discount · FREESHIP"), order.discounts.map { it.title })
        assertEquals(listOf(150.0, 20.0, 50.0), order.discounts.map { it.amount })
    }

    @Test
    fun `finished orders are never filed as still to ship`() {
        for (key in listOf("partially_returned", "gift_card_sent", "gift_card_disabled", "Closed")) {
            assertEquals(OrderTabFilter.CLOSED, OrderTabFilter.resolve(key, "paid"))
        }
        assertEquals("To prepare", AdminStateLabel("to_fulfil", "To prepare").fulfilmentLabel)
        assertEquals("To ship", AdminStateLabel("to_fulfil", "To fulfil").fulfilmentLabel)
    }
}
