import Foundation
import SwiftUI

/// App-wide state shared by the screens (Android AppState): who is signed in, cart badge, tariff/promo,
/// the checkout being prepared, the short "added" flash and the navigation path.
@MainActor
final class AppState: ObservableObject {
    static let shared = AppState()

    @Published var user: UserDto?
    @Published var cartCount = 0
    @Published var subscription: Subscription?
    @Published var referral: Referral?
    /// Language change rebuilds every screen with the new texts.
    @Published var language = Language.current
    /// MAUI CustomCartView / CustomLikedView: a short dark box ("cart", "liked", "unliked") in the middle of the screen.
    @Published var flash: String?
    /// Short message at the bottom of the screen (Android Toast).
    @Published var toast: String?
    @Published var path = NavigationPath()
    @Published var selectedTab: MainTab = .home
    /// Login page shown over the shop for a guest action (add to cart, heart, cart tab…).
    @Published var showLogin = false
    /// Pages whose data changed elsewhere reload when shown.
    var dirty = Set<String>()

    var userId: Int64 { user?.id ?? 0 }
    var signedIn: Bool { user != nil }
    var promoMode: Bool { referral?.promoMode == true }
    var hasTariff: Bool { subscription?.isActive == true }

    func setLanguage(_ code: String) { Language.choose(code); language = code }

    func signedIn(_ u: UserDto) {
        user = u
        Task { await refreshCart(); await refreshTariff() }
    }

    func signedOut() {
        user = nil; cartCount = 0; subscription = nil; checkout = nil
        NinimumApi.shared.token = ""
    }

    func refreshCart() async {
        guard userId > 0 else { cartCount = 0; return }
        if let list = await Shop.cart(userId).data?.items { cartCount = list.count }
    }

    func refreshTariff() async {
        if let r = await Shop.referralSettings().data { referral = r }
        subscription = userId > 0 ? await Shop.activeSubscription(userId).data : nil
    }

    func showFlash(_ kind: String) {
        flash = kind
        Task { try? await Task.sleep(nanoseconds: 800_000_000); if flash == kind { flash = nil } }
    }

    func showToast(_ text: String) {
        toast = text
        let seconds = text.count > 40 ? 4.0 : 2.2
        Task { try? await Task.sleep(nanoseconds: UInt64(seconds * 1_000_000_000)); if toast == text { toast = nil } }
    }

    func markDirty(_ pages: String...) { dirty.formUnion(pages) }
    func takeDirty(_ page: String) -> Bool { dirty.remove(page) != nil }

    /// MAUI EnsureAuthenticatedAsync: a guest gets the login page; returns true when signed in.
    func requireLogin() -> Bool {
        if signedIn { return true }
        showLogin = true
        return false
    }

    /// Adds to the cart (the server adds to an existing line) and refreshes the badge.
    func addToCart(_ productId: Int64, quantity: Int) async -> String? {
        guard requireLogin() else { return nil }
        let r = await Shop.addToCart(userId, productId, quantity)
        if r.ok { Haptics.like(); showFlash("cart"); await refreshCart(); markDirty(Pages.cart); return nil }
        return r.message ?? L.t("AnErrorOccurred")
    }

    /// Heart button: returns the new state, or nil when the server refused (or a guest was sent to sign in).
    func toggleFavorite(_ productId: Int64, liked: Bool) async -> Bool? {
        guard requireLogin() else { return nil }
        let r = liked ? await Shop.removeFavorite(userId, productId) : await Shop.addFavorite(userId, productId)
        guard r.ok else { return nil }
        Haptics.like(); markDirty(Pages.favorites); showFlash(liked ? "unliked" : "liked")
        return !liked
    }

    /// Checkout prepared on the cart page and finished on the checkout page.
    struct CheckoutLine { let product: Product; let quantity: Int; var price: Int }
    struct Checkout {
        var lines: [CheckoutLine]
        var address: String
        var latitude: Double?
        var longitude: Double?
        let subscriptionId: Int64?
        /// Started from Savatcha (the products stay there if the payment is not made).
        var fromCart = false
        var orderLines: [OrderLine] { lines.map { OrderLine(productId: $0.product.id, price: $0.price, quantity: $0.quantity) } }
    }
    var checkout: Checkout?

    enum Pages { static let cart = "cart", orders = "orders", home = "home", favorites = "favorites" }
}

/// MAUI AppVibrationService: Click, Like, Success (light → stronger taps on iPhone).
/// Android buzzes 50 ms (click), 80 ms (like), 120 ms (success) at full strength; these are the nearest iPhone taps.
enum Haptics {
    private static let medium = UIImpactFeedbackGenerator(style: .medium)
    private static let heavy = UIImpactFeedbackGenerator(style: .heavy)
    private static let notify = UINotificationFeedbackGenerator()
    static func click() { DispatchQueue.main.async { medium.impactOccurred(intensity: 1); medium.prepare() } }
    static func like() { DispatchQueue.main.async { heavy.impactOccurred(intensity: 1); heavy.prepare() } }
    static func success() { DispatchQueue.main.async { notify.notificationOccurred(.success); notify.prepare() } }
}
