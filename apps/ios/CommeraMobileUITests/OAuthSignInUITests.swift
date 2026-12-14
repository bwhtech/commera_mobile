import XCTest

/// Drives the live Frappe OAuth 2 + PKCE sign-in flow in the iOS Simulator when
/// `COMMERA_TEST_SITE_URL`, `COMMERA_TEST_CLIENT_ID`, `COMMERA_TEST_USERNAME`, and `COMMERA_TEST_PASSWORD`
/// are supplied via `TEST_RUNNER_*` environment variables.
@MainActor
final class OAuthSignInUITests: XCTestCase {
    override func setUpWithError() throws {
        continueAfterFailure = false
    }

    func testOAuthLoginAgainstPilotSite() throws {
        let env = ProcessInfo.processInfo.environment
        guard let siteURL = env["COMMERA_TEST_SITE_URL"], !siteURL.isEmpty,
              let clientID = env["COMMERA_TEST_CLIENT_ID"], !clientID.isEmpty,
              let username = env["COMMERA_TEST_USERNAME"], !username.isEmpty,
              let password = env["COMMERA_TEST_PASSWORD"], !password.isEmpty else {
            throw XCTSkip("Set TEST_RUNNER_COMMERA_TEST_* env vars to run the live Frappe OAuth UI test.")
        }

        let app = XCUIApplication()
        app.launch()

        // 1. Open Store Switcher → Connect Frappe store (or already on StoreSignInView if no stores exist).
        let storeURLField = app.textFields["storeURLField"]
        if !storeURLField.waitForExistence(timeout: 3) {
            let switchStoreButton = app.buttons["Switch store"]
            XCTAssertTrue(switchStoreButton.waitForExistence(timeout: 8), "Switch store button not found")
            switchStoreButton.tap()

            let connectButton = app.buttons["connectFrappeStoreButton"]
            XCTAssertTrue(connectButton.waitForExistence(timeout: 5), "Connect Frappe store button not found")
            connectButton.tap()
        }

        // 2. Step 1: Enter Tailscale/Frappe store URL and tap Continue.
        XCTAssertTrue(storeURLField.waitForExistence(timeout: 5), "Store URL field not found")
        storeURLField.tap()
        storeURLField.typeText(siteURL)

        let continueButton = app.buttons["continueStoreURLButton"]
        XCTAssertTrue(continueButton.waitForExistence(timeout: 5))
        continueButton.tap()

        // 3. Step 2: Fill OAuth Client ID if not auto-discovered, then tap Sign in with Frappe OAuth.
        let signInButton = app.buttons["signInWithOAuthButton"]
        XCTAssertTrue(signInButton.waitForExistence(timeout: 12), "Step 2 OAuth sign-in button did not appear")

        let clientIDField = app.textFields["oauthClientIDField"]
        if clientIDField.exists {
            clientIDField.tap()
            clientIDField.typeText(clientID)
        }

        signInButton.tap()

        // 4. Accept iOS ASWebAuthenticationSession system permission prompt on SpringBoard.
        let springboard = XCUIApplication(bundleIdentifier: "com.apple.springboard")
        let systemContinue = springboard.buttons["Continue"]
        if systemContinue.waitForExistence(timeout: 8) {
            systemContinue.tap()
        }

        // 5. Complete Frappe login inside the ASWebAuthenticationSession web view.
        // ASWebAuthenticationSession renders inside the system SafariViewService/app hierarchy.
        let webView = app.webViews.firstMatch
        XCTAssertTrue(webView.waitForExistence(timeout: 15), "ASWebAuthenticationSession web view did not appear. Hierarchy:\n\(app.debugDescription)")

        let emailField = webView.textFields.firstMatch
        XCTAssertTrue(emailField.waitForExistence(timeout: 12), "Frappe email field not found. WebView:\n\(webView.debugDescription)")
        emailField.tap()
        emailField.typeText(username)

        let passwordField = webView.secureTextFields.firstMatch
        XCTAssertTrue(passwordField.waitForExistence(timeout: 5), "Frappe password field not found")
        passwordField.tap()
        passwordField.typeText(password)

        let loginButton = webView.buttons.matching(NSPredicate(format: "label CONTAINS[c] 'Log' OR label CONTAINS[c] 'Sign'")).firstMatch
        if loginButton.waitForExistence(timeout: 5) {
            loginButton.tap()
        } else {
            passwordField.typeText("\n")
        }

        // 6. Approve the Frappe OAuth consent prompt ("Confirm Access" / "Allow").
        let allowPredicate = NSPredicate(format: "label CONTAINS[c] 'Allow' OR label CONTAINS[c] 'Confirm' OR label CONTAINS[c] 'Approve'")
        let allowButton = webView.buttons.matching(allowPredicate).firstMatch
        if allowButton.waitForExistence(timeout: 15) {
            allowButton.tap()
        }

        // 7. Wait for OAuth callback → PKCE token exchange → home.get_home verification to dismiss the sheet.
        let signInDonePredicate = NSPredicate(format: "exists == false")
        let signInDoneExpectation = XCTNSPredicateExpectation(predicate: signInDonePredicate, object: signInButton)
        let waitResult = XCTWaiter.wait(for: [signInDoneExpectation], timeout: 25)

        if waitResult != .completed {
            let errorText = app.staticTexts["signInErrorLabel"].exists
                ? app.staticTexts["signInErrorLabel"].label
                : "No error label shown"
            XCTFail("Sign-in sheet stayed open after tapping Allow. Error: \(errorText)\nHierarchy:\n\(app.debugDescription)")
        }

        // Give the live Home screen 3s to finish loading metrics before teardown.
        XCTAssertTrue(app.buttons["Switch store"].waitForExistence(timeout: 10), "Home Switch store button not visible after sign-in")
        RunLoop.current.run(until: Date.now.addingTimeInterval(3))
    }
}
