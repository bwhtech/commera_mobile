import XCTest

@MainActor
final class QuickActionsUITests: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() async throws {
        continueAfterFailure = false
        app.launchArguments = ["-demoStore"]
        app.launch()
        XCTAssertTrue(app.staticTexts["Needs attention"].waitForExistence(timeout: 20))
    }

    func testSwipingAnOrderOpensShipping() {
        openOrdersToShip()
        orderRow.swipeLeft(velocity: .slow)
        app.buttons["Ship order"].firstMatch.tap()
        XCTAssertTrue(app.navigationBars.matching(NSPredicate(format: "identifier BEGINSWITH 'Ship #'")).firstMatch.waitForExistence(timeout: 5))
    }

    func testHoldingAnOrderShowsActionsAndEdgeSwipeGoesBack() {
        openOrdersToShip()
        orderRow.press(forDuration: 1)
        XCTAssertTrue(app.buttons["Copy order number"].waitForExistence(timeout: 5))
        app.buttons["Ship order"].firstMatch.tap()
        XCTAssertTrue(app.navigationBars.matching(NSPredicate(format: "identifier BEGINSWITH 'Ship #'")).firstMatch.waitForExistence(timeout: 5))

        swipeBack()
        XCTAssertTrue(app.buttons["Search orders"].waitForExistence(timeout: 5))
    }

    func testSwipingBackFromOrdersToShipReturnsHome() {
        app.swipeUp()
        app.buttons.matching(NSPredicate(format: "label CONTAINS 'orders to ship'")).firstMatch.tap()
        XCTAssertTrue(app.buttons["Search orders"].waitForExistence(timeout: 5))
        XCTAssertTrue(orderRow.waitForExistence(timeout: 5))
        XCTAssertTrue(app.buttons["To ship"].firstMatch.isSelected)
        swipeBack()
        XCTAssertTrue(app.buttons["Search store"].waitForExistence(timeout: 5))
        XCTAssertFalse(app.buttons["Search orders"].exists)
    }

    func testHoldingAProductAddsStock() {
        app.buttons["Products"].firstMatch.tap()
        let product = app.buttons.matching(NSPredicate(format: "label CONTAINS 'Dome Pendant'")).firstMatch
        XCTAssertTrue(product.waitForExistence(timeout: 5))
        product.press(forDuration: 1)
        let addStock = app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Add stock'")).firstMatch
        XCTAssertTrue(addStock.waitForExistence(timeout: 5))
        addStock.tap()
        XCTAssertTrue(app.staticTexts["Adjust stock"].waitForExistence(timeout: 5))
    }

    func testStoreSearchKeepsItsResultsAfterOpeningAnOrder() {
        app.buttons["Search store"].tap()
        XCTAssertTrue(app.keyboards.firstMatch.waitForExistence(timeout: 5))
        app.searchFields.firstMatch.typeText("#1047")
        let order = app.buttons.matching(NSPredicate(format: "label CONTAINS '#1047'")).firstMatch
        XCTAssertTrue(order.waitForExistence(timeout: 5))
        XCTAssertTrue(app.buttons.matching(NSPredicate(format: "label CONTAINS '#1048'")).firstMatch.waitForNonExistence(timeout: 5))

        order.tap()
        XCTAssertTrue(app.navigationBars["#1047"].waitForExistence(timeout: 5))
        swipeBack()
        XCTAssertTrue(order.waitForExistence(timeout: 5))
        let field = app.searchFields.firstMatch
        field.coordinate(withNormalizedOffset: CGVector(dx: 1, dy: 0.5)).withOffset(CGVector(dx: 36, dy: 0)).tap()
        XCTAssertTrue(app.navigationBars["Search"].waitForExistence(timeout: 5))
        swipeBack()
        XCTAssertTrue(app.buttons["Search store"].waitForExistence(timeout: 5))
        XCTAssertFalse(app.navigationBars["Home"].exists)
    }

    func testDraggingAwayKeepsUnsavedStock() {
        app.buttons["Products"].firstMatch.tap()
        app.buttons.matching(NSPredicate(format: "label CONTAINS 'Dome Pendant'")).firstMatch.tap()
        let increase = app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Increase'")).firstMatch
        XCTAssertTrue(increase.waitForExistence(timeout: 5))
        increase.tap()
        swipeBack()
        app.scrollViews.firstMatch.swipeDown(velocity: .fast)
        app.scrollViews.firstMatch.swipeDown(velocity: .fast)
        XCTAssertTrue(app.navigationBars["Edit product"].exists)
        app.buttons["Back"].firstMatch.tap()
        XCTAssertTrue(app.buttons["Keep editing"].waitForExistence(timeout: 5))
    }

    private var orderRow: XCUIElement {
        app.buttons.matching(NSPredicate(format: "label CONTAINS '#'")).firstMatch
    }

    private func swipeBack() {
        app.coordinate(withNormalizedOffset: CGVector(dx: 0, dy: 0.5))
            .press(forDuration: 0.05, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.9, dy: 0.5)))
    }

    private func openOrdersToShip() {
        app.buttons["Orders"].firstMatch.tap()
        app.buttons["To ship"].firstMatch.tap()
        XCTAssertTrue(orderRow.waitForExistence(timeout: 5))
    }
}
