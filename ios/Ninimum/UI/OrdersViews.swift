import SwiftUI

/// The order status name the customer sees (same texts as the MAUI app). Also used by the home page.
func orderStatusText(_ status: String?) -> String {
    switch status {
    case "PENDING": return L.t("OrderReceived")
    case "CONFIRMED": return L.t("OrderConfirmed")
    case "PREPARING": return L.t("BeingPrepared")
    case "READY": return L.t("OrderReady")
    case "ON_THE_WAY": return L.t("OutForDelivery")
    case "DELIVERED": return L.t("Delivered")
    case "RETURNING": return L.t("OrderReturning")
    case "RETURNED": return L.t("OrderReturned")
    case "CANCELLED": return L.t("OrderCancelled")
    default: return status ?? "—"
    }
}

/// Buyurtmalar: paid / finished orders of the signed-in customer, their products (loaded per order) and the customer's actions.
@MainActor final class OrdersModel: ObservableObject {
    @Published var orders: [OrderSummary] = []
    @Published var products: [Int64: [OrderItem]] = [:]
    @Published var expanded: [Int64: Bool] = [:]
    @Published var loading = true

    var active: [OrderSummary] { orders.filter { !$0.isCompleted } }
    var completed: [OrderSummary] { orders.filter { $0.isCompleted } }

    /// Unpaid orders are not shown (they are still on the Payme page or were left there).
    func load() async {
        let uid = AppState.shared.userId
        let r = await Shop.orders(uid)
        if r.ok {
            orders = (r.data?.items ?? []).filter { $0.paymentStatus == "PAID" || $0.isCompleted }.sorted { $0.orderId > $1.orderId }
        }
        loading = false
        for o in orders where products[o.orderId] == nil {
            let id = o.orderId
            Task { products[id] = await Shop.orderItems(uid, id).data?.items ?? [] }
        }
    }

    func refresh() async { products = [:]; await load() }
}

/**
 * MAUI OrdersPage: "Buyurtmalar" header; grey segmented tabs "Amaldagi / Tugatilgani" with count badges and the
 * order cards. openOrderId (after a payment) opens that order's tab and timeline.
 */
struct OrdersView: View {
    @EnvironmentObject var state: AppState
    var openOrderId: Int64 = 0
    @StateObject private var vm = OrdersModel()
    @State private var tab = 0
    @State private var cancelFor: OrderSummary?
    @State private var problemFor: OrderSummary?
    @State private var deleteFor: OrderSummary?

    var body: some View {
        PageScaffold(title: L.t("Orders")) {
            VStack(spacing: 0) {
                tabs
                if vm.loading { Spacer(); ProgressView().tint(MauiColor.red); Spacer() }
                else {
                    let shown = tab == 0 ? vm.active : vm.completed
                    ScrollView {
                        LazyVStack(spacing: 0) {
                            if shown.isEmpty { Text(L.t("NoCurrentOrders")).font(MauiFont.sf(16)).foregroundColor(MauiColor.gray).multilineTextAlignment(.center).padding(.horizontal, 20).padding(.vertical, 80) }
                            ForEach(shown) { o in
                                card(o)
                                Color(hex: 0xF4F5F6).frame(height: 10)
                            }
                        }
                    }
                    .refreshable { Haptics.like(); await Task { await vm.refresh() }.value }
                }
            }
        }
        .task {
            _ = state.takeDirty(AppState.Pages.orders)
            await vm.load()
            if openOrderId > 0, let o = vm.orders.first(where: { $0.orderId == openOrderId }) { tab = o.isCompleted ? 1 : 0; vm.expanded[o.orderId] = true }
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 15_000_000_000)
                if Task.isCancelled { break }
                if vm.orders.contains(where: { !$0.isCompleted }) { await vm.load() }
            }
        }
        .sheet(item: $cancelFor) { o in
            ReasonSheet(title: L.t("CancelOrder"), label: L.t("CancellationReason"), minLetters: 10, confirm: L.t("OrderCancelConfirm"), dismiss: L.t("OrderCancelBack")) { reason in
                let r = await Shop.cancelOrder(state.userId, o.orderId, reason: reason)
                state.showToast(r.ok ? L.t("OrderCancelledSuccessfully") : (r.message ?? L.t("CouldNotCancelTheOrder")))
                if r.ok { await vm.load() }
                return r.ok
            }
        }
        .sheet(item: $problemFor) { o in
            ReasonSheet(title: L.t("OrderProblemTitle"), label: L.t("OrderProblemQuestion"), minLetters: 3) { reason in
                let r = await Shop.deliveryProblem(o.orderId, taxi: o.isTaxi, reason: reason)
                if r.ok { await vm.load() } else { state.showToast(r.message ?? "—") }
                return r.ok
            }
        }
        .alert(L.t("DeleteFromOrderHistory"), isPresented: Binding(get: { deleteFor != nil }, set: { if !$0 { deleteFor = nil } })) {
            Button(L.t("Delete"), role: .destructive) {
                guard let o = deleteFor else { return }
                deleteFor = nil
                Task {
                    let r = await Shop.deleteOrderHistory(state.userId, o.orderId)
                    if r.ok { vm.orders.removeAll { $0.orderId == o.orderId } } else { state.showToast(r.message ?? L.t("CouldNotDeleteOrderHistory")) }
                }
            }
            Button(L.t("Close"), role: .cancel) { deleteFor = nil }
        } message: { Text(L.t("ThisOrderWillBeRemovedFromOrderHistory")) }
    }

    /// Grey segmented control: "Amaldagi N" / "Tugatilgani N"; the chosen half is white.
    private var tabs: some View {
        HStack(spacing: 0) {
            ForEach([(L.t("Current"), vm.active.count), (L.t("Completed"), vm.completed.count)].indices, id: \.self) { i in
                let (title, count) = i == 0 ? (L.t("Current"), vm.active.count) : (L.t("Completed"), vm.completed.count)
                Button { tab = i } label: {
                    HStack(spacing: 7) {
                        Text(title).font(MauiFont.sf(17, .medium)).foregroundColor(MauiColor.title)
                        Text("\(count)").font(MauiFont.sf(12)).foregroundColor(MauiColor.gray).padding(.horizontal, 6).padding(.vertical, 1).background(Color(hex: 0xDADBDD)).clipShape(RoundedRectangle(cornerRadius: 10))
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity).background(tab == i ? Color.white : .clear).clipShape(RoundedRectangle(cornerRadius: 10))
                }.buttonStyle(PressStyle())
            }
        }
        .padding(4).frame(height: 56).background(Color(hex: 0xF5F6F8)).clipShape(RoundedRectangle(cornerRadius: 12))
        .padding(.horizontal, 20).padding(.top, 18).padding(.bottom, 16)
    }

    /// One white order card: date dd.MM.yy and #000131, status, taxi box, receipt confirmation, products, buttons, timeline.
    private func card(_ o: OrderSummary) -> some View {
        let green = Color(hex: 0x16A34A), problemRed = Color(hex: 0xDC2626), redText = Color(hex: 0xEA1111), pink = Color(hex: 0xFEF1F2)
        let day = tashkentDate(o.orderedAt)
        let short = day.count == 10 ? String(day.prefix(6)) + String(day.suffix(2)) : day
        return VStack(alignment: .leading, spacing: 16) {
            HStack { Text(short).font(MauiFont.sf(19, .bold)).foregroundColor(MauiColor.title); Spacer(); Text(String(format: "#%06d", o.orderId)).font(MauiFont.sf(14)).foregroundColor(MauiColor.gray) }
            Color(hex: 0xEEEEEE).frame(height: 1)
            Text(orderStatusText(o.status)).font(MauiFont.sf(18, .bold)).foregroundColor(MauiColor.title)
            if o.isTaxi {
                VStack(alignment: .leading, spacing: 10) {
                    Text(taxiText(o)).font(MauiFont.sf(15)).foregroundColor(Color(hex: 0x5C3B00))
                    if o.canConfirmTaxi { receiptButtons(o) }
                }
                .padding(.horizontal, 12).padding(.vertical, 10).frame(maxWidth: .infinity, alignment: .leading).background(Color(hex: 0xFFF8E1)).clipShape(RoundedRectangle(cornerRadius: 10))
                .onTapGesture { if let p = o.taxiDriverPhone, let u = URL(string: "tel:" + p.filter { $0.isNumber || $0 == "+" }) { UIApplication.shared.open(u) } }
            }
            if o.canConfirmDelivery {
                VStack(alignment: .leading, spacing: 8) {
                    Text(L.t("OrderConfirmQuestion")).font(MauiFont.sf(15)).foregroundColor(Color(hex: 0x14532D))
                    receiptButtons(o)
                }
                .padding(.horizontal, 12).padding(.vertical, 10).frame(maxWidth: .infinity, alignment: .leading).background(Color(hex: 0xECFDF3)).clipShape(RoundedRectangle(cornerRadius: 10))
            }
            if !o.isTaxi, let c = o.deliveryConfirm?.uppercased(), c == "RECEIVED" || c == "PROBLEM" {
                Text(L.t(c == "RECEIVED" ? "OrderConfirmedNote" : "OrderProblemSentNote")).font(MauiFont.sf(14)).foregroundColor(c == "RECEIVED" ? green : problemRed)
            }
            if let items = vm.products[o.orderId] {
                VStack(alignment: .leading, spacing: 16) {
                    ForEach(items) { item in
                        HStack(spacing: 14) {
                            RemoteImage(path: item.productImageUrl).padding(7).frame(width: 90, height: 90).background(Color(hex: 0xF5FAFC)).clipShape(RoundedRectangle(cornerRadius: 8))
                            VStack(alignment: .leading, spacing: 5) {
                                Text(item.productName ?? "").font(MauiFont.sf(16)).foregroundColor(MauiColor.title).lineLimit(2)
                                Text(num(Int(item.unitPrice.rounded())) + " " + L.t("UZS_b3b773").trimmingCharacters(in: .whitespaces)).font(MauiFont.sf(15)).foregroundColor(Color(hex: 0x666666))
                                Text(L.t("OrderPieces", item.quantity)).font(MauiFont.sf(14)).foregroundColor(MauiColor.gray)
                            }
                            Spacer()
                        }
                        .tappable(haptic: Haptics.like) { state.path.append(Route.product(item.productId)) }
                    }
                }
            } else { ProgressView().tint(MauiColor.red).frame(maxWidth: .infinity).frame(height: 60) }
            if (o.partialRefundAmount ?? 0) > 0 { Text(L.t("OrderRefundAmount", money(o.partialRefundAmount))).font(MauiFont.sf(14)).foregroundColor(MauiColor.red) }
            if o.isCompleted {
                Button { deleteFor = o } label: {
                    Text(L.t("DeleteFromOrderHistory")).font(MauiFont.sf(16, .medium)).foregroundColor(redText).frame(maxWidth: .infinity).frame(height: 48)
                        .background(pink).clipShape(RoundedRectangle(cornerRadius: 8)).overlay(RoundedRectangle(cornerRadius: 8).stroke(MauiColor.red))
                }.buttonStyle(PressStyle())
            } else {
                HStack(spacing: 10) {
                    Button { vm.expanded[o.orderId] = vm.expanded[o.orderId] != true } label: {
                        HStack {
                            Text(L.t("OrderStatus")).font(MauiFont.sf(16, .medium)).foregroundColor(MauiColor.title)
                            Spacer()
                            MauiImage(vm.expanded[o.orderId] == true ? "ic_arrow_up" : "ic_arrow_down").frame(width: 14, height: 14)
                        }
                        .padding(.horizontal, 10).frame(maxWidth: .infinity).frame(height: 48).background(Color.white).clipShape(RoundedRectangle(cornerRadius: 8)).overlay(RoundedRectangle(cornerRadius: 8).stroke(Color(hex: 0xE7E7E7)))
                    }.buttonStyle(PressStyle())
                    if o.canCancel {
                        Button { cancelFor = o } label: {
                            Text(L.t("Cancel")).font(MauiFont.sf(16, .medium)).foregroundColor(redText).lineLimit(1).frame(maxWidth: .infinity).frame(height: 48).background(pink).clipShape(RoundedRectangle(cornerRadius: 8))
                        }.buttonStyle(PressStyle())
                    }
                }
                .padding(.top, 4)
                if vm.expanded[o.orderId] == true { OrderProcessView(order: o) }
            }
        }
        .padding(.horizontal, 20).padding(.vertical, 18).background(Color.white)
    }

    private func taxiText(_ o: OrderSummary) -> String {
        guard let car = o.taxiCarNumber, !car.isEmpty else { return L.t("OrderTaxiInfo") }
        let driver = [o.taxiDriverName.flatMap { $0.isEmpty ? nil : $0 }, o.taxiDriverPhone].compactMap { $0 }.joined(separator: ", ")
        return ["🚕 \(o.taxiCompany ?? "") · \(car)", L.t("OrderTaxiDriver", driver), o.taxiFare.map { L.t("OrderTaxiFare", num(Int($0.rounded()))) }].compactMap { $0 }.joined(separator: "\n")
    }

    /// Green "Mahsulotni oldim" and white "Muammo bor" (Uzbek in every language, as in the MAUI app).
    private func receiptButtons(_ o: OrderSummary) -> some View {
        VStack(spacing: 8) {
            Button {
                Task { if await Shop.deliveryReceived(o.orderId, taxi: o.isTaxi).ok { Haptics.success(); await vm.load() } }
            } label: { Text(L.t("OrderReceivedButton")).font(MauiFont.sf(15)).foregroundColor(.white).frame(maxWidth: .infinity).frame(height: 44).background(Color(hex: 0x16A34A)).clipShape(RoundedRectangle(cornerRadius: 10)) }.buttonStyle(PressStyle())
            Button { problemFor = o } label: {
                Text(L.t("OrderProblemButton")).font(MauiFont.sf(15)).foregroundColor(Color(hex: 0xDC2626)).frame(maxWidth: .infinity).frame(height: 44).background(Color.white).clipShape(RoundedRectangle(cornerRadius: 10)).overlay(RoundedRectangle(cornerRadius: 10).stroke(Color(hex: 0xDC2626)))
            }.buttonStyle(PressStyle())
        }
    }
}

/// MAUI OrderProcessView: dark-blue card (#314867, radius 24), white title, grey sentence, 5 green steps.
struct OrderProcessView: View {
    let order: OrderSummary
    private let stepGreen = Color(hex: 0x33CC66)
    private let steps: [(String, String)] = [("payment", "OrderStepPaid"), ("product", "OrderStepPacking"), ("ready", "OrderStepReady"), ("delivery", "OrderStepOnTheWay"), ("delivered", "OrderStepDelivered")]

    private var step: Int {
        switch order.status { case "PENDING", "CONFIRMED": return 1; case "PREPARING": return 2; case "READY": return 3; case "ON_THE_WAY": return 4; case "DELIVERED": return 5; default: return 0 }
    }

    private var headline: (String, String) {
        let n = String(format: "#%06d", order.orderId)
        switch order.status {
        case "PENDING": return (L.t("OrderStepTitlePending"), L.t("OrderStepTextPending", n))
        case "CONFIRMED": return (L.t("OrderStepTitleConfirmed"), L.t("OrderStepTextConfirmed", n))
        case "PREPARING": return (L.t("OrderStepTitlePreparing"), L.t("OrderStepTextPreparing", n))
        case "READY": return (L.t("OrderStepTitleReady"), L.t("OrderStepTextReady", n))
        case "ON_THE_WAY": return (L.t("OrderStepTitleOnTheWay"), L.t("OrderStepTextOnTheWay", n))
        case "DELIVERED": return (L.t("OrderStepTitleDelivered"), L.t("OrderStepTextDelivered", n))
        case "CANCELLED": return (L.t("OrderStepTitleCancelled"), L.t("OrderStepTextCancelled", n))
        case "RETURNING": return (L.t("OrderStepTitleReturning"), L.t("OrderStepTextReturning"))
        case "RETURNED": return (L.t("OrderStepTitleReturned"), L.t("OrderStepTextReturned"))
        default: return (L.t("OrderStepTitleOther"), "")
        }
    }

    var body: some View {
        let (title, sentence) = headline
        VStack(spacing: 18) {
            VStack(spacing: 6) {
                Text(title).font(MauiFont.sf(26, .bold)).foregroundColor(.white).multilineTextAlignment(.center)
                if !sentence.isEmpty { Text(sentence).font(MauiFont.sf(13)).foregroundColor(Color(hex: 0xD4DEE8)).multilineTextAlignment(.center) }
            }
            HStack(spacing: 0) {
                ForEach(steps.indices, id: \.self) { i in
                    let number = i + 1, reached = number <= step
                    ZStack {
                        Circle().fill(reached ? stepGreen : .white)
                        if !reached { Circle().stroke(Color(hex: 0xD5DBE3)) }
                        MauiImage("order_step_\(steps[i].0)_\(reached ? "active" : "inactive")").frame(width: 22, height: 22)
                    }
                    .frame(width: 34, height: 34)
                    if i < steps.count - 1 {
                        Group {
                            if step >= number + 1 { Capsule().fill(stepGreen).frame(height: 6) }
                            else { HStack { ForEach(0..<5, id: \.self) { _ in Circle().fill(stepGreen).frame(width: 5, height: 5).frame(maxWidth: .infinity) } } }
                        }
                        .frame(maxWidth: .infinity).padding(.horizontal, 1)
                    }
                }
            }
            .frame(height: 42)
            // Each step name on one line, centred under its circle and kept inside the card.
            GeometryReader { g in
                ForEach(steps.indices, id: \.self) { i in
                    let number = i + 1
                    let centre = 17 + CGFloat(i) * (g.size.width - 34) / CGFloat(steps.count - 1)
                    Text(L.t(steps[i].1)).font(MauiFont.sf(11, .medium)).lineLimit(1).fixedSize()
                        .foregroundColor(number == step ? .white : number < step ? Color(hex: 0xD7F0E1) : Color(hex: 0xC8D1DB))
                        .position(x: min(max(centre, 30), g.size.width - 30), y: 8)
                }
            }
            .frame(height: 16)
        }
        .padding(20).background(Color(hex: 0x314867)).clipShape(RoundedRectangle(cornerRadius: 24))
    }
}

/// A sheet that asks for a written reason. The send button works only after minLetters letters (an order cancel needs 10).
struct ReasonSheet: View {
    let title: String
    let label: String
    let minLetters: Int
    var confirm: String? = nil
    var dismiss: String? = nil
    let onSend: (String) async -> Bool
    @Environment(\.dismiss) private var close
    @State private var text = ""
    @State private var busy = false

    var body: some View {
        let letters = text.filter(\.isLetter).count
        let enough = letters >= minLetters
        VStack(alignment: .leading, spacing: 14) {
            Text(title).font(MauiFont.sf(20, .bold)).foregroundColor(MauiColor.title)
            Text(label + " *").font(MauiFont.sf(15)).foregroundColor(MauiColor.gray)
            TextEditor(text: $text).font(MauiFont.sf(17)).scrollContentBackground(.hidden).frame(height: 110).padding(8)
                .background(Color(hex: 0xF7F8FB)).clipShape(RoundedRectangle(cornerRadius: 10))
            if letters > 0 && !enough { Text(L.t("CancelReasonTooShort")).font(MauiFont.sf(13)).foregroundColor(MauiColor.red) }
            HStack {
                Spacer()
                Button(dismiss ?? L.t("Close")) { close() }.foregroundColor(MauiColor.gray).padding(.trailing, 20)
                Button(confirm ?? L.t("Send")) {
                    busy = true
                    Task { let ok = await onSend(text.trimmingCharacters(in: .whitespacesAndNewlines)); busy = false; if ok { close() } }
                }
                .font(MauiFont.sf(17, .semibold)).foregroundColor(enough ? MauiColor.red : MauiColor.gray).disabled(!enough || busy)
            }
            Spacer()
        }
        .padding(20).presentationDetents([.height(330)])
    }
}
