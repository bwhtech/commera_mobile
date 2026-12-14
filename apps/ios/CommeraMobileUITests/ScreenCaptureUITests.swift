import XCTest

/// Captures screenshots of every major Commera Mobile screen in the iOS Simulator for visual
/// comparison against the HTML prototype when `TEST_RUNNER_COMMERA_CAPTURE_DIR` is set.
@MainActor
final class ScreenCaptureUITests: XCTestCase {
    override func setUpWithError() throws {
        continueAfterFailure = true
    }

    func testCaptureAllScreens() throws {
        guard let outputDir = ProcessInfo.processInfo.environment["COMMERA_CAPTURE_DIR"], !outputDir.isEmpty else {
            throw XCTSkip("Set TEST_RUNNER_COMMERA_CAPTURE_DIR to capture all Simulator screens.")
        }

        let dirURL = URL(fileURLWithPath: outputDir, isDirectory: true)
        try FileManager.default.createDirectory(at: dirURL, withIntermediateDirectories: true)

        func save(_ name: String) throws {
            Thread.sleep(forTimeInterval: 1.0)
            let data = XCUIScreen.main.screenshot().pngRepresentation
            try data.write(to: dirURL.appendingPathComponent("\(name).png"))
        }

        let app = XCUIApplication()
        app.launch()

        // Wait for Home dashboard to finish loading.
        XCTAssertTrue(app.buttons["Orders"].waitForExistence(timeout: 15), "Tab bar did not appear")
        Thread.sleep(forTimeInterval: 2.0)

        // 01. Home
        try save("01-home")

        // 11. Notifications (sheet from Home bell)
        let bell = app.buttons["Notifications"]
        if bell.waitForExistence(timeout: 5) {
            bell.tap()
            Thread.sleep(forTimeInterval: 1.5)
            try save("11-notifications")
            app.swipeDown(velocity: .fast)
            Thread.sleep(forTimeInterval: 0.8)
        }

        // 02. Orders list
        app.buttons["Orders"].tap()
        Thread.sleep(forTimeInterval: 2.0)
        try save("02-orders")

        // 03. Order detail — tap first order row (prefer a To ship order if possible so 04-ship-order opens)
        let toShipTab = app.buttons["To ship"]
        if toShipTab.waitForExistence(timeout: 4) {
            toShipTab.tap()
            Thread.sleep(forTimeInterval: 1.5)
        }

        // Tap the first order row button inside the scroll view.
        let orderRowPredicate = NSPredicate(format: "label CONTAINS '#' OR label CONTAINS 'ORD-' OR label CONTAINS 'SAL-ORD'")
        let firstOrderButton = app.scrollViews.buttons.matching(orderRowPredicate).firstMatch
        let fallbackOrderButton = app.scrollViews.buttons.element(boundBy: 0)
        let orderTarget = firstOrderButton.waitForExistence(timeout: 5) ? firstOrderButton : fallbackOrderButton
        if orderTarget.exists {
            orderTarget.tap()
            Thread.sleep(forTimeInterval: 2.0)
            try save("03-order-detail")

            // 04. Ship order — tap "Ship order" if visible
            let shipButton = app.buttons["Ship order"]
            if shipButton.waitForExistence(timeout: 4) {
                shipButton.tap()
                Thread.sleep(forTimeInterval: 1.5)
                try save("04-ship-order")
                if app.buttons["Back"].exists {
                    app.buttons["Back"].tap()
                } else if app.navigationBars.buttons.element(boundBy: 0).exists {
                    app.navigationBars.buttons.element(boundBy: 0).tap()
                }
                Thread.sleep(forTimeInterval: 0.8)
            }

            // Navigate back to Orders root
            if app.buttons["Back"].exists {
                app.buttons["Back"].tap()
            } else if app.navigationBars.buttons.element(boundBy: 0).exists {
                app.navigationBars.buttons.element(boundBy: 0).tap()
            }
            Thread.sleep(forTimeInterval: 0.8)
        }

        // 05. Products (Grid)
        app.buttons["Products"].tap()
        Thread.sleep(forTimeInterval: 2.5)
        try save("05-products-grid")

        // 06. Products (List)
        let listToggle = app.buttons["Show as list"]
        if listToggle.waitForExistence(timeout: 4) {
            listToggle.tap()
            Thread.sleep(forTimeInterval: 1.0)
            try save("06-products-list")
        }

        // 07. Products (Low stock)
        let lowStockTab = app.buttons["Low stock"]
        if lowStockTab.waitForExistence(timeout: 4) {
            lowStockTab.tap()
            Thread.sleep(forTimeInterval: 1.0)
            try save("07-products-lowstock")
        }

        // Tap Dutch Oven from Low stock (multi-colour + multi-size) to capture 08. Edit product
        let dutchOvenPredicate = NSPredicate(format: "label CONTAINS 'Dutch Oven'")
        let dutchOvenRow = app.scrollViews.buttons.matching(dutchOvenPredicate).firstMatch
        if dutchOvenRow.waitForExistence(timeout: 5) {
            dutchOvenRow.tap()
            Thread.sleep(forTimeInterval: 1.5)
            try save("08-edit-product")
            if app.buttons["Back"].exists {
                app.buttons["Back"].tap()
            } else if app.navigationBars.buttons.element(boundBy: 0).exists {
                app.navigationBars.buttons.element(boundBy: 0).tap()
            }
            Thread.sleep(forTimeInterval: 0.8)
        }

        // Switch back to All tab + grid before opening Scanner
        let allTab = app.buttons["All"]
        if allTab.waitForExistence(timeout: 4) {
            allTab.tap()
            Thread.sleep(forTimeInterval: 0.8)
        }
        let gridToggle = app.buttons["Show as grid"]
        if gridToggle.exists {
            gridToggle.tap()
            Thread.sleep(forTimeInterval: 0.6)
        }

        // 09. Scan inventory
        let scanButton = app.buttons["Scan inventory"]
        if scanButton.waitForExistence(timeout: 4) {
            scanButton.tap()
            Thread.sleep(forTimeInterval: 1.5)
            try save("09-scan-inventory")
            if app.buttons["Back"].exists {
                app.buttons["Back"].tap()
            } else if app.navigationBars.buttons.element(boundBy: 0).exists {
                app.navigationBars.buttons.element(boundBy: 0).tap()
            }
            Thread.sleep(forTimeInterval: 0.8)
        }

        // 10. Menu
        app.buttons["Menu"].tap()
        Thread.sleep(forTimeInterval: 1.5)
        try save("10-menu")
    }

    func testCaptureGroupedOrderDetailAndProducts() throws {
        guard let outputDir = ProcessInfo.processInfo.environment["COMMERA_CAPTURE_DIR"], !outputDir.isEmpty else {
            throw XCTSkip("Set TEST_RUNNER_COMMERA_CAPTURE_DIR to capture screens.")
        }

        let dirURL = URL(fileURLWithPath: outputDir, isDirectory: true)
        try FileManager.default.createDirectory(at: dirURL, withIntermediateDirectories: true)

        func save(_ name: String) throws {
            Thread.sleep(forTimeInterval: 1.0)
            let data = XCUIScreen.main.screenshot().pngRepresentation
            try data.write(to: dirURL.appendingPathComponent("\(name).png"))
        }

        let app = XCUIApplication()
        app.launch()
        XCTAssertTrue(app.buttons["Orders"].waitForExistence(timeout: 15))

        // Open Orders → tap #1018 (partly shipped!) if present to capture grouped To ship + Package 1
        app.buttons["Orders"].tap()
        Thread.sleep(forTimeInterval: 1.8)
        try save("orders-list")

        let partlyShipped = app.scrollViews.buttons.matching(NSPredicate(format: "label CONTAINS 'Partly shipped'")).firstMatch
        if partlyShipped.waitForExistence(timeout: 4) {
            partlyShipped.tap()
            Thread.sleep(forTimeInterval: 1.8)
            try save("order-detail-partly-shipped")
            if app.buttons["Back"].exists {
                app.buttons["Back"].tap()
                Thread.sleep(forTimeInterval: 0.6)
            }
        }

        let shippedTab = app.buttons["Shipped"]
        if shippedTab.waitForExistence(timeout: 4) {
            shippedTab.tap()
            Thread.sleep(forTimeInterval: 1.5)
        }

        let orderRowPredicate = NSPredicate(format: "label CONTAINS '#' OR label CONTAINS 'ORD-' OR label CONTAINS 'SAL-ORD'")
        let firstShippedOrder = app.scrollViews.buttons.matching(orderRowPredicate).firstMatch
        if firstShippedOrder.waitForExistence(timeout: 5) {
            firstShippedOrder.tap()
            Thread.sleep(forTimeInterval: 1.8)
            try save("order-detail-shipped")
            if app.buttons["Back"].exists {
                app.buttons["Back"].tap()
                Thread.sleep(forTimeInterval: 0.6)
            }
        }

        // Products grid (restored compare-at sale price + clean spacing)
        app.buttons["Products"].tap()
        Thread.sleep(forTimeInterval: 2.0)
        try save("products-grid")
    }
}
