import XCTest

/// Taps through the app like a customer and keeps a screenshot of every screen.
/// Safe on a real account: no order, payment, cancel, password or account change.
final class WalkThroughTests: XCTestCase {
    let app = XCUIApplication()

    override func setUp() { continueAfterFailure = true }

    private func snap(_ name: String, wait: Double = 1.5) {
        Thread.sleep(forTimeInterval: wait)
        let a = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        a.name = name; a.lifetime = .keepAlways
        add(a)
    }

    private func tap(_ e: XCUIElement, _ what: String, timeout: Double = 8) -> Bool {
        if e.waitForExistence(timeout: timeout) && e.isHittable { e.tap(); return true }
        print("NOT FOUND: \(what)")
        snap("missing-\(what)", wait: 0.2)
        return false
    }

    private func back() { _ = tap(app.buttons["back"].firstMatch, "back") }

    private func tab(_ name: String) { _ = tap(app.buttons["tab-\(name)"].firstMatch, "tab-\(name)") }

    func testWalkThrough() {
        app.launch()
        snap("01-home", wait: 7)
        app.swipeUp(); snap("02-home-scrolled")
        app.swipeDown(); app.swipeDown(); snap("02b-after-refresh", wait: 4)

        // Like twice (back to how it was).
        let like = app.buttons["product-like"].firstMatch
        if tap(like, "like") { snap("03-liked", wait: 1); _ = tap(like, "unlike"); snap("03b-unliked", wait: 1) }
        if tap(app.buttons["product-add"].firstMatch, "add-to-cart") { snap("03c-added", wait: 0.8) }

        // Product page.
        if tap(app.buttons["product-open"].firstMatch, "product-open") {
            snap("04-product", wait: 3)
            app.swipeUp(); snap("05-product-scrolled")
            app.swipeUp(); snap("06-product-bottom")
            back()
        }

        tab("catalog"); snap("07-catalog", wait: 3)
        tab("favorites"); snap("08-favorites", wait: 3)

        tab("search")
        let field = app.textFields.firstMatch
        if tap(field, "search-field") {
            field.typeText("Fruto")
            snap("09-search", wait: 3)
            back()
        }

        tab("cart"); snap("10-cart", wait: 3)
        if tap(app.buttons["cart-tick"].firstMatch, "cart-tick") {
            snap("11-cart-ticked", wait: 1)
            if tap(app.buttons["Rasmiylashtirish"].firstMatch, "checkout") {
                snap("12-checkout", wait: 4)
                app.swipeUp(); snap("13-checkout-bottom")
                back()
            }
            _ = tap(app.buttons["cart-tick"].firstMatch, "cart-untick")
        }

        tab("profile"); snap("14-profile", wait: 3)
        if tap(app.buttons["Sozlama"].firstMatch, "settings") { snap("15-settings") }
        if tap(app.buttons["Buyurtma"].firstMatch, "orders") {
            snap("16-orders", wait: 4)
            if tap(app.buttons["Buyurtma holati"].firstMatch, "order-status", timeout: 3) { snap("17-order-timeline") }
            if tap(app.buttons["Tugatilgani"].firstMatch, "finished") { snap("18-orders-finished") }
            back()
        }
        let invite = app.buttons["Do‘stlarni taklif qilish"].firstMatch
        let myTariff = app.buttons["Mening tarifim"].firstMatch
        if invite.waitForExistence(timeout: 2) { invite.tap(); snap("19-invite", wait: 3); back() }
        else if myTariff.waitForExistence(timeout: 2) { myTariff.tap(); snap("19-my-tariff", wait: 3); back() }
        if tap(app.buttons["Parolni o‘zgartirish"].firstMatch, "password", timeout: 3) { snap("20-password"); back() }
        tab("home"); snap("21-home-again", wait: 2)
    }

    /// Second round: product sub-pages, map picker, search filter, language, tariff pages.
    func testMoreScreens() {
        addUIInterruptionMonitor(withDescription: "location") { alert in
            for b in ["Allow While Using App", "Allow Once", "Ruxsat berish", "OK"] where alert.buttons[b].exists { alert.buttons[b].tap(); return true }
            return false
        }
        app.launch()
        snap("m01-start", wait: 6)
        if tap(app.buttons["product-open"].firstMatch, "product-open") {
            Thread.sleep(forTimeInterval: 2)
            _ = tap(app.buttons["qty-plus"].firstMatch, "qty-plus", timeout: 3); snap("m02-qty-plus", wait: 0.8)
            if tap(app.buttons["product-reviews"].firstMatch, "reviews") { snap("m03-reviews", wait: 3); back() }
            app.swipeUp()
            if tap(app.buttons["product-questions"].firstMatch, "questions") { snap("m04-questions", wait: 3); back() }
            if tap(app.buttons["product-price"].firstMatch, "price-box", timeout: 3) { snap("m05-price-box-opens", wait: 3); back() }
            back()
        }
        tab("search")
        if tap(app.buttons["input-right"].firstMatch, "search-filter") { snap("m06-filter", wait: 1.5); _ = tap(app.buttons["Filtrlash"].firstMatch, "filter-close") }
        back()
        tab("catalog"); Thread.sleep(forTimeInterval: 2)
        let cats = app.buttons.matching(identifier: "category")
        if cats.count > 1 { cats.element(boundBy: 1).tap(); snap("m07-catalog-2", wait: 3) }
        tab("cart")
        if tap(app.buttons["cart-tick"].firstMatch, "cart-tick") {
            if tap(app.buttons["Rasmiylashtirish"].firstMatch, "checkout") {
                Thread.sleep(forTimeInterval: 3)
                if tap(app.buttons["checkout-address"].firstMatch, "address") { snap("m08-map", wait: 5); app.tap(); snap("m08b-map", wait: 3)
                    _ = tap(app.buttons["back"].firstMatch, "map-close", timeout: 3) }
                back()
            }
            _ = tap(app.buttons["cart-tick"].firstMatch, "cart-untick")
        }
        tab("profile"); Thread.sleep(forTimeInterval: 2)
        _ = tap(app.buttons["Sozlama"].firstMatch, "settings")
        if tap(app.buttons["Parolni o’zgartirish"].firstMatch, "password", timeout: 3) { snap("m09-password"); back() }
        if tap(app.buttons["Akkauntni o’chirib yuborish"].firstMatch, "delete-page", timeout: 3) { snap("m10-delete-page", wait: 1.5); back() }
        if tap(app.buttons["Til"].firstMatch, "language") {
            snap("m11-language-popup")
            if tap(app.buttons["Русский"].firstMatch, "russian") {
                snap("m12-russian", wait: 2)
                _ = tap(app.buttons["tab-profile"].firstMatch, "profile-ru")
                _ = tap(app.buttons["Настройки"].firstMatch, "settings-ru", timeout: 3)
                _ = tap(app.buttons["Язык"].firstMatch, "language-ru", timeout: 3)
                _ = tap(app.buttons["O'zbekcha"].firstMatch, "uzbek", timeout: 3)
                snap("m13-back-to-uzbek", wait: 2)
            }
        }
        tab("home"); snap("m14-home", wait: 2)
    }

    /// Puts the app back in Uzbek (after a language test).
    func testBackToUzbek() {
        app.launch(); Thread.sleep(forTimeInterval: 5)
        tab("profile")
        for s in ["Настройки", "Settings"] where app.buttons[s].waitForExistence(timeout: 2) { app.buttons[s].tap(); break }
        for s in ["Язык", "Language"] where app.buttons[s].waitForExistence(timeout: 2) { app.buttons[s].tap(); break }
        _ = tap(app.buttons["O'zbekcha"].firstMatch, "uzbek", timeout: 3)
        snap("u01-uzbek", wait: 2)
    }

    private func pickLanguage(settings: String, language: String, name: String) {
        tab("profile")
        if !app.buttons[language].waitForExistence(timeout: 1) { _ = tap(app.buttons[settings].firstMatch, "settings-\(name)", timeout: 4) }
        _ = tap(app.buttons[language].firstMatch, "language-\(name)", timeout: 4)
    }

    /// Language inside the app (uz → en → ru → uz) and from the iPhone's Settings app (simulated with a launch argument).
    func testLanguage() {
        app.launch(); Thread.sleep(forTimeInterval: 5)
        pickLanguage(settings: "Sozlama", language: "Til", name: "uz")
        _ = tap(app.buttons["English"].firstMatch, "english", timeout: 3); snap("l01-english", wait: 2)
        pickLanguage(settings: "Settings", language: "Language", name: "en")
        snap("l02-english-settings", wait: 1)
        _ = tap(app.buttons["Русский"].firstMatch, "russian", timeout: 3); snap("l03-russian", wait: 2)
        pickLanguage(settings: "Настройки", language: "Язык", name: "ru")
        snap("l04-russian-settings", wait: 1)
        _ = tap(app.buttons["O'zbekcha"].firstMatch, "uzbek", timeout: 3); snap("l05-uzbek", wait: 2)
        tab("home"); snap("l06-home-uzbek", wait: 1)
        // iPhone Settings → Ninimum → Language = Русский
        app.terminate()
        app.launchArguments = ["-AppleLanguages", "(ru)"]
        app.launch(); Thread.sleep(forTimeInterval: 6)
        tab("profile"); snap("l07-phone-setting-russian", wait: 2)
        // Back to the phone's normal setting (Uzbek, as chosen in the app).
        app.terminate()
        app.launchArguments = []
        app.launch(); Thread.sleep(forTimeInterval: 6)
        tab("profile"); snap("l08-back-uzbek", wait: 2)
    }

    private func swipeFromLeftEdge() {
        let start = app.coordinate(withNormalizedOffset: CGVector(dx: 0, dy: 0.5))
        start.press(forDuration: 0.01, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.85, dy: 0.5)), withVelocity: .default, thenHoldForDuration: 0.1)
    }

    /// Map page like MAUI (map mode → search mode → "Xarita") and swipe from the left edge to close pages.
    func testMapAndSwipe() {
        app.launch(); Thread.sleep(forTimeInterval: 5)
        if tap(app.buttons["product-open"].firstMatch, "product-open") {
            snap("s01-product", wait: 2)
            swipeFromLeftEdge(); snap("s02-after-swipe-home", wait: 1.5)
        }
        tab("cart")
        guard tap(app.buttons["cart-tick"].firstMatch, "cart-tick"), tap(app.buttons["Rasmiylashtirish"].firstMatch, "checkout") else { return }
        Thread.sleep(forTimeInterval: 3)
        if tap(app.buttons["checkout-address"].firstMatch, "address") {
            snap("s03-map-mode", wait: 5)
            let field = app.textFields.firstMatch
            if tap(field, "address-field") {
                snap("s04-search-mode", wait: 1.5)
                if let old = field.value as? String, !old.isEmpty { field.press(forDuration: 1.2); if app.menuItems["Select All"].waitForExistence(timeout: 2) { app.menuItems["Select All"].tap() }; field.typeText(XCUIKeyboardKey.delete.rawValue) }
                field.typeText("Ipak yo'li")
                snap("s05-typed", wait: 0.5)
                _ = tap(app.buttons["Xarita"].firstMatch, "xarita")
                snap("s06-after-xarita", wait: 4)
            }
            let map = app.maps.firstMatch
            if map.exists { map.swipeLeft(); snap("s07-map-moved", wait: 3) }
            swipeFromLeftEdge(); snap("s08-map-closed-by-swipe", wait: 2)
        }
        swipeFromLeftEdge(); snap("s09-checkout-closed-by-swipe", wait: 2)
        _ = tap(app.buttons["cart-tick"].firstMatch, "cart-untick")
    }

    /// Colour variants: search the test product, open it, see "Rang" buttons (read only).
    func testVariants() {
        app.launch()
        Thread.sleep(forTimeInterval: 6)
        tab("search")
        let field = app.textFields.firstMatch
        if tap(field, "search-field") {
            field.typeText("Nok pyuresi 100")
            snap("v01-search", wait: 4)
            if tap(app.buttons["product-open"].firstMatch, "product-open") {
                snap("v02-product", wait: 4)
                app.swipeUp(); snap("v03-product-scrolled", wait: 1.5)
            }
        }
    }
}
