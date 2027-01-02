import Foundation

/// Actor-backed in-memory orders store reproducing the Original prototype's 12 orders (#1048–#1037).
/// Marking paid and shipping mutate state immediately so every screen sees the change.
public actor DemoOrdersRepository: OrdersRepositoryProtocol {
    private var records: [DemoOrderRecord]
    private let currency: String

    public init(referenceDate: Date = .now, calendar: Calendar = .current) {
        self.currency = DemoCatalogSeed.currency
        self.records = Self.makeSeed(referenceDate: referenceDate, calendar: calendar)
    }

    public func fetchOrders(_ query: OrderListQuery) async throws -> OrderListPage {
        let searched = records.filter { record in
            query.payment.matches(isPaid: record.isPaid)
                && (query.search.trimmingCharacters(in: .whitespaces).isEmpty
                    || record.searchableText.localizedStandardContains(query.search.trimmingCharacters(in: .whitespaces)))
        }

        var tabCounts: [String: Int] = [:]
        for tab in OrderTabFilter.allCases {
            guard let key = tab.apiValue else { continue }
            tabCounts[key] = searched.count { $0.status == tab }
        }

        var matching = searched.filter { query.tab.matches($0.status) }
        switch query.sort {
        case .newest:
            matching.sort { $0.placedDate > $1.placedDate }
        case .oldest:
            matching.sort { $0.placedDate < $1.placedDate }
        case .highestTotal:
            matching = matching.enumerated()
                .sorted { lhs, rhs in
                    lhs.element.total == rhs.element.total ? lhs.offset < rhs.offset : lhs.element.total > rhs.element.total
                }
                .map(\.element)
        }

        let page = matching.dropFirst(max(0, query.start)).prefix(max(0, query.pageLength))
        return OrderListPage(
            orders: page.map(makeListItem),
            total: matching.count,
            tabCounts: tabCounts
        )
    }

    public func fetchOrder(id: String) async throws -> OrderDetail {
        makeDetail(try record(id: id))
    }

    public func confirmOrder(id: String) async throws -> OrderDetail {
        makeDetail(try record(id: id))
    }

    public func markPaid(id: String, amount: Double?, method: String) async throws -> OrderDetail {
        let index = try recordIndex(id: id)
        guard records[index].status == .unpaid else {
            throw OrdersRepositoryError.alreadyPaid
        }
        let due = records[index].total - records[index].paidAmount
        let paid = amount ?? due
        guard paid > 0 else { throw OrdersRepositoryError.invalidAmount }

        records[index].paidAmount = min(records[index].total, records[index].paidAmount + paid)
        if records[index].paidAmount >= records[index].total - 0.01 {
            records[index].status = .toShip
        }
        return makeDetail(records[index])
    }

    public func shipOrder(
        id: String,
        carrier: String?,
        trackingNumber: String?,
        trackingURL: String?,
        items: [OrderShipmentPick]? = nil
    ) async throws -> OrderDetail {
        let index = try recordIndex(id: id)
        guard records[index].status == .toShip else {
            throw OrdersRepositoryError.nothingToShip
        }

        let picksByLine: [String: Int]
        if let items {
            let validPicks = items.filter { $0.quantity > 0 }
            guard !validPicks.isEmpty else {
                throw OrdersRepositoryError.nothingToShip
            }
            picksByLine = Dictionary(validPicks.map { ($0.lineID, $0.quantity) }, uniquingKeysWith: +)
        } else {
            picksByLine = Dictionary(
                uniqueKeysWithValues: records[index].lines.map { line in
                    (line.id, max(0, line.quantity - line.deliveredQuantity))
                }
            )
        }

        var updatedLines: [OrderLineItem] = []
        var packageLines: [OrderPackageLine] = []
        var shippedAny = false
        for line in records[index].lines {
            let remaining = max(0, line.quantity - line.deliveredQuantity)
            let picked = min(remaining, picksByLine[line.id] ?? 0)
            if picked > 0 {
                shippedAny = true
                packageLines.append(
                    OrderPackageLine(
                        id: "\(line.id)-pkg-\(records[index].packages.count + 1)",
                        soDetail: line.id,
                        itemCode: line.itemCode,
                        quantity: picked,
                        rate: line.rate,
                        amount: line.rate * Double(picked)
                    )
                )
            }
            updatedLines.append(
                OrderLineItem(
                    id: line.id,
                    itemCode: line.itemCode,
                    title: line.title,
                    variantLabel: line.variantLabel,
                    imagePath: line.imagePath,
                    swatchHex: line.swatchHex,
                    quantity: line.quantity,
                    deliveredQuantity: line.deliveredQuantity + picked,
                    rate: line.rate,
                    amount: line.amount
                )
            )
        }
        guard shippedAny else {
            throw OrdersRepositoryError.nothingToShip
        }

        records[index].lines = updatedLines
        let trimmedCarrier = carrier?.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimmedTracking = trackingNumber?.trimmingCharacters(in: .whitespacesAndNewlines)
        let packageNumber = records[index].packages.count + 1
        records[index].packages.append(
            OrderPackage(
                deliveryNote: "DN-\(records[index].number)-\(packageNumber)",
                packageNumber: packageNumber,
                status: "fulfilled",
                lines: packageLines,
                courier: trimmedCarrier?.isEmpty == false ? trimmedCarrier : "UPS",
                trackingNumber: trimmedTracking?.isEmpty == false ? trimmedTracking : nil,
                trackingURL: trackingURL,
                fulfilledAt: Date()
            )
        )
        let hasRemainingItems = updatedLines.contains { $0.deliveredQuantity < $0.quantity }
        records[index].status = hasRemainingItems ? .toShip : .shipped
        return makeDetail(records[index])
    }

    public func markPackageDelivered(
        orderID: String,
        deliveryNote: String,
        collected: DeliveryCollectionOption = .notCollected,
        amount: Double? = nil
    ) async throws -> OrderDetail {
        let index = try recordIndex(id: orderID)
        guard let pkgIndex = records[index].packages.firstIndex(where: { $0.deliveryNote == deliveryNote }) else {
            throw OrdersRepositoryError.missingDeliveryNote
        }

        let existing = records[index].packages[pkgIndex]
        records[index].packages[pkgIndex] = OrderPackage(
            deliveryNote: existing.deliveryNote,
            packageNumber: existing.packageNumber,
            status: "delivered",
            isHeld: false,
            lines: existing.lines,
            courier: existing.courier,
            trackingNumber: existing.trackingNumber,
            trackingURL: existing.trackingURL,
            fulfilledAt: existing.fulfilledAt,
            deliveredAt: Date()
        )

        if collected.recordsPayment {
            let due = max(0, records[index].total - records[index].paidAmount)
            let applied = amount ?? due
            guard applied > 0 else { throw OrdersRepositoryError.invalidAmount }
            records[index].paidAmount = min(records[index].total, records[index].paidAmount + applied)
        }

        let hasRemainingItems = records[index].lines.contains { $0.deliveredQuantity < $0.quantity }
        let allPackagesDelivered = !records[index].packages.isEmpty
            && records[index].packages.allSatisfy { $0.status == "delivered" }
        if !hasRemainingItems && allPackagesDelivered {
            records[index].status = .closed
        }
        return makeDetail(records[index])
    }

    // MARK: Mapping

    private func makeListItem(_ record: DemoOrderRecord) -> OrderListItem {
        OrderListItem(
            name: record.name,
            displayNumber: "#\(record.number)",
            customerName: record.customerName,
            placedDate: record.placedDate,
            dayGroupLabel: record.dayGroupLabel,
            timeLabel: record.timeLabel,
            grandTotal: record.total,
            currency: currency,
            itemCount: record.itemCount,
            isPaid: record.isPaid,
            paymentLabel: record.isPaid ? "Paid" : "Unpaid",
            fulfilmentStateKey: record.stateKey,
            fulfilmentLabel: record.fulfilmentLabel,
            tabStatus: record.status,
            paymentMethod: "Card",
            carrier: record.packages.last?.courier,
            trackingNumber: record.packages.last?.trackingNumber,
            itemSummary: record.itemSummary,
            imagePath: record.lines.first?.imagePath,
            swatchHex: record.lines.first?.swatchHex,
            deliveryNotes: record.packages.map(\.deliveryNote)
        )
    }

    private func makeDetail(_ record: DemoOrderRecord) -> OrderDetail {
        OrderDetail(
            name: record.name,
            displayNumber: "#\(record.number)",
            customerName: record.customerName,
            email: record.email,
            placedDate: record.placedDate,
            placedDateLabel: "\(record.dayGroupLabel), \(record.timeLabel)",
            grandTotal: record.total,
            paidAmount: record.paidAmount,
            currency: currency,
            isPaid: record.isPaid,
            paymentLabel: record.isPaid ? "Paid" : "Unpaid",
            fulfilmentStateKey: record.stateKey,
            fulfilmentLabel: record.fulfilmentLabel,
            tabStatus: record.status,
            shippingAddressLines: record.addressLines,
            items: record.lines,
            packages: record.packages,
            canMarkPaid: record.status == .unpaid,
            canShip: record.status == .toShip
        )
    }

    private func recordIndex(id: String) throws -> Int {
        let normalized = id.hasPrefix("#") ? String(id.dropFirst()) : id
        guard let index = records.firstIndex(where: { $0.name == normalized }) else {
            throw OrdersRepositoryError.orderNotFound(id)
        }
        return index
    }

    private func record(id: String) throws -> DemoOrderRecord {
        records[try recordIndex(id: id)]
    }

    // MARK: Seed

    /// Prototype `orderSeed`: customer, time, status and SKU indices into `DemoCatalogSeed.makeSKUs()`.
    private static func makeSeed(referenceDate: Date, calendar: Calendar) -> [DemoOrderRecord] {
        let seed: [(String, Int, Int, OrderTabFilter, [Int])] = [
            ("Olivia Bennett", 9, 38, .toShip, [0, 5, 9, 9]),
            ("Noah Williams", 9, 21, .toShip, [5]),
            ("Amelia Chen", 8, 57, .shipped, [13, 7]),
            ("James Wilson", 8, 34, .unpaid, [15, 17]),
            ("Sofia Patel", 7, 56, .toShip, [1, 1]),
            ("Lucas Martin", 7, 12, .shipped, [11]),
            ("Maya Davis", 18, 45, .unpaid, [16, 16]),
            ("Ethan Brooks", 17, 10, .toShip, [12, 12]),
            ("Ava Johnson", 16, 35, .toShip, [3, 9]),
            ("Isaac Garcia", 13, 15, .closed, [7]),
            ("Hana Kim", 11, 32, .toShip, [0]),
            ("Leah Scott", 10, 9, .closed, [14]),
            ("Priya Nair", 9, 50, .shipped, [5, 11]),
            ("Daniel Kim", 9, 24, .shipped, [0]),
            ("Grace Turner", 8, 41, .shipped, [7, 7]),
            ("Omar Haddad", 8, 5, .shipped, [13])
        ]
        let skus = DemoCatalogSeed.makeSKUs()
        let today = calendar.startOfDay(for: referenceDate)
        let yesterday = calendar.date(byAdding: .day, value: -1, to: today) ?? today

        return seed.enumerated().map { index, entry in
            let (customer, hour, minute, status, skuIndices) = entry
            let number = 1048 - index
            let day = index < 6 ? today : yesterday
            let placedDate = calendar.date(bySettingHour: hour, minute: minute, second: 0, of: day) ?? day
            let shipped = status == .shipped || status == .closed
            let lines = makeLines(number: number, skuIndices: skuIndices, skus: skus, isDelivered: shipped)
            let total = lines.reduce(0) { $0 + $1.amount }
            let nameParts = customer.lowercased().split(separator: " ")

            return DemoOrderRecord(
                number: number,
                customerName: customer,
                placedDate: placedDate,
                timeLabel: makeTimeLabel(hour: hour, minute: minute),
                dayGroupLabel: index < 6 ? "Today" : "Yesterday",
                lines: lines,
                addressLines: [
                    customer,
                    "\(132 + index * 23) NW Everett St, Apt \(index + 2)B",
                    "Portland, OR 97209",
                    "United States"
                ],
                email: "\(nameParts.joined(separator: "."))@example.com",
                status: status,
                paidAmount: status == .unpaid ? 0 : total,
                packages: shipped
                    ? [OrderPackage(
                        deliveryNote: "DN-\(number)-1",
                        packageNumber: 1,
                        status: status == .closed ? "delivered" : "fulfilled",
                        courier: "UPS"
                    )]
                    : []
            )
        }
    }

    private static func makeLines(number: Int, skuIndices: [Int], skus: [FlatInventorySKU], isDelivered: Bool) -> [OrderLineItem] {
        var order: [Int] = []
        for index in skuIndices where !order.contains(index) {
            order.append(index)
        }
        return order.compactMap { skuIndex -> OrderLineItem? in
            guard skus.indices.contains(skuIndex) else { return nil }
            let sku = skus[skuIndex]
            let quantity = skuIndices.count { $0 == skuIndex }
            let rate = sku.saleRate ?? 0
            let variantParts = [sku.optionLabel, sku.sizeLabel].compactMap { $0 }
            return OrderLineItem(
                id: "\(number)-\(sku.itemCode)",
                itemCode: sku.itemCode,
                title: sku.productTitle,
                variantLabel: variantParts.isEmpty ? nil : variantParts.joined(separator: " · "),
                imagePath: sku.imagePath,
                swatchHex: sku.swatchHex,
                quantity: quantity,
                deliveredQuantity: isDelivered ? quantity : 0,
                rate: rate,
                amount: rate * Double(quantity)
            )
        }
    }

    private static func makeTimeLabel(hour: Int, minute: Int) -> String {
        let displayHour = hour % 12 == 0 ? 12 : hour % 12
        let paddedMinute = minute < 10 ? "0\(minute)" : "\(minute)"
        return "\(displayHour):\(paddedMinute) \(hour < 12 ? "AM" : "PM")"
    }
}
