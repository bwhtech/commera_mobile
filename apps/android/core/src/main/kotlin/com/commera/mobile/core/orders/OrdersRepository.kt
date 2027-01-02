package com.commera.mobile.core.orders

import com.commera.mobile.core.catalog.DemoCatalogSeed
import com.commera.mobile.core.catalog.FlatInventorySku
import com.commera.mobile.core.networking.CommeraAdminEndpoints
import com.commera.mobile.core.networking.CommeraApiClientProtocol
import com.commera.mobile.core.networking.UnconfirmedBookings
import com.commera.mobile.core.networking.post
import com.commera.mobile.core.networking.request
import com.commera.mobile.core.support.lossyNonEmptyString
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.min

interface OrdersRepository {
    suspend fun fetchOrders(query: OrderListQuery): OrderListPage
    suspend fun fetchOrder(id: String): OrderDetail
    suspend fun confirmOrder(id: String): OrderDetail
    suspend fun markPaid(id: String, amount: Double? = null, method: String): OrderDetail
    suspend fun shipOrder(
        id: String,
        carrier: String?,
        trackingNumber: String?,
        trackingUrl: String? = null,
        items: List<OrderShipmentPick>? = null,
    ): OrderDetail

    suspend fun markPackageDelivered(
        orderId: String,
        deliveryNote: String,
        collected: DeliveryCollectionOption = DeliveryCollectionOption.NOT_COLLECTED,
        amount: Double? = null,
    ): OrderDetail
}

class LiveOrdersRepository(
    private val client: CommeraApiClientProtocol,
) : OrdersRepository {

    override suspend fun fetchOrders(query: OrderListQuery): OrderListPage {
        val page = client.request<OrderListPage>(
            CommeraAdminEndpoints.orders(
                status = query.tab,
                search = query.search,
                sort = query.sort,
                start = query.start,
                pageLength = query.pageLength,
            ),
        )
        return page.copy(orders = page.orders.filter { query.payment.matches(it.isPaid) })
    }

    override suspend fun fetchOrder(id: String): OrderDetail =
        client.request(CommeraAdminEndpoints.order(id))

    override suspend fun confirmOrder(id: String): OrderDetail {
        client.post<JsonElement>(
            CommeraAdminEndpoints.confirmOrder,
            parameters = mapOf("sales_order" to JsonPrimitive(id)),
        )
        return fetchOrder(id)
    }

    override suspend fun markPaid(id: String, amount: Double?, method: String): OrderDetail {
        val resolvedAmount = amount ?: fetchOrder(id).amountDue
        if (resolvedAmount <= 0.0) {
            throw if (amount == null) OrdersRepositoryException.AlreadyPaid else OrdersRepositoryException.InvalidAmount
        }
        return UnconfirmedBookings.book("payment $id $resolvedAmount $method") { requestKey ->
            client.post<JsonElement>(
                CommeraAdminEndpoints.recordPayment,
                parameters = mapOf(
                    "sales_order" to JsonPrimitive(id),
                    "amount" to JsonPrimitive(resolvedAmount),
                    "method" to JsonPrimitive(method),
                    "request_key" to requestKey,
                ),
            )
            fetchOrder(id)
        }
    }

    override suspend fun shipOrder(
        id: String,
        carrier: String?,
        trackingNumber: String?,
        trackingUrl: String?,
        items: List<OrderShipmentPick>?,
    ): OrderDetail {
        var order = fetchOrder(id)
        unconfirmedShipments.remove(id)?.let { if (order.packages.size > it) throw OrdersRepositoryException.ShipmentWentThrough }
        if (order.needsConfirmation) {
            order = confirmOrder(id)
        }
        if (!order.canShip) {
            throw OrdersRepositoryException.NothingToShip
        }

        val fulfilParameters = linkedMapOf<String, JsonElement>(
            "sales_order" to JsonPrimitive(id),
        )
        if (items != null) {
            val validPicks = items.filter { it.quantity > 0 }
            if (validPicks.isEmpty()) throw OrdersRepositoryException.NothingToShip
            fulfilParameters["items"] = JsonArray(
                validPicks.map { pick ->
                    JsonObject(
                        mapOf(
                            "so_detail" to JsonPrimitive(pick.lineId),
                            "qty" to JsonPrimitive(pick.quantity),
                        ),
                    )
                },
            )
        }

        unconfirmedShipments[id] = order.packages.size
        val response = client.post<JsonElement>(
            CommeraAdminEndpoints.fulfilItems,
            parameters = fulfilParameters,
        )

        val trimmedTracking = trackingNumber?.trim()?.takeIf { it.isNotEmpty() }
        if (trimmedTracking != null) {
            val deliveryNote = (response as? JsonObject)?.lossyNonEmptyString("delivery_note")
                ?: throw OrdersRepositoryException.MissingDeliveryNote
            val trackingParams = linkedMapOf<String, JsonElement>(
                "sales_order" to JsonPrimitive(id),
                "delivery_note" to JsonPrimitive(deliveryNote),
                "courier" to JsonPrimitive(carrier?.trim().orEmpty()),
                "number" to JsonPrimitive(trimmedTracking),
            )
            trackingUrl?.trim()?.takeIf { it.isNotEmpty() }?.let {
                trackingParams["url"] = JsonPrimitive(it)
            }
            client.post<JsonElement>(CommeraAdminEndpoints.setPackageTracking, parameters = trackingParams)
        }

        return fetchOrder(id).also { unconfirmedShipments.remove(id) }
    }

    override suspend fun markPackageDelivered(
        orderId: String,
        deliveryNote: String,
        collected: DeliveryCollectionOption,
        amount: Double?,
    ): OrderDetail {
        val parameters = linkedMapOf<String, JsonElement>(
            "sales_order" to JsonPrimitive(orderId),
            "delivery_note" to JsonPrimitive(deliveryNote),
            "collected" to JsonPrimitive(collected.wireValue),
        )
        if (collected.recordsPayment && amount != null) {
            if (amount <= 0.0) throw OrdersRepositoryException.InvalidAmount
            parameters["amount"] = JsonPrimitive(amount)
        }
        return UnconfirmedBookings.book("delivery $deliveryNote $collected $amount") { requestKey ->
            client.post<JsonElement>(CommeraAdminEndpoints.markPackageDelivered, parameters = parameters + ("request_key" to requestKey))
            fetchOrder(orderId)
        }
    }

    private companion object {
        /** Packages an order had before a shipment whose reply has not arrived. */
        val unconfirmedShipments = ConcurrentHashMap<String, Int>()
    }
}

private data class DemoOrderRecord(
    val number: Int,
    val customerName: String,
    val placedDate: LocalDateTime,
    val timeLabel: String,
    val dayGroupLabel: String,
    var lines: List<OrderLineItem>,
    val addressLines: List<String>,
    val email: String,
    var status: OrderTabFilter,
    var paidAmount: Double,
    val packages: MutableList<OrderPackage>,
) {
    val name: String get() = number.toString()
    val total: Double get() = lines.sumOf { it.amount }
    val itemCount: Int get() = lines.sumOf { it.quantity }
    val isPaid: Boolean get() = paidAmount >= total - 0.01

    val stateKey: String
        get() = when (status) {
            OrderTabFilter.ALL, OrderTabFilter.TO_SHIP ->
                if (lines.any { it.deliveredQuantity > 0 }) "partly_fulfilled" else "to_fulfil"
            OrderTabFilter.UNPAID -> "awaiting_payment"
            OrderTabFilter.SHIPPED -> "shipped"
            OrderTabFilter.CLOSED -> "delivered"
        }

    val fulfilmentLabel: String
        get() = when (status) {
            OrderTabFilter.ALL, OrderTabFilter.TO_SHIP ->
                if (lines.any { it.deliveredQuantity > 0 }) "Partly shipped" else "To ship"
            OrderTabFilter.UNPAID -> "Awaiting payment"
            OrderTabFilter.SHIPPED -> "Shipped"
            OrderTabFilter.CLOSED -> "Delivered"
        }

    val itemSummary: String
        get() = lines.joinToString(" ") { "${it.title} ${it.variantLabel.orEmpty()}" }

    val searchableText: String
        get() = "#$number $name $customerName $itemSummary"
}

class DemoOrdersRepository(
    referenceDate: LocalDate = LocalDate.now(),
) : OrdersRepository {
    private val mutex = Mutex()
    private val currency = DemoCatalogSeed.CURRENCY
    private val records = makeSeed(referenceDate).toMutableList()

    override suspend fun fetchOrders(query: OrderListQuery): OrderListPage = mutex.withLock {
        val searchTrimmed = query.search.trim()
        val searched = records.filter { record ->
            query.payment.matches(record.isPaid) &&
                (searchTrimmed.isEmpty() || record.searchableText.contains(searchTrimmed, ignoreCase = true))
        }

        val tabCounts = buildMap {
            for (tab in OrderTabFilter.entries) {
                val key = tab.apiValue ?: continue
                put(key, searched.count { it.status == tab })
            }
        }

        val matching = searched.filter { query.tab.matches(it.status) }.let { list ->
            when (query.sort) {
                OrderSortOption.NEWEST -> list.sortedByDescending { it.placedDate }
                OrderSortOption.OLDEST -> list.sortedBy { it.placedDate }
                OrderSortOption.HIGHEST_TOTAL -> list.sortedByDescending { it.total }
            }
        }

        val page = matching.drop(max(0, query.start)).take(max(0, query.pageLength))
        OrderListPage(
            orders = page.map { makeListItem(it) },
            total = matching.size,
            tabCounts = tabCounts,
        )
    }

    override suspend fun fetchOrder(id: String): OrderDetail = mutex.withLock {
        makeDetail(records[recordIndex(id)])
    }

    override suspend fun confirmOrder(id: String): OrderDetail = mutex.withLock {
        makeDetail(records[recordIndex(id)])
    }

    override suspend fun markPaid(id: String, amount: Double?, method: String): OrderDetail = mutex.withLock {
        val record = records[recordIndex(id)]
        if (record.status != OrderTabFilter.UNPAID) throw OrdersRepositoryException.AlreadyPaid
        val due = record.total - record.paidAmount
        val paid = amount ?: due
        if (paid <= 0.0) throw OrdersRepositoryException.InvalidAmount

        record.paidAmount = min(record.total, record.paidAmount + paid)
        if (record.paidAmount >= record.total - 0.01) {
            record.status = OrderTabFilter.TO_SHIP
        }
        makeDetail(record)
    }

    override suspend fun shipOrder(
        id: String,
        carrier: String?,
        trackingNumber: String?,
        trackingUrl: String?,
        items: List<OrderShipmentPick>?,
    ): OrderDetail = mutex.withLock {
        val record = records[recordIndex(id)]
        if (record.status != OrderTabFilter.TO_SHIP) throw OrdersRepositoryException.NothingToShip

        val picksByLine: Map<String, Int> = if (items != null) {
            val validPicks = items.filter { it.quantity > 0 }
            if (validPicks.isEmpty()) throw OrdersRepositoryException.NothingToShip
            validPicks.groupingBy { it.lineId }.fold(0) { acc, pick -> acc + pick.quantity }
        } else {
            record.lines.associate { it.id to it.remainingQuantity }
        }

        val updatedLines = mutableListOf<OrderLineItem>()
        val packageLines = mutableListOf<OrderPackageLine>()
        var shippedAny = false
        val nextPkgNo = record.packages.size + 1

        for (line in record.lines) {
            val remaining = line.remainingQuantity
            val picked = min(remaining, picksByLine[line.id] ?: 0)
            if (picked > 0) {
                shippedAny = true
                packageLines.add(
                    OrderPackageLine(
                        id = "${line.id}-pkg-$nextPkgNo",
                        soDetail = line.id,
                        itemCode = line.itemCode,
                        quantity = picked,
                        rate = line.rate,
                        amount = line.rate * picked,
                    ),
                )
            }
            updatedLines.add(line.copy(deliveredQuantity = line.deliveredQuantity + picked))
        }
        if (!shippedAny) throw OrdersRepositoryException.NothingToShip

        record.lines = updatedLines
        val trimmedCarrier = carrier?.trim()?.takeIf { it.isNotEmpty() } ?: "UPS"
        val trimmedTracking = trackingNumber?.trim()?.takeIf { it.isNotEmpty() }
        record.packages.add(
            OrderPackage(
                deliveryNote = "DN-${record.number}-$nextPkgNo",
                packageNumber = nextPkgNo,
                status = "fulfilled",
                lines = packageLines,
                courier = trimmedCarrier,
                trackingNumber = trimmedTracking,
                trackingUrl = trackingUrl,
                fulfilledAt = LocalDateTime.now(),
            ),
        )
        val hasRemaining = updatedLines.any { it.deliveredQuantity < it.quantity }
        record.status = if (hasRemaining) OrderTabFilter.TO_SHIP else OrderTabFilter.SHIPPED
        makeDetail(record)
    }

    override suspend fun markPackageDelivered(
        orderId: String,
        deliveryNote: String,
        collected: DeliveryCollectionOption,
        amount: Double?,
    ): OrderDetail = mutex.withLock {
        val record = records[recordIndex(orderId)]
        val pkgIndex = record.packages.indexOfFirst { it.deliveryNote == deliveryNote }
        if (pkgIndex < 0) throw OrdersRepositoryException.MissingDeliveryNote

        val existing = record.packages[pkgIndex]
        record.packages[pkgIndex] = existing.copy(
            status = "delivered",
            isHeld = false,
            deliveredAt = LocalDateTime.now(),
        )

        if (collected.recordsPayment) {
            val due = max(0.0, record.total - record.paidAmount)
            val applied = amount ?: due
            if (applied <= 0.0) throw OrdersRepositoryException.InvalidAmount
            record.paidAmount = min(record.total, record.paidAmount + applied)
        }

        val hasRemaining = record.lines.any { it.deliveredQuantity < it.quantity }
        val allDelivered = record.packages.isNotEmpty() && record.packages.all { it.status == "delivered" }
        if (!hasRemaining && allDelivered) {
            record.status = OrderTabFilter.CLOSED
        }
        makeDetail(record)
    }

    private fun recordIndex(id: String): Int {
        val normalized = id.removePrefix("#")
        val index = records.indexOfFirst { it.name == normalized }
        if (index < 0) throw OrdersRepositoryException.OrderNotFound(id)
        return index
    }

    private fun makeListItem(record: DemoOrderRecord) = OrderListItem(
        name = record.name,
        displayNumber = "#${record.number}",
        customerName = record.customerName,
        placedDate = record.placedDate,
        dayGroupLabel = record.dayGroupLabel,
        timeLabel = record.timeLabel,
        grandTotal = record.total,
        currency = currency,
        itemCount = record.itemCount,
        isPaid = record.isPaid,
        paymentLabel = if (record.isPaid) "Paid" else "Unpaid",
        fulfilmentStateKey = record.stateKey,
        fulfilmentLabel = record.fulfilmentLabel,
        tabStatus = record.status,
        paymentMethod = "Card",
        carrier = record.packages.lastOrNull()?.courier,
        trackingNumber = record.packages.lastOrNull()?.trackingNumber,
        itemSummary = record.lines.firstOrNull()?.title?.let { if (record.lines.size > 1) "$it + ${record.lines.size - 1} more" else it },
        imagePath = record.lines.firstOrNull()?.imagePath,
        deliveryNotes = record.packages.map { it.deliveryNote },
    )

    private fun makeDetail(record: DemoOrderRecord) = OrderDetail(
        name = record.name,
        displayNumber = "#${record.number}",
        customerName = record.customerName,
        email = record.email,
        placedDate = record.placedDate,
        placedDateLabel = "${record.dayGroupLabel}, ${record.timeLabel}",
        grandTotal = record.total,
        paidAmount = record.paidAmount,
        currency = currency,
        isPaid = record.isPaid,
        paymentLabel = if (record.isPaid) "Paid" else "Unpaid",
        fulfilmentStateKey = record.stateKey,
        fulfilmentLabel = record.fulfilmentLabel,
        tabStatus = record.status,
        shippingAddressLines = record.addressLines,
        items = record.lines,
        packages = record.packages.toList(),
        canMarkPaid = record.status == OrderTabFilter.UNPAID,
        canShip = record.status == OrderTabFilter.TO_SHIP,
    )

    companion object {
        private data class SeedRow(
            val customer: String,
            val hour: Int,
            val minute: Int,
            val status: OrderTabFilter,
            val skuIndices: List<Int>,
        )

        private fun makeSeed(referenceDate: LocalDate): List<DemoOrderRecord> {
            val seed = listOf(
                SeedRow("Olivia Bennett", 9, 38, OrderTabFilter.TO_SHIP, listOf(0, 5, 9, 9)),
                SeedRow("Noah Williams", 9, 21, OrderTabFilter.TO_SHIP, listOf(5)),
                SeedRow("Amelia Chen", 8, 57, OrderTabFilter.SHIPPED, listOf(13, 7)),
                SeedRow("James Wilson", 8, 34, OrderTabFilter.UNPAID, listOf(15, 17)),
                SeedRow("Sofia Patel", 7, 56, OrderTabFilter.TO_SHIP, listOf(1, 1)),
                SeedRow("Lucas Martin", 7, 12, OrderTabFilter.SHIPPED, listOf(11)),
                SeedRow("Maya Davis", 18, 45, OrderTabFilter.UNPAID, listOf(16, 16)),
                SeedRow("Ethan Brooks", 17, 10, OrderTabFilter.TO_SHIP, listOf(12, 12)),
                SeedRow("Ava Johnson", 16, 35, OrderTabFilter.TO_SHIP, listOf(3, 9)),
                SeedRow("Isaac Garcia", 13, 15, OrderTabFilter.CLOSED, listOf(7)),
                SeedRow("Hana Kim", 11, 32, OrderTabFilter.TO_SHIP, listOf(0)),
                SeedRow("Leah Scott", 10, 9, OrderTabFilter.CLOSED, listOf(14)),
                SeedRow("Priya Nair", 9, 50, OrderTabFilter.SHIPPED, listOf(5, 11)),
                SeedRow("Daniel Kim", 9, 24, OrderTabFilter.SHIPPED, listOf(0)),
                SeedRow("Grace Turner", 8, 41, OrderTabFilter.SHIPPED, listOf(7, 7)),
                SeedRow("Omar Haddad", 8, 5, OrderTabFilter.SHIPPED, listOf(13)),
            )

            val skus = DemoCatalogSeed.makeSkus()
            val yesterday = referenceDate.minusDays(1)

            return seed.mapIndexed { index, entry ->
                val number = 1048 - index
                val day = if (index < 6) referenceDate else yesterday
                val placedDate = day.atTime(entry.hour, entry.minute, 0)
                val lines = makeLines(number, entry.skuIndices, skus)
                val total = lines.sumOf { it.amount }
                val emailSlug = entry.customer.lowercase().split(" ").joinToString(".")
                val shipped = entry.status == OrderTabFilter.SHIPPED || entry.status == OrderTabFilter.CLOSED
                val deliveredLines = if (shipped) {
                    lines.map { it.copy(deliveredQuantity = it.quantity) }
                } else {
                    lines
                }
                val packages = if (shipped) {
                    mutableListOf(
                        OrderPackage(
                            deliveryNote = "DN-$number-1",
                            packageNumber = 1,
                            status = if (entry.status == OrderTabFilter.CLOSED) "delivered" else "fulfilled",
                            lines = lines.map {
                                OrderPackageLine(
                                    id = "${it.id}-pkg-1",
                                    soDetail = it.id,
                                    itemCode = it.itemCode,
                                    quantity = it.quantity,
                                    rate = it.rate,
                                    amount = it.amount,
                                )
                            },
                            courier = "UPS",
                            fulfilledAt = placedDate.plusHours(2),
                            deliveredAt = if (entry.status == OrderTabFilter.CLOSED) placedDate.plusDays(1) else null,
                        ),
                    )
                } else {
                    mutableListOf()
                }

                DemoOrderRecord(
                    number = number,
                    customerName = entry.customer,
                    placedDate = placedDate,
                    timeLabel = makeTimeLabel(entry.hour, entry.minute),
                    dayGroupLabel = if (index < 6) "Today" else "Yesterday",
                    lines = deliveredLines,
                    addressLines = listOf(
                        entry.customer,
                        "${132 + index * 23} NW Everett St, Apt ${index + 2}B",
                        "Portland, OR 97209",
                        "United States",
                    ),
                    email = "$emailSlug@example.com",
                    status = entry.status,
                    paidAmount = if (entry.status == OrderTabFilter.UNPAID) 0.0 else total,
                    packages = packages,
                )
            }
        }

        private fun makeLines(number: Int, skuIndices: List<Int>, skus: List<FlatInventorySku>): List<OrderLineItem> {
            val uniqueIndices = skuIndices.distinct()
            return uniqueIndices.mapNotNull { idx ->
                val sku = skus.getOrNull(idx) ?: return@mapNotNull null
                val quantity = skuIndices.count { it == idx }
                val rate = sku.saleRate ?: 0.0
                val variantParts = listOfNotNull(sku.optionLabel, sku.sizeLabel)
                OrderLineItem(
                    id = "$number-${sku.itemCode}",
                    itemCode = sku.itemCode,
                    title = sku.productTitle,
                    variantLabel = variantParts.takeIf { it.isNotEmpty() }?.joinToString(" · "),
                    imagePath = sku.imagePath,
                    swatchHex = sku.swatchHex,
                    quantity = quantity,
                    rate = rate,
                    amount = rate * quantity,
                )
            }
        }

        private fun makeTimeLabel(hour: Int, minute: Int): String {
            val displayHour = if (hour % 12 == 0) 12 else hour % 12
            val paddedMinute = minute.toString().padStart(2, '0')
            val period = if (hour < 12) "AM" else "PM"
            return "$displayHour:$paddedMinute $period"
        }
    }
}
