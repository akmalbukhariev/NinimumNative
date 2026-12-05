import SwiftUI

/// Server image links are absolute; a relative path gets the Ninimum host.
func imageURL(_ path: String?) -> URL? {
    guard let p = path, !p.isEmpty else { return nil }
    if p.hasPrefix("http") { return URL(string: p) }
    if p.hasPrefix("/") { return URL(string: "https://ninimum.uz" + p) }
    return URL(string: "https://ninimum.uz/uploads/" + p)
}

/// 12000 → "12 000" (Uzbek grouping of the MAUI app).
func num(_ value: Int) -> String {
    let f = NumberFormatter(); f.numberStyle = .decimal; f.groupingSeparator = " "
    return f.string(from: NSNumber(value: value)) ?? "\(value)"
}

/// Pictures loaded once and kept in memory (smooth scrolling in long product lists).
final class ImageCache {
    static let shared = ImageCache()
    private let memory = NSCache<NSURL, UIImage>()
    private var running: [URL: Task<UIImage?, Never>] = [:]
    private let lock = NSLock()
    init() { memory.countLimit = 400; URLCache.shared.diskCapacity = 300 * 1024 * 1024; URLCache.shared.memoryCapacity = 40 * 1024 * 1024 }

    func cached(_ url: URL) -> UIImage? { memory.object(forKey: url as NSURL) }

    func load(_ url: URL) async -> UIImage? {
        if let hit = cached(url) { return hit }
        lock.lock()
        let task: Task<UIImage?, Never>
        if let t = running[url] { task = t } else {
            task = Task {
                guard let (data, _) = try? await URLSession.shared.data(from: url), let image = UIImage(data: data) else { return nil }
                return image.preparingForDisplay() ?? image
            }
            running[url] = task
        }
        lock.unlock()
        let image = await task.value
        lock.lock(); running[url] = nil; lock.unlock()
        if let image { memory.setObject(image, forKey: url as NSURL) }
        return image
    }
}

/// A product / category picture from the server (fit inside its frame, light grey while loading).
struct RemoteImage: View {
    let path: String?
    var fill = false
    @State private var image: UIImage?
    var body: some View {
        ZStack {
            if let image {
                Image(uiImage: image).resizable().aspectRatio(contentMode: fill ? .fill : .fit)
            } else {
                Color.clear
            }
        }
        .task(id: path) {
            guard let url = imageURL(path) else { image = nil; return }
            if let hit = ImageCache.shared.cached(url) { image = hit; return }
            image = await ImageCache.shared.load(url)
        }
    }
}

/// Loads 20 products at a time; the next page starts 6 items before the end (as in the MAUI lists).
@MainActor
final class Pager: ObservableObject {
    @Published var items: [Product] = []
    @Published var liked: [Int64: Bool] = [:]
    @Published var loading = false
    @Published var error: String?
    private var end = false
    private let load: (Int) async -> ApiResult<ListOf<Product>>

    init(_ load: @escaping (Int) async -> ApiResult<ListOf<Product>>) { self.load = load }

    /// Loads page 1 again; the old list stays on screen until the new one has arrived.
    func reset() async {
        guard !loading else { return }
        loading = true
        let r = await load(0)
        if r.ok {
            let page = r.data?.items ?? []
            liked = [:]; for p in page { liked[p.id] = p.liked }
            items = page; end = page.count < Shop.page; error = nil
        } else if r.code != "CANCELLED" {
            error = r.code == NETWORK_ERROR ? L.t("NoInternetConnection") : (r.message ?? "—")
            if r.code == NETWORK_ERROR && !items.isEmpty { AppState.shared.showToast(error!) } else { items = [] }
        }
        loading = false
    }

    func more() async {
        guard !loading, !end else { return }
        loading = true
        let r = await load(items.count)
        if r.code == "CANCELLED" { loading = false; return }
        if r.ok {
            let page = r.data?.items ?? []
            for p in page { liked[p.id] = p.liked }
            let known = Set(items.map(\.id))
            items += page.filter { !known.contains($0.id) }
            if page.count < Shop.page { end = true }
        } else {
            error = r.code == NETWORK_ERROR ? L.t("NoInternetConnection") : (r.message ?? "—")
        }
        loading = false
    }

    /// Called as each card appears: loads the next page 6 items before the end.
    func appeared(_ p: Product) {
        if let i = items.firstIndex(where: { $0.id == p.id }), i >= items.count - 6 { Task { await more() } }
    }

    func toggleLike(_ p: Product) async {
        if let now = await AppState.shared.toggleFavorite(p.id, liked: liked[p.id] == true) { liked[p.id] = now }
    }
}

/**
 * MAUI MainProductCardView (main page, search, favourites, similar): white cell with a 0.5 #E0E0E0 border, 160 picture
 * with the 35 dark heart button, price, red tariff pill (user + lightning), 2-line title, 14 stars, pink "Savatcha" button.
 */
struct ProductCard: View {
    let product: Product
    let liked: Bool
    let onOpen: () -> Void
    let onLike: () -> Void
    let onAdd: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            ZStack(alignment: .topTrailing) {
                RemoteImage(path: product.firstImage).frame(maxWidth: .infinity).frame(height: 160).background(Color.white)
                    .clipShape(RoundedRectangle(cornerRadius: 20)).tappable(onOpen).accessibilityIdentifier("product-open")
                Button { Haptics.like(); onLike() } label: {
                    MauiImage(liked ? "liked" : "ic_favorite", tint: liked ? nil : .white).frame(width: 22, height: 22)
                        .frame(width: 35, height: 35).background(Color.black.opacity(0.2)).clipShape(RoundedRectangle(cornerRadius: 16))
                }
                .buttonStyle(PressStyle()).accessibilityIdentifier("product-like").padding([.top, .trailing], 6)
            }
            VStack(alignment: .leading, spacing: 4) {
                Text(num(product.priceInt)).font(MauiFont.sf(12, .bold)).foregroundColor(Color(hex: 0xFF5A52)).padding(.leading, 5)
                HStack(spacing: 3) {
                    MauiImage("ic_user_white").frame(width: 16, height: 16)
                    MauiImage("lightning").frame(width: 14, height: 14)
                    Text(num(product.tariffPriceInt)).font(MauiFont.sf(13, .bold)).foregroundColor(.white)
                }
                .padding(5).background(Color(hex: 0xFF5A52)).clipShape(RoundedRectangle(cornerRadius: 14))
            }
            Text(product.name ?? "").font(MauiFont.sf(14)).foregroundColor(Color(hex: 0x222222)).lineLimit(2)
                .frame(maxWidth: .infinity, minHeight: 36, alignment: .topLeading).tappable(onOpen)
            HStack(spacing: 2) {
                let stars = Int((product.averageRating ?? 0).rounded())
                ForEach(0..<5, id: \.self) { MauiImage($0 < stars ? "star" : "star_gray").frame(width: 14, height: 14) }
                Text("(\(product.reviewCount ?? 0))").font(MauiFont.sf(13)).foregroundColor(Color(hex: 0x9C9C9C)).padding(.leading, 2)
            }
            .tappable(onOpen)
            if (product.stockQuantity ?? 0) > 0 {
                Button { onAdd() } label: {
                    HStack(spacing: 5) {
                        MauiImage("ic_basket", tint: MauiColor.red).frame(width: 20, height: 20)
                        Text(L.t("Cart")).font(MauiFont.sf(15, .medium)).foregroundColor(MauiColor.red)
                    }
                    .frame(maxWidth: .infinity).frame(height: 36).background(Color(hex: 0xF8ECEC)).clipShape(Capsule())
                }
                .buttonStyle(PressStyle()).accessibilityIdentifier("product-add")
            } else {
                Text(L.l("Tugagan", "Нет в наличии", "Out of stock")).font(MauiFont.sf(14)).foregroundColor(MauiColor.gray).frame(maxWidth: .infinity).frame(height: 36)
            }
        }
        .padding(8).background(Color.white).overlay(Rectangle().stroke(Color(hex: 0xE0E0E0), lineWidth: 0.5))
    }
}

/// 2-column product list with page loading, pull-to-refresh, an optional header, and the empty / error view.
struct ProductGrid<Header: View>: View {
    @ObservedObject var pager: Pager
    var empty: String
    var emptyView: AnyView? = nil
    var onRefresh: (() async -> Void)? = nil
    var spacing: CGFloat = 0
    @ViewBuilder var header: () -> Header
    @EnvironmentObject var state: AppState

    var body: some View {
        ScrollView {
            LazyVStack(spacing: 0) {
                header()
                LazyVGrid(columns: [GridItem(.flexible(), spacing: spacing), GridItem(.flexible(), spacing: spacing)], spacing: spacing) {
                    ForEach(pager.items) { p in
                        ProductCard(product: p, liked: pager.liked[p.id] == true,
                                    onOpen: { state.path.append(Route.product(p.id)) },
                                    onLike: { Task { await pager.toggleLike(p) } },
                                    onAdd: { Task { if let e = await state.addToCart(p.id, quantity: 1) { state.showToast(e) } } })
                            .onAppear { pager.appeared(p) }
                    }
                }
                .padding(.horizontal, 4).padding(.top, 10)
                if pager.loading { ProgressView().tint(MauiColor.red).frame(height: 80) }
                if !pager.loading && pager.items.isEmpty {
                    if let emptyView, pager.error == nil { emptyView }
                    else { EmptyStateView(text: pager.error ?? empty, action: pager.error == nil ? nil : L.t("CatalogRetry")) { Task { await pager.reset() } }.frame(height: 260) }
                }
            }
            .padding(.bottom, 8)
        }
        .refreshable { Haptics.like(); let work = onRefresh; await Task { if let work { await work() } else { await pager.reset() } }.value }
    }
}

struct EmptyStateView: View {
    let text: String
    var action: String? = nil
    var onAction: (() -> Void)? = nil
    var body: some View {
        VStack(spacing: 12) {
            Text(text).font(MauiFont.sf(15)).foregroundColor(MauiColor.gray).multilineTextAlignment(.center)
            if let action, let onAction { Button(action, action: onAction).font(MauiFont.sf(16, .semibold)).foregroundColor(MauiColor.red) }
        }
        .padding(32).frame(maxWidth: .infinity)
    }
}

/// MAUI QuantitySelectorView: #F6F7F9 pill (radius 16), white 40 × 40 − / + boxes (border #D7D7D7), grey number 20; capped at the stock.
struct QuantitySelector: View {
    let value: Int
    let max: Int
    let onChange: (Int) -> Void
    var onLimit: () -> Void = {}
    var body: some View {
        HStack(spacing: 0) {
            step(plus: false) { if value > 1 { onChange(value - 1) } }
            Text("\(value)").font(MauiFont.sf(20)).foregroundColor(MauiColor.gray).frame(width: 44)
            step(plus: true) { if max <= 0 || value < max { onChange(value + 1) } else { onLimit() } }
        }
        .padding(6).background(Color(hex: 0xF6F7F9)).clipShape(RoundedRectangle(cornerRadius: 16))
    }
    private func step(plus: Bool, _ action: @escaping () -> Void) -> some View {
        Button { Haptics.like(); action() } label: {
            ZStack {
                RoundedRectangle(cornerRadius: 11).fill(.white)
                RoundedRectangle(cornerRadius: 11).stroke(Color(hex: 0xD7D7D7), lineWidth: 1.5)
                Capsule().fill(MauiColor.gray).frame(width: 22, height: 2)
                if plus { Capsule().fill(MauiColor.gray).frame(width: 2, height: 22) }
            }
            .frame(width: 40, height: 40)
        }
        .buttonStyle(PressStyle())
        .accessibilityIdentifier(plus ? "qty-plus" : "qty-minus")
    }
}

/// Green full-width button of the review / question pages.
struct GreenButton: View {
    let text: String
    let action: () -> Void
    var body: some View {
        Button { Haptics.click(); action() } label: {
            Text(text).font(MauiFont.sf(18, .medium)).foregroundColor(.white).frame(maxWidth: .infinity).frame(height: 52).background(MauiColor.green).clipShape(RoundedRectangle(cornerRadius: 8))
        }
        .buttonStyle(PressStyle())
    }
}

/// MAUI SearchBarView: #F7F9FB pill (60 high), search icon, grey "Qidirish", a divider and the filter icon.
struct MauiSearchBar: View {
    let onTap: () -> Void
    var body: some View {
        Button(action: onTap) {
            HStack(spacing: 10) {
                MauiImage("ic_serach").frame(width: 24, height: 24)
                Text(L.t("Search")).font(MauiFont.sf(17)).foregroundColor(MauiColor.gray)
                Spacer()
                Color(hex: 0xD9D9D9).frame(width: 1, height: 40)
                MauiImage("ic_filter2").frame(width: 24, height: 24)
            }
            .padding(.horizontal, 20).frame(height: 60).background(Color(hex: 0xF7F9FB)).clipShape(Capsule())
        }
        .buttonStyle(PressStyle())
    }
}

/// Page title row for pages inside the navigation stack (back arrow when a page can go back).
struct PageScaffold<Content: View>: View {
    let title: String
    var back = true
    @ViewBuilder let content: () -> Content
    @Environment(\.dismiss) private var dismiss
    var body: some View {
        VStack(spacing: 0) {
            PageHeader(title: title, onBack: back ? { dismiss() } : nil).padding(.horizontal, 6).padding(.vertical, 4)
            content().frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .background(Color.white.ignoresSafeArea())
        .navigationBarHidden(true)
    }
}

/// Press feedback like Android's ripple: the item dims and shrinks a little while the finger is on it.
struct PressStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .opacity(configuration.isPressed ? 0.6 : 1)
            .scaleEffect(configuration.isPressed ? 0.97 : 1)
            .animation(.easeOut(duration: 0.12), value: configuration.isPressed)
    }
}

extension View {
    /// A tappable area with the press effect and (optionally) a vibration.
    func tappable(haptic: (() -> Void)? = nil, _ action: @escaping () -> Void) -> some View {
        Button { haptic?(); action() } label: { self.contentShape(Rectangle()) }.buttonStyle(PressStyle())
    }
}

/// iOS's swipe from the left edge to go back stops working when the navigation bar is hidden (every Ninimum page draws
/// its own header). `SwipeBackEnabler` finds the live navigation controller and turns the swipe back on, except where a
/// page blocks it (the Payme page leaves its own way).
final class SwipeBackDelegate: NSObject, UIGestureRecognizerDelegate {
    static let shared = SwipeBackDelegate()
    weak var nav: UINavigationController?
    func gestureRecognizerShouldBegin(_ g: UIGestureRecognizer) -> Bool { (nav?.viewControllers.count ?? 0) > 1 && !SwipeBack.blocked }
    func gestureRecognizer(_ g: UIGestureRecognizer, shouldRecognizeSimultaneouslyWith other: UIGestureRecognizer) -> Bool { false }
}

struct SwipeBackEnabler: UIViewControllerRepresentable {
    final class Probe: UIViewController {
        override func viewDidAppear(_ animated: Bool) { super.viewDidAppear(animated); hook() }
        override func didMove(toParent parent: UIViewController?) { super.didMove(toParent: parent); DispatchQueue.main.async { self.hook() } }
        func hook() {
            guard let nav = navigationController, let g = nav.interactivePopGestureRecognizer else { return }
            SwipeBackDelegate.shared.nav = nav
            g.delegate = SwipeBackDelegate.shared
            g.isEnabled = true
        }
    }
    func makeUIViewController(context: Context) -> Probe { Probe() }
    func updateUIViewController(_ vc: Probe, context: Context) { DispatchQueue.main.async { vc.hook() } }
}

extension View {
    /// Put on every page inside the navigation stack so the edge swipe works there.
    func swipeBackEnabled() -> some View { background(SwipeBackEnabler().frame(width: 0, height: 0)) }
}

enum SwipeBack { static var blocked = false }

extension View {
    /// Swipe from the left edge to the right runs `action` (pages shown full screen, and the Payme page).
    func edgeSwipe(_ action: @escaping () -> Void) -> some View {
        overlay(alignment: .leading) {
            Color.clear.frame(width: 22).contentShape(Rectangle())
                .gesture(DragGesture(minimumDistance: 15).onEnded { g in
                    if g.translation.width > 70 && abs(g.translation.height) < 120 { Haptics.click(); action() }
                })
        }
    }
}
