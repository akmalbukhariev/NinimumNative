import SwiftUI
import WebKit

/// The Payme page link, handed over by the page that created the order or the tariff payment.
enum PaymentLinks { static var url = "" }

/**
 * MAUI FormalizationPage: address box, product tiles, "Buyurtma tavsiloti" box and the red order button.
 * Steps as in the MAUI app: server quote → price check → stock check → Shahrisabz box → create order → Payme link.
 */
struct CheckoutView: View {
    @EnvironmentObject var state: AppState
    @Environment(\.dismiss) private var dismiss
    @State private var quote: Quote?
    @State private var error: String?
    @State private var busy = false
    @State private var picking = false
    @State private var expanded = false
    private let border = Color(hex: 0xE7E7E7)

    var body: some View {
        ZStack {
            VStack(spacing: 0) {
                PageHeader(title: L.t("Checkout"), onBack: { dismiss() }).padding(.horizontal, 6).padding(.top, 4)
                if let co = state.checkout {
                    ScrollView {
                        VStack(alignment: .leading, spacing: 24) {
                            label(L.t("DeliveryAddress"))
                            Button { picking = true } label: {
                                HStack(spacing: 14) {
                                    MauiImage("ic_location").frame(width: 28, height: 28)
                                    Text(co.address.isEmpty ? L.t("SampleDeliveryAddress") : co.address).font(MauiFont.sf(17)).foregroundColor(MauiColor.title).multilineTextAlignment(.leading)
                                    Spacer()
                                    MauiImage("ic_arrow_right").frame(width: 20, height: 20)
                                }
                                .padding(16).overlay(RoundedRectangle(cornerRadius: 14).stroke(border))
                            }.buttonStyle(PressStyle()).accessibilityIdentifier("checkout-address")
                            label(L.t("Products"))
                            productsBox(co.lines)
                            label(L.t("OrderDetails"))
                            detailsBox(co)
                            if let error { Text(error).font(MauiFont.sf(15)).foregroundColor(MauiColor.red) }
                            Text(L.t("YourDataIsProtected")).font(MauiFont.sf(14)).foregroundColor(MauiColor.gray)
                        }
                        .padding(.horizontal, 16).padding(.top, 20).padding(.bottom, 30)
                    }
                    Button { Haptics.click(); Task { await placeOrder() } } label: {
                        Text(L.t("PlaceOrder")).font(MauiFont.sf(18, .medium)).foregroundColor(.white).frame(maxWidth: .infinity).frame(height: 56)
                            .background(MauiColor.red.opacity(quote == nil ? 0.5 : 1)).clipShape(RoundedRectangle(cornerRadius: 8))
                    }
                    .buttonStyle(PressStyle()).disabled(quote == nil || busy).padding(.horizontal, 16).padding(.bottom, 8)
                } else { Spacer() }
            }
            MauiLoading(show: busy)
        }
        .background(Color.white.ignoresSafeArea()).navigationBarHidden(true)
        .fullScreenCover(isPresented: $picking) {
            let co = state.checkout
            AddressPickerView(start: co.map { PickedAddress(address: $0.address, latitude: $0.latitude ?? 0, longitude: $0.longitude ?? 0) }) { p in
                state.checkout?.address = p.address; state.checkout?.latitude = p.latitude; state.checkout?.longitude = p.longitude
            }
        }
        .task { if state.checkout == nil { dismiss() } else { _ = await refreshQuote() } }
    }

    private func label(_ t: String) -> some View { Text(t).font(MauiFont.sf(22, .medium)).foregroundColor(MauiColor.title) }

    private func productsBox(_ lines: [AppState.CheckoutLine]) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 10) {
                    ForEach(lines.indices, id: \.self) { i in
                        ZStack(alignment: .bottomTrailing) {
                            RemoteImage(path: lines[i].product.firstImage).frame(width: 70, height: 70).frame(width: 80, height: 80).background(Color(hex: 0xF7F8FB))
                            Text("\(lines[i].quantity)").font(MauiFont.sf(18, .medium)).foregroundColor(.white).frame(width: 28, height: 28).background(Color.black.opacity(0.53)).clipShape(RoundedRectangle(cornerRadius: 2))
                        }
                        .clipShape(RoundedRectangle(cornerRadius: 8))
                    }
                }
            }
            Button { expanded.toggle() } label: {
                HStack(spacing: 6) {
                    Text(L.t(expanded ? "HideProducts" : "ViewProducts", lines.count)).font(MauiFont.sf(17, .medium)).foregroundColor(MauiColor.title)
                    MauiImage(expanded ? "ic_arrow_up" : "ic_arrow_down").frame(width: 18, height: 18)
                }
            }.buttonStyle(PressStyle())
            if expanded {
                ForEach(lines.indices, id: \.self) { i in
                    HStack(spacing: 12) {
                        RemoteImage(path: lines[i].product.firstImage).frame(width: 60, height: 60)
                        VStack(alignment: .leading, spacing: 4) {
                            Text(lines[i].product.name ?? "").font(MauiFont.sf(16)).foregroundColor(MauiColor.title).lineLimit(2)
                            Text(L.t("PiecesCount", lines[i].quantity) + " / " + L.t("UZS_02854f", num(lines[i].price))).font(MauiFont.sf(15)).foregroundColor(MauiColor.gray)
                        }
                    }.padding(.vertical, 6)
                }
            }
        }
        .padding(16).frame(maxWidth: .infinity, alignment: .leading).overlay(RoundedRectangle(cornerRadius: 14).stroke(border))
    }

    private func detailsBox(_ co: AppState.Checkout) -> some View {
        let pieces = co.lines.reduce(0) { $0 + $1.quantity }
        let linesTotal = co.lines.reduce(0) { $0 + $1.price * $1.quantity }
        let productsTotal = quote.map { $0.total - $0.deliveryPrice } ?? linesTotal
        let delivery = quote?.deliveryPrice ?? 0
        return VStack(spacing: 16) {
            row(L.t("NumberOfProducts"), L.t("PiecesCount", pieces))
            row(L.t("ProductsTotal"), L.t("UZS_02854f", num(productsTotal)))
            row(L.t("Delivery"), delivery == 0 ? L.t("Free") : L.t("UZS_02854f", num(delivery)), MauiColor.green)
            border.frame(height: 1)
            HStack {
                Text(L.t("TotalPayment")).font(MauiFont.sf(17)).foregroundColor(MauiColor.title)
                Spacer()
                Text(quote.map { L.t("UZS_02854f", num($0.total)) } ?? "…").font(MauiFont.sf(22, .medium)).foregroundColor(MauiColor.title)
            }
        }
        .padding(16).overlay(RoundedRectangle(cornerRadius: 14).stroke(border))
    }

    private func row(_ l: String, _ v: String, _ color: Color = MauiColor.title) -> some View {
        HStack { Text(l).font(MauiFont.sf(16)).foregroundColor(MauiColor.title); Spacer(); Text(v).font(MauiFont.sf(16, .medium)).foregroundColor(color) }
    }

    private func request(_ co: AppState.Checkout, total: Int = 0, quoted: Int? = nil) -> CreateOrderRequest {
        CreateOrderRequest(userId: state.userId, deliveryAddress: co.address.trimmingCharacters(in: .whitespaces), deliveryLatitude: co.latitude, deliveryLongitude: co.longitude,
                           totalPrice: total, quotedTotal: quoted, tariffSubscriptionId: co.subscriptionId, deliveryMethod: "COURIER", products: co.orderLines)
    }

    /// Asks the server for today's prices and writes them into the lines.
    private func refreshQuote() async -> Quote? {
        guard let co = state.checkout else { return nil }
        let r = await Shop.quote(request(co))
        guard r.ok, let q = r.data, q.total > 0, q.products.count == co.lines.count else {
            error = r.message ?? L.t("OrderCouldNotBeCreated"); return nil
        }
        for i in co.lines.indices { state.checkout?.lines[i].price = q.products[i].price }
        quote = q; error = nil
        return q
    }

    private func placeOrder() async {
        guard let start = state.checkout else { return }
        busy = true; defer { busy = false }
        let shown = start.lines.reduce(0) { $0 + $1.price * $1.quantity }
        guard let q = await refreshQuote() else { return }
        if q.total != shown { error = L.t("CheckoutPriceChanged"); return }
        guard let co = state.checkout else { return }
        if let problem = await stockProblem(co) { error = problem; return }
        guard !co.address.trimmingCharacters(in: .whitespaces).isEmpty, let lat = co.latitude, let lon = co.longitude, Geo.inArea(lat, lon) else {
            error = L.t("PleaseSelectADeliveryAddress"); return
        }
        let created = await Shop.createOrder(request(co, total: q.total, quoted: q.total))
        guard created.ok, let orderId = created.data, orderId > 0 else { error = created.message ?? L.t("OrderCouldNotBeCreated"); return }
        let link = await Shop.paymeCheckout(orderId)
        guard link.ok, let url = link.data?.paymentUrl, !url.isEmpty else {
            _ = await Shop.cancelUnpaidOrder(state.userId, orderId, reason: L.t("CouldNotOpenThePaymePaymentPage"))
            error = link.message ?? L.t("CouldNotGetThePaymePaymentURL"); return
        }
        PaymentLinks.url = url
        state.path.append(Route.payment("ORDER", orderId))
    }

    /// Every product is still for sale and has enough stock (MAUI checkout checks each one).
    private func stockProblem(_ co: AppState.Checkout) async -> String? {
        for line in co.lines {
            guard let d = await Shop.product(state.userId, line.product.id).data, let stock = d.stockQuantity else { return L.t("CheckoutStockCheckFailed") }
            let name = line.product.name ?? ""
            if stock == 0 { state.markDirty(AppState.Pages.cart, AppState.Pages.home); return name + ": " + L.t("CheckoutOutOfStock") }
            if line.quantity > stock { return name + ": " + L.t("CheckoutInsufficientStock", stock) }
        }
        return nil
    }
}

/**
 * Payme page (MAUI PaymentPage). The status is checked every 2 s and again when the app comes back from the
 * Payme app. Links that aren't web links (payme://, intent://) open the installed Payme app. Leaving asks first,
 * then cancels the unpaid order. kind = ORDER (id = order id) or TARIFF (id = subscription id).
 */
struct PaymentView: View {
    @EnvironmentObject var state: AppState
    @Environment(\.scenePhase) private var phase
    let kind: String
    let id: Int64
    @State private var pageLoading = true
    @State private var leaving = false
    @State private var failure: String?
    @State private var done = false

    var body: some View {
        VStack(spacing: 0) {
            PageHeader(title: L.t("Payment"), onBack: { guard !leaving else { return }; leaving = true; Task { await leave() } }).padding(.horizontal, 6).padding(.top, 4)
            ZStack {
                PaymeWebView(url: PaymentLinks.url, onShown: { pageLoading = false }, onReturn: { Task { _ = await check() } },
                             onNoApp: { state.showToast(L.t("PaymentNoPaymeApp")) })
                if pageLoading {
                    VStack(spacing: 12) {
                        ProgressView().tint(MauiColor.red).scaleEffect(1.6)
                        Text(L.t("LoadingPaymentPage")).font(MauiFont.sf(16)).foregroundColor(MauiColor.title)
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity).background(Color.white.opacity(0.5))
                }
            }
        }
        .overlay(MauiLoading(show: leaving && !done))
        .edgeSwipe { guard !leaving else { return }; leaving = true; Task { await leave() } }
        .onAppear { SwipeBack.blocked = true }
        .onDisappear { SwipeBack.blocked = false }
        .background(Color.white.ignoresSafeArea()).navigationBarHidden(true)
        .task { while !done && failure == nil && !Task.isCancelled { _ = await check(); try? await Task.sleep(nanoseconds: 2_000_000_000) } }
        .onChange(of: phase) { p in if p == .active { Task { _ = await check() } } }
        .alert(L.t("PaymentFailedTitle"), isPresented: Binding(get: { failure != nil }, set: { _ in })) {
            Button(L.t("Ok")) { failure = nil; finish(paid: false) }
        } message: { Text(failure ?? "") }
    }

    /// Asks the server once. Returns the payment status it reported.
    private func check() async -> String? {
        guard !done else { return nil }
        if kind == "ORDER" {
            guard let s = await Shop.paymentStatus(state.userId, id).data else { return nil }
            switch s.paymentStatus?.uppercased() {
            case "PAID": finish(paid: true)
            case "FAILED", "CANCELLED": if failure == nil { failure = reasonText(s.paymentReason) }
            default: break
            }
            return s.paymentStatus
        }
        guard let s = await Shop.tariffPaymentStatus(state.userId, id).data else { return nil }
        let st = s.paymentStatus?.uppercased()
        if st == "PAID" { finish(paid: true) }
        else if st == "FAILED" || st == "CANCELLED" || s.subscriptionStatus?.uppercased() == "CANCELLED" { if failure == nil { failure = L.t("PaymentFailedUnknown") } }
        return s.paymentStatus
    }

    /// Back on the Payme page: no question (the customer may have opened it by accident). The unpaid order is cancelled
    /// and a short note says so; if the payment went through meanwhile, the page finishes as paid instead.
    private func leave() async {
        if await check() == "PAID" { return }
        if kind == "ORDER" {
            let r = await Shop.cancelUnpaidOrder(state.userId, id, reason: L.t("PaymentPageWasClosed"))
            if !r.ok, await check() == "PAID" { return }
            let inCart = state.checkout?.fromCart == true
            state.showToast(inCart
                ? L.l("To‘lov qilinmadi, buyurtma bekor qilindi. Mahsulotlar savatchada qoldi.", "Оплата не прошла, заказ отменён. Товары остались в корзине.", "No payment was made, so the order was cancelled. Your items are still in the cart.")
                : L.l("To‘lov qilinmadi, buyurtma bekor qilindi.", "Оплата не прошла, заказ отменён.", "No payment was made, so the order was cancelled."))
        } else {
            state.showToast(L.l("To‘lov qilinmadi, tarif ulanmadi.", "Оплата не прошла, тариф не подключён.", "No payment was made, so the plan was not activated."))
        }
        finish(paid: false)
    }

    private func finish(paid: Bool) {
        guard !done else { return }
        done = true
        state.markDirty(AppState.Pages.orders, AppState.Pages.cart, AppState.Pages.home, AppState.Pages.favorites)
        Task { await state.refreshCart(); await state.refreshTariff() }
        if paid {
            state.checkout = nil
            Haptics.success()
            state.showToast(L.t(kind == "ORDER" ? "PaymentWasSuccessfulYourOrderWillBePrepared" : "PaymentTariffActivated"))
            var p = NavigationPath()
            p.append(kind == "ORDER" ? Route.orders(id) : Route.myTariff)
            state.path = p
        } else if !state.path.isEmpty {
            state.path.removeLast()
        }
    }

    /// Payme's reason codes: 1 receiver, 2 card/bank, 3 processing, 4 timeout, 5 refund.
    private func reasonText(_ code: Int?) -> String {
        switch code { case 1, 2, 3, 4, 5: return L.t("PaymentFailedReason\(code!)"); default: return L.t("PaymentFailedUnknown") }
    }
}

/// Payme's page. Web links stay inside; app links open the Payme app; our own ninimum:// link means "check now".
struct PaymeWebView: UIViewRepresentable {
    let url: String
    let onShown: () -> Void
    let onReturn: () -> Void
    let onNoApp: () -> Void

    func makeCoordinator() -> Coordinator { Coordinator(self) }

    func makeUIView(context: Context) -> WKWebView {
        let web = WKWebView()
        web.navigationDelegate = context.coordinator
        if let u = URL(string: url) { web.load(URLRequest(url: u)) }
        return web
    }

    func updateUIView(_ uiView: WKWebView, context: Context) {}

    final class Coordinator: NSObject, WKNavigationDelegate {
        let parent: PaymeWebView
        init(_ p: PaymeWebView) { parent = p }

        func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) { parent.onShown() }

        func webView(_ webView: WKWebView, decidePolicyFor action: WKNavigationAction, decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
            guard let u = action.request.url, let scheme = u.scheme?.lowercased() else { decisionHandler(.allow); return }
            if scheme == "http" || scheme == "https" || scheme == "about" || scheme == "blob" || scheme == "data" { decisionHandler(.allow); return }
            decisionHandler(.cancel)
            if scheme == "ninimum" { parent.onReturn(); return }
            UIApplication.shared.open(u) { ok in if !ok { self.parent.onNoApp() } }
        }
    }
}
