import XCTest

/// Captures every major screen of the demo store when `TEST_RUNNER_COMMERA_CAPTURE_DIR` is set.
@MainActor
final class ScreenCaptureUITests: XCTestCase {
    private let app = XCUIApplication()

    func testCaptureAllScreens() throws {
        guard let path = ProcessInfo.processInfo.environment["COMMERA_CAPTURE_DIR"], !path.isEmpty else {
            throw XCTSkip("Set TEST_RUNNER_COMMERA_CAPTURE_DIR to capture all Simulator screens.")
        }
        let folder = URL(fileURLWithPath: path, isDirectory: true)
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)

        func save(_ name: String) throws {
            Thread.sleep(forTimeInterval: 1.5)
            try XCUIScreen.main.screenshot().pngRepresentation.write(to: folder.appendingPathComponent("\(name).png"))
        }

        app.launchArguments = ["-demoStore"]
        app.launch()
        XCTAssertTrue(app.staticTexts["Needs attention"].waitForExistence(timeout: 20))
        try save("01-home")
        app.swipeUp()
        try save("02-home-end")

        tap("Notifications")
        try save("03-notifications")
        tap("Close")
        tap("Search store")
        try save("04-search-store")
        goBack()
        goBack()

        tap("Orders")
        try save("05-orders")
        tap("Sort and filter orders")
        try save("06-order-filters")
        tap("Dismiss")
        tap("To ship")
        orderRow.tap()
        try save("07-order-detail")
        app.swipeUp()
        try save("08-order-detail-end")
        tap("Ship order")
        try save("09-ship-order")
        app.swipeUp()
        try save("10-ship-order-end")
        goBack()
        goBack()
        tap("Unpaid")
        orderRow.tap()
        tap("Mark as paid")
        try save("11-mark-as-paid")
        tap("Dismiss")
        goBack()
        tap("Shipped")
        orderRow.tap()
        try save("12-shipped-order")
        goBack()

        tap("Products")
        try save("13-products-grid")
        app.buttons.matching(NSPredicate(format: "label CONTAINS 'Dome Pendant'")).firstMatch.tap()
        try save("22-edit-from-photo")
        tap("Back")
        tap("Show as list")
        try save("14-products-list")
        tap("Show as grid")
        tap("Low stock")
        try save("15-low-stock")
        app.buttons.matching(NSPredicate(format: "label CONTAINS 'Dome Pendant'")).firstMatch.tap()
        try save("16-edit-product")
        app.swipeUp()
        try save("17-edit-product-end")
        tap("Back")
        tap("Scan inventory")
        try save("18-scan-inventory")
        goBack()

        tap("Menu")
        try save("19-menu")
        app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Appearance'")).firstMatch.tap()
        try save("19-menu-appearance")
        app.buttons["System"].tap()
        app.swipeUp()
        try save("20-menu-end")
        tap("Notification settings")
        try save("21-notification-settings")
        goBack()
        tap("Sign out")
        try save("23-sign-out")
        app.buttons.matching(identifier: "Sign out").allElementsBoundByIndex.last?.tap()
        XCTAssertTrue(app.buttons["Try demo store"].waitForExistence(timeout: 6))
        try save("24-sign-in")
        tap("Try demo store")
        tap("Home")
        app.swipeUp()
        app.buttons.matching(NSPredicate(format: "label CONTAINS 'orders to ship'")).firstMatch.tap()
        try save("25-home-orders-to-ship")
        goBack()
        app.buttons.matching(NSPredicate(format: "label CONTAINS 'low on stock'")).firstMatch.tap()
        try save("26-home-low-stock")
    }

    private var orderRow: XCUIElement {
        app.buttons.matching(NSPredicate(format: "label CONTAINS '#'")).firstMatch
    }

    private func tap(_ label: String, line: UInt = #line) {
        let button = app.buttons[label].firstMatch
        XCTAssertTrue(button.waitForExistence(timeout: 6), "\(label) is missing", line: line)
        if button.exists { button.tap() }
    }

    private func goBack() {
        app.navigationBars.buttons.firstMatch.tap()
        Thread.sleep(forTimeInterval: 0.8)
    }
}
