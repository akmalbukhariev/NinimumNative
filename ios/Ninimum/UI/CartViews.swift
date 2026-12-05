import SwiftUI

/// Ticks survive for the whole app session, even when the cart page is left and opened again. Items start unticked.
private var checkedCartIds = Set<Int64>()

/// Money figures of the ticked items, as the summary box and the bottom bar show them.
struct CartSummary {
    let selected: [Product]
    let hasTariff: Bool
    let tariffName: String
    /// What the customer pays now: tariff price when a tariff is active, else the normal price.
    let total: Int
    /// Everything at the normal price (shown struck through).
    let regular: Int
    /// Everything at the tariff price.
    let tariffTotal: Int
    var saving: Int { regular - tariffTotal }
}

/// Savatcha (Android CartViewModel): loads the cart, keeps local quantities and ticks, prepares the checkout.
@MainActor final class CartModel: ObservableObject {
    @Published var items: [Product] = []
    @Published var quantities: [Int64: Int] = [:]
    @Published var ticked: [Int64: Bool] = [:]
    @Published var loading = true

    func idOf(_ p: Product) -> Int64 { p.cartId ?? p.id }
    func quantityOf(_ p: Product) -> Int { quantities[idOf(p)] ?? 1 }
    func isTicked(_ p: Product) -> Bool { ticked[idOf(p)] == true }
    var allTicked: Bool { !items.isEmpty && items.allSatisfy { isTicked($0) } }

    /// Called every time the cart page is shown: starts from the server's data again (quantities from the server, ticks from the session).
    func open() async {
        items = []; quantities = [:]; ticked = [:]; loading = true
        _ = AppState.shared.takeDirty(AppState.Pages.cart)
        await AppState.shared.refreshTariff()
        await load()
    }

    func load() async {
        let r = await Shop.cart(AppState.shared.userId)
        if r.ok {
            items = r.data?.items ?? []
            for p in items {
                let id = idOf(p)
                if quantities[id] == nil { quantities[id] = max(1, p.quantity ?? 1) }
                ticked[id] = checkedCartIds.contains(id)
            }
            AppState.shared.cartCount = items.count
        }
        loading = false
    }

    func setTicked(_ p: Product, _ value: Bool) {
        let id = idOf(p)
        ticked[id] = value
        if value { checkedCartIds.insert(id) } else { checkedCartIds.remove(id) }
    }

    func toggleAll() { let all = !allTicked; for p in items { setTicked(p, all) } }

    func summary(_ subscription: Subscription?) -> CartSummary {
        let hasTariff = subscription?.isActive == true
        let selected = items.filter { isTicked($0) }
        func tariffPrice(_ p: Product) -> Int { p.tariffPriceInt > 0 ? p.tariffPriceInt : p.priceInt }
        func payPrice(_ p: Product) -> Int { hasTariff ? tariffPrice(p) : p.priceInt }
        return CartSummary(selected: selected, hasTariff: hasTariff, tariffName: subscription?.tariffName ?? "",
                           total: selected.reduce(0) { $0 + payPrice($1) * quantityOf($1) },
                           regular: selected.reduce(0) { $0 + $1.priceInt * quantityOf($1) },
                           tariffTotal: selected.reduce(0) { $0 + tariffPrice($1) * quantityOf($1) })
    }

    func remove(_ products: [Product]) async {
        for p in products { _ = await Shop.removeFromCart(AppState.shared.userId, idOf(p)); checkedCartIds.remove(idOf(p)) }
        await load()
    }
}

/**
 * MAUI CartPage: "Savatcha" header; count line with pink delete box and grey select-all box; white item cards
 * (picture box #EEF3F7 114 × 144, price, red tariff pill, tick, title, quantity selector); pink summary
 * box (#F6EAEA) with the tariff comparison, saving line and the red tariff/invite button; bottom total + red "Rasmiylashtirish".
 */
struct CartTab: View {
    @EnvironmentObject var state: AppState
    @StateObject private var vm = CartModel()
    @State private var askDelete: [Product]?

    var body: some View {
        let summary = vm.summary(state.subscription)
        VStack(spacing: 0) {
            PageHeader(title: L.t("Cart")).padding(.vertical, 4)
            if !vm.items.isEmpty {
                HStack(spacing: 12) {
                    Text(L.t("CartProductCount", vm.items.count)).font(MauiFont.sf(16)).foregroundColor(MauiColor.gray)
                    Spacer()
                    Button { if summary.selected.isEmpty { state.showToast(L.t("PleaseSelectAtLeastOneProduct")) } else { askDelete = summary.selected } } label: {
                        MauiImage("ic_delete").frame(width: 24, height: 24).padding(16).background(Color(hex: 0xFDEEEE)).clipShape(RoundedRectangle(cornerRadius: 14))
                    }.buttonStyle(PressStyle()).accessibilityIdentifier("cart-delete")
                    Button { vm.toggleAll() } label: {
                        MauiImage(vm.allTicked ? "ic_check" : "ic_uncheck").frame(width: 24, height: 24).padding(16).background(Color(hex: 0xF1F2F6)).clipShape(RoundedRectangle(cornerRadius: 14))
                    }.buttonStyle(PressStyle())
                }
                .padding(.top, 22).padding(.bottom, 18).padding(.horizontal, 20)
            }
            ZStack {
                if vm.loading { ProgressView().tint(MauiColor.red) }
                else if vm.items.isEmpty {
                    VStack(spacing: 10) {
                        Text(L.t("YourCartIsEmpty")).font(MauiFont.sf(21, .medium)).foregroundColor(MauiColor.title)
                        Text(L.t("ProductsYouAddToTheCartWillAppear")).font(MauiFont.sf(16)).foregroundColor(MauiColor.gray).multilineTextAlignment(.center)
                        Spacer()
                    }
                    .padding(.horizontal, 20).padding(.top, 80)
                } else {
                    ScrollView {
                        LazyVStack(spacing: 16) {
                            ForEach(vm.items, id: \.self) { p in itemCard(p) }
                            summaryBox(summary)
                        }
                        .padding(.horizontal, 30).padding(.vertical, 5)
                    }
                    .refreshable { Haptics.like(); await Task { await vm.load() }.value }
                }
            }
            .frame(maxHeight: .infinity)
            if !vm.items.isEmpty {
                HStack {
                    VStack(alignment: .leading, spacing: 0) {
                        Text(L.t("UZS_02854f", num(summary.total))).font(MauiFont.sf(24, .medium)).foregroundColor(MauiColor.title)
                        Text(L.t("Products_48d782", summary.selected.count)).font(MauiFont.sf(17)).foregroundColor(MauiColor.gray)
                    }
                    Spacer()
                    Button { Haptics.click(); checkout(summary) } label: {
                        Text(L.t("Checkout")).font(MauiFont.sf(18, .medium)).foregroundColor(.white).padding(.horizontal, 14).frame(height: 54).background(MauiColor.red).clipShape(RoundedRectangle(cornerRadius: 8))
                    }.buttonStyle(PressStyle())
                }
                .padding(.horizontal, 28).padding(.top, 8).padding(.bottom, 12)
            }
        }
        .task { await vm.open() }
        .alert(L.t("Delete"), isPresented: Binding(get: { askDelete != nil }, set: { if !$0 { askDelete = nil } })) {
            Button(L.t("Delete"), role: .destructive) { let list = askDelete ?? []; askDelete = nil; Task { await vm.remove(list) } }
            Button(L.t("Cancel"), role: .cancel) { askDelete = nil }
        } message: { Text(L.t("CartDeleteConfirm", askDelete?.count ?? 0)) }
    }

    private func checkout(_ summary: CartSummary) {
        guard !summary.selected.isEmpty else { state.showToast(L.t("PleaseSelectAtLeastOneProduct")); return }
        state.startCheckout(summary.selected.map { ($0, vm.quantityOf($0)) }, fromCart: true)
    }

    private func itemCard(_ p: Product) -> some View {
        let stock = p.stockQuantity ?? 0
        return HStack(alignment: .top, spacing: 18) {
            RemoteImage(path: p.firstImage).frame(width: 90, height: 120).frame(width: 114, height: 144).background(Color(hex: 0xEEF3F7)).clipShape(RoundedRectangle(cornerRadius: 10))
                .tappable(haptic: Haptics.like) { state.path.append(Route.product(p.id)) }
            VStack(alignment: .leading, spacing: 10) {
                HStack(alignment: .top) {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(num(p.priceInt)).font(MauiFont.sf(16, .bold)).foregroundColor(MauiColor.red)
                        HStack(spacing: 4) {
                            MauiImage("ic_user_white").frame(width: 16, height: 16); MauiImage("lightning").frame(width: 14, height: 14)
                            Text(num(p.tariffPriceInt)).font(MauiFont.sf(16, .bold)).foregroundColor(.white)
                        }
                        .padding(.horizontal, 8).padding(.vertical, 3).background(MauiColor.red).clipShape(Capsule())
                    }
                    Spacer()
                    MauiImage(vm.isTicked(p) ? "ic_check" : "ic_uncheck").frame(width: 24, height: 24).padding(6).tappable(haptic: Haptics.like) { vm.setTicked(p, !vm.isTicked(p)) }.accessibilityIdentifier("cart-tick")
                }
                Text(p.name ?? "").font(MauiFont.sf(14)).foregroundColor(MauiColor.title).lineLimit(3)
                QuantitySelector(value: vm.quantityOf(p), max: stock, onChange: { vm.quantities[vm.idOf(p)] = $0 },
                                 onLimit: { state.showToast(L.t("CartStockLimit", stock)) })
            }
        }
        .padding(18).background(Color.white).clipShape(RoundedRectangle(cornerRadius: 16)).shadow(color: .black.opacity(0.12), radius: 3, y: 1)
    }

    /// Pink box under the list: what is being bought, the price with/without a plan, the saving and the plan button.
    private func summaryBox(_ s: CartSummary) -> some View {
        let promo = state.promoMode
        let green = Color(hex: 0x16A34A), grey = Color(hex: 0x6B7280)
        let unit = L.t("CartMoneyUnit")
        return VStack(alignment: .leading, spacing: 18) {
            VStack(alignment: .leading, spacing: 8) {
                Text(s.selected.isEmpty ? L.t("CartTickToBuy") : L.t("CartBuyingCount", s.selected.count)).font(MauiFont.sf(18, .medium)).foregroundColor(MauiColor.title)
                if !s.selected.isEmpty { Text(L.t("UZS_02854f", num(s.total))).font(MauiFont.sf(28, .bold)).foregroundColor(MauiColor.title) }
                if !s.selected.isEmpty && s.saving > 0 {
                    VStack(spacing: 6) {
                        HStack { Text(L.t("CartPriceWithoutPlan")).foregroundColor(grey); Spacer(); Text(num(s.regular) + " " + unit).foregroundColor(grey).strikethrough() }
                        HStack {
                            Text(s.hasTariff ? L.t("CartPriceWithNamedPlan", s.tariffName) : L.t("CartPriceWithPlan")).foregroundColor(green)
                            Spacer(); Text(num(s.tariffTotal) + " " + unit).foregroundColor(green).bold()
                        }
                    }
                    .font(MauiFont.sf(15)).padding(.horizontal, 12).padding(.vertical, 10).background(Color(hex: 0xF7F8FA)).clipShape(RoundedRectangle(cornerRadius: 12))
                }
                if !s.selected.isEmpty && (s.saving > 0 || s.hasTariff) {
                    let saving = num(s.saving)
                    Text(s.saving <= 0 ? L.t("CartPlanActive", s.tariffName) : s.hasTariff ? L.t("CartSavingWithPlan", s.tariffName, saving) : promo ? L.t("CartSavingInvite", saving) : L.t("CartSavingSubscribe", saving))
                        .font(MauiFont.sf(17, .medium)).foregroundColor(green)
                }
            }
            if !s.hasTariff {
                Button { Haptics.click(); state.path.append(promo ? Route.invite : Route.tariffs) } label: {
                    Text(promo ? L.t("CartInviteFriends", state.referral?.friendsNeeded ?? 0) : L.t("SubscribeToATariff")).font(MauiFont.sf(18, .bold)).foregroundColor(.white)
                        .frame(maxWidth: .infinity).frame(height: 64).background(Color(hex: 0xFF4A3F)).clipShape(RoundedRectangle(cornerRadius: 16))
                }.buttonStyle(PressStyle())
            }
        }
        .padding(18).frame(maxWidth: .infinity, alignment: .leading).background(Color(hex: 0xF6EAEA)).clipShape(RoundedRectangle(cornerRadius: 18)).padding(.top, 20)
    }
}
