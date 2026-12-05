import SwiftUI

/**
 * MAUI MainPage: fixed header (location icon, "Hudud" / "Qashqadaryo"), then a scrolling list whose header holds the
 * search bar and the banner carousel; products 2 per row.
 */
struct HomeTab: View {
    @EnvironmentObject var state: AppState
    @StateObject private var pager = Pager { await Shop.products(AppState.shared.userId, categoryId: nil, offset: $0) }
    @State private var banners: [Banner] = []

    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 10) {
                MauiImage("ic_location").frame(width: 28, height: 28)
                VStack(alignment: .leading, spacing: 0) {
                    Text(L.t("Region")).font(MauiFont.sf(14, .medium)).foregroundColor(MauiColor.gray)
                    Text("Qashqadaryo").font(MauiFont.sf(18, .medium)).foregroundColor(Color(hex: 0x1B2735))
                }
                Spacer()
            }
            .padding(.horizontal, 16).padding(.vertical, 8)
            ProductGrid(pager: pager, empty: L.t("CatalogEmptyProducts"), onRefresh: { await load() }) {
                VStack(spacing: 20) {
                    MauiSearchBar { state.path.append(Route.search) }
                    if !banners.isEmpty { BannerCarousel(banners: banners) }
                }
                .padding(.horizontal, 8).padding(.top, 5).padding(.bottom, 2)
            }
        }
        .task { if pager.items.isEmpty || state.takeDirty(AppState.Pages.home) { await load() } }
    }

    private func load() async {
        banners = await Shop.banners().data?.items ?? []
        await pager.reset()
    }
}

/**
 * MAUI AdBannerView: red gradient cards (190 high, radius 30), white title, grey "Sotib olish" pill, picture right, dots below.
 * A banner with a picture uploaded in the web admin shows that picture instead (like the website).
 */
struct BannerCarousel: View {
    @EnvironmentObject var state: AppState
    let banners: [Banner]
    @State private var page = 0
    private let timer = Timer.publish(every: 4, on: .main, in: .common).autoconnect()

    /// Pictures from the web admin are 1240 × 340; when every banner has one, the strip keeps that shape (nothing cut off, like the website).
    private var allPictures: Bool { banners.allSatisfy { !($0.bannerImage ?? "").isEmpty } }
    private var height: CGFloat { allPictures ? (UIScreen.main.bounds.width - 20) * 340 / 1240 : 190 }

    var body: some View {
        VStack(spacing: 0) {
            TabView(selection: $page) {
                ForEach(banners.indices, id: \.self) { i in card(banners[i]).tag(i).padding(.horizontal, 2) }
            }
            .tabViewStyle(.page(indexDisplayMode: .never)).frame(height: height)
            HStack(spacing: 10) {
                ForEach(banners.indices, id: \.self) { i in
                    Capsule().fill(i == page ? MauiColor.red : Color(hex: 0xDADADA)).frame(width: i == page ? 30 : 12, height: 12)
                }
            }
            .padding(.horizontal, 10).padding(.top, 6).background(Color.white).clipShape(RoundedRectangle(cornerRadius: 10)).offset(y: allPictures ? 2 : -18)
            .animation(.easeInOut, value: page)
        }
        .frame(height: height + (allPictures ? 22 : 10))
        .onReceive(timer) { _ in if banners.count > 1 { withAnimation { page = (page + 1) % banners.count } } }
    }

    @ViewBuilder private func card(_ b: Banner) -> some View {
        if let art = b.bannerImage, !art.isEmpty {
            RemoteImage(path: art, fill: true).frame(maxWidth: .infinity).frame(height: height).clipShape(RoundedRectangle(cornerRadius: allPictures ? 16 : 30))
                .tappable { if let id = b.productId { state.path.append(Route.product(id)) } }
        } else {
            HStack(spacing: 10) {
                VStack(alignment: .leading, spacing: 16) {
                    Text(b.shortDescription ?? b.name ?? "").font(MauiFont.sf(21, .bold)).foregroundColor(.white).lineLimit(3)
                    Button { Task { await buy(b) } } label: {
                        Text(L.t("Buy")).font(MauiFont.sf(17, .bold)).foregroundColor(Color(hex: 0x252B33)).padding(.horizontal, 14).padding(.vertical, 6).background(Color(hex: 0xF2F2F2)).clipShape(Capsule())
                    }.buttonStyle(PressStyle())
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                RemoteImage(path: b.imageUrl).frame(width: 145, height: 165)
            }
            .padding(.leading, 24).padding(.trailing, 16).frame(height: 190)
            .background(LinearGradient(colors: [Color(hex: 0xFF4747), Color(hex: 0xFF666F)], startPoint: .topLeading, endPoint: .bottomTrailing))
            .clipShape(RoundedRectangle(cornerRadius: 30))
            .tappable { if let id = b.productId { state.path.append(Route.product(id)) } }
        }
    }

    /// "Sotib olish": straight to checkout with this product (MAUI OnPurchaseBanner).
    private func buy(_ b: Banner) async {
        guard state.requireLogin(), let id = b.productId, let p = await Shop.product(state.userId, id).data else { return }
        state.startCheckout([(p, 1)])
    }
}

extension AppState {
    /// Prepares the checkout for these products (buy now / banner / cart) and opens it. Prices: tariff price when a tariff is active.
    func startCheckout(_ lines: [(Product, Int)], fromCart: Bool = false) {
        let u = user
        checkout = Checkout(lines: lines.map { p, q in CheckoutLine(product: p, quantity: q, price: hasTariff && p.tariffPriceInt > 0 ? p.tariffPriceInt : p.priceInt) },
                            address: u?.address ?? "", latitude: u?.latitude, longitude: u?.longitude,
                            subscriptionId: hasTariff ? subscription?.subscriptionId : nil, fromCart: fromCart)
        path.append(Route.checkout)
    }
}

/**
 * MAUI CategoryPage: header "Kategoriyalar"; left column (110 wide, #F3F4F6) with every category (selected = white,
 * red bold); right: selected name (20 bold), its sub-categories as 94-wide tiles, products 2 per row (picture 100,
 * name, red "12 000 so’m").
 */
struct CatalogTab: View {
    @EnvironmentObject var state: AppState
    @State private var all: [Category]?
    @State private var failed = false
    @State private var selected: Category?
    @State private var products: [Product] = []
    @State private var loadingProducts = false
    @State private var end = false

    var body: some View {
        VStack(spacing: 0) {
            PageHeader(title: L.t("CatalogTitle")).padding(.vertical, 4)
            HStack(spacing: 0) {
                ScrollView {
                    LazyVStack(spacing: 0) {
                        ForEach(all ?? []) { c in
                            let on = c.categoryId == selected?.categoryId
                            Button { select(c) } label: {
                                Text(c.name(state.language)).font(MauiFont.sf(14, on ? .bold : .medium)).foregroundColor(on ? MauiColor.red : MauiColor.title)
                                    .multilineTextAlignment(.leading).frame(maxWidth: .infinity, minHeight: 66, alignment: .leading)
                                    .padding(.horizontal, 10).background(on ? Color.white : Color(hex: 0xF3F4F6))
                            }.buttonStyle(PressStyle()).accessibilityIdentifier("category")
                        }
                    }
                }
                .frame(width: 110).background(Color(hex: 0xF3F4F6))
                ScrollView {
                    VStack(alignment: .leading, spacing: 12) {
                        if let sel = selected {
                            Text(sel.name(state.language)).font(MauiFont.sf(20, .bold)).foregroundColor(MauiColor.title)
                            if let img = sel.categoryImageUrl, !img.isEmpty { RemoteImage(path: img).frame(width: 96, height: 96) }
                            let children = (all ?? []).filter { $0.parentId == sel.categoryId && $0.categoryId != sel.categoryId }
                            if !children.isEmpty {
                                LazyVGrid(columns: [GridItem(.adaptive(minimum: 86), spacing: 4)], spacing: 8) {
                                    ForEach(children) { ch in
                                        Button { select(ch) } label: {
                                            VStack(spacing: 6) {
                                                RemoteImage(path: ch.categoryImageUrl).frame(height: 70).frame(maxWidth: .infinity)
                                                Text(ch.name(state.language)).font(MauiFont.sf(13)).foregroundColor(MauiColor.title).multilineTextAlignment(.center).lineLimit(3)
                                            }.padding(4)
                                        }.buttonStyle(PressStyle())
                                    }
                                }
                            }
                        }
                        if failed {
                            Text(L.t("CatalogLoadError")).font(MauiFont.sf(14)).foregroundColor(Color(hex: 0x666666))
                            MauiButton(text: L.t("CatalogRetry")) { Task { await loadCategories() } }
                        }
                        if !loadingProducts && products.isEmpty && selected != nil {
                            Text(L.t("CatalogEmptyProducts")).font(MauiFont.sf(14)).foregroundColor(Color(hex: 0x777777)).padding(.vertical, 20)
                        }
                        LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 12) {
                            ForEach(products) { p in
                                Button { state.path.append(Route.product(p.id)) } label: {
                                    VStack(spacing: 6) {
                                        RemoteImage(path: p.firstImage).frame(height: 100).frame(maxWidth: .infinity)
                                        Text(p.name ?? "").font(MauiFont.sf(14)).foregroundColor(MauiColor.title).multilineTextAlignment(.center).lineLimit(2)
                                        Text(num(p.priceInt) + " so’m").font(MauiFont.sf(13, .bold)).foregroundColor(MauiColor.red)
                                    }
                                    .padding(.horizontal, 4).padding(.bottom, 12)
                                }
                                .buttonStyle(PressStyle())
                                .onAppear { if p.id == products.last?.id { Task { await moreProducts() } } }
                            }
                        }
                        if all == nil || loadingProducts { ProgressView().tint(MauiColor.red).frame(maxWidth: .infinity).padding(20) }
                    }
                    .padding(.horizontal, 12).padding(.vertical, 16)
                }
            }
        }
        .task { if all == nil { await loadCategories() } }
    }

    private func loadCategories() async {
        let r = await Shop.categories()
        failed = !r.ok
        all = (r.data?.items ?? []).filter { $0.categoryId > 0 }
        if selected == nil, let first = all?.first { select(first) }
    }

    private func select(_ c: Category) {
        selected = c; products = []; end = false
        Task { await moreProducts() }
    }

    private func moreProducts() async {
        guard !loadingProducts, !end, let c = selected else { return }
        loadingProducts = true
        let r = await Shop.products(state.userId, categoryId: c.categoryId, offset: products.count)
        if c.categoryId == selected?.categoryId {
            let page = r.data?.items ?? []
            let known = Set(products.map(\.id))
            products += page.filter { !known.contains($0.id) }
            if page.count < Shop.page { end = true }
        }
        loadingProducts = false
    }
}

/// Products of one category (opened from a sub-category link).
struct ProductListView: View {
    let categoryId: Int64
    let title: String
    @StateObject private var pager: Pager
    init(categoryId: Int64, title: String) {
        self.categoryId = categoryId; self.title = title
        _pager = StateObject(wrappedValue: Pager { await Shop.products(AppState.shared.userId, categoryId: categoryId, offset: $0) })
    }
    var body: some View {
        PageScaffold(title: title) {
            ProductGrid(pager: pager, empty: L.t("CatalogEmptyProducts")) { EmptyView() }
        }
        .task { if pager.items.isEmpty { await pager.reset() } }
    }
}

/// MAUI FavoritePage: header without back button, 24 gap, product grid; empty: title 21 + grey hint 16.
struct FavoritesTab: View {
    @EnvironmentObject var state: AppState
    @StateObject private var pager = Pager { await Shop.favorites(AppState.shared.userId, offset: $0) }
    var body: some View {
        VStack(spacing: 0) {
            PageHeader(title: L.t("FavoritesTitle")).padding(.vertical, 4)
            ProductGrid(pager: pager, empty: "", emptyView: AnyView(
                VStack(spacing: 10) {
                    Text(L.t("YourFavoritesListIsEmpty")).font(MauiFont.sf(21, .medium)).foregroundColor(MauiColor.title).multilineTextAlignment(.center)
                    Text(L.t("SaveProductsYouLikeWithTheHeartIcon")).font(MauiFont.sf(16)).foregroundColor(MauiColor.gray).multilineTextAlignment(.center)
                }.padding(.horizontal, 20).padding(.top, 90)
            )) { EmptyView() }
            .padding(.top, 14)
        }
        .task { _ = state.takeDirty(AppState.Pages.favorites); await pager.reset() }
    }
}

/**
 * MAUI SearchPage: "Qidiruv" header, pill input (search icon, filter icon), recent searches as rounded chips; while typing,
 * matching history lines; results as product cards 2 per row with 10 spacing; the filter sheet (price from/to, sort, "Filtrlash").
 */
struct SearchView: View {
    @EnvironmentObject var state: AppState
    @Environment(\.dismiss) private var dismiss
    @AppStorage("search_history") private var historyText = ""
    @State private var text = ""
    @State private var query = ""
    @State private var sort = ""
    @State private var minPrice = ""
    @State private var maxPrice = ""
    @State private var filterOpen = false
    @State private var debounce: Task<Void, Never>?
    @State private var results: [Product] = []
    @State private var liked: [Int64: Bool] = [:]
    @State private var loading = false
    @State private var end = false

    private var history: [String] { historyText.split(separator: "\n").map(String.init).filter { !$0.isEmpty } }

    var body: some View {
        VStack(spacing: 24) {
            PageHeader(title: L.t("SearchTitle"), onBack: { dismiss() })
            MauiInput(text: $text, title: L.t("SearchForAProduct"), leftIcon: "ic_serach", rightIcon: "ic_filter", onRightIcon: { filterOpen = true }, onSubmit: { run(text) })
            if text.trimmingCharacters(in: .whitespaces).isEmpty {
                VStack(alignment: .leading, spacing: 12) {
                    Text(L.t("RecentSearches")).font(MauiFont.sf(17, .medium)).foregroundColor(MauiColor.title)
                    if history.isEmpty { Text(L.t("NoRecentSearchesYet")).font(MauiFont.sf(14)).foregroundColor(MauiColor.gray) }
                    else {
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 10) {
                                ForEach(history, id: \.self) { h in
                                    Button { run(h) } label: { Text(h).font(MauiFont.sf(14)).foregroundColor(MauiColor.title).padding(.horizontal, 12).padding(.vertical, 7).overlay(Capsule().stroke(Color(hex: 0xDADADA))) }.buttonStyle(PressStyle())
                                }
                            }
                        }
                    }
                    Spacer()
                }
                .padding(.horizontal, 10).frame(maxWidth: .infinity, alignment: .leading)
            } else if query.isEmpty {
                List {
                    ForEach(history.filter { $0.localizedCaseInsensitiveContains(text.trimmingCharacters(in: .whitespaces)) }, id: \.self) { h in
                        HStack {
                            MauiImage("ic_serach").frame(width: 20, height: 20)
                            Text(h).font(MauiFont.sf(14, .bold)).foregroundColor(MauiColor.title)
                            Spacer()
                            Button { remove(h) } label: { Text("✕").foregroundColor(MauiColor.gray) }.buttonStyle(.borderless)
                        }
                        .tappable { run(h) }
                    }
                }
                .listStyle(.plain)
            } else {
                ScrollView {
                    LazyVGrid(columns: [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)], spacing: 10) {
                        ForEach(results) { p in
                            ProductCard(product: p, liked: liked[p.id] == true,
                                        onOpen: { save(query); state.path.append(Route.product(p.id)) },
                                        onLike: { Task { if let v = await state.toggleFavorite(p.id, liked: liked[p.id] == true) { liked[p.id] = v } } },
                                        onAdd: { Task { if let e = await state.addToCart(p.id, quantity: 1) { state.showToast(e) } } })
                                .onAppear { if p.id == results.last?.id { Task { await more() } } }
                        }
                    }
                    .padding(.horizontal, 10).padding(.vertical, 10)
                    if loading { ProgressView().tint(MauiColor.red).frame(height: 80) }
                    if !loading && results.isEmpty { Text(L.l("Hech narsa topilmadi", "Ничего не найдено", "Nothing found")).foregroundColor(MauiColor.gray).padding(20) }
                }
                .scrollDismissesKeyboard(.immediately)
            }
        }
        .padding(.horizontal, 10).padding(.top, 20)
        .background(Color.white.ignoresSafeArea()).navigationBarHidden(true)
        .onChange(of: text) { v in
            debounce?.cancel()
            debounce = Task {
                try? await Task.sleep(nanoseconds: 600_000_000)
                if Task.isCancelled { return }
                let t = v.trimmingCharacters(in: .whitespaces)
                if t.isEmpty { query = "" } else if t != query { query = t; await restart() }
            }
        }
        .sheet(isPresented: $filterOpen) { ScrollView { filterSheet }.presentationDetents([.height(600), .large]).presentationDragIndicator(.visible) }
    }

    private var filterSheet: some View {
        VStack(alignment: .leading, spacing: 14) {
            Text(L.t("Price_c09bde")).font(MauiFont.sf(22, .medium)).foregroundColor(MauiColor.title)
            HStack(spacing: 12) {
                priceField($minPrice, hint: "64 000", unit: L.t("From"))
                priceField($maxPrice, hint: "71 000", unit: L.t("To"))
            }
            Text(L.t("Sort")).font(MauiFont.sf(22, .medium)).foregroundColor(MauiColor.title)
            ForEach([("cheap", "LowestPriceFirst"), ("expensive", "HighestPriceFirst"), ("newest", "NewestFirst"), ("oldest", "OldestFirst")], id: \.0) { k, t in
                Button { sort = sort == k ? "" : k } label: {
                    HStack(spacing: 14) {
                        Circle().stroke(sort == k ? Color(hex: 0x21C940) : MauiColor.gray, lineWidth: 2).frame(width: 24, height: 24)
                            .overlay(Circle().fill(sort == k ? Color(hex: 0x21C940) : .clear).frame(width: 12, height: 12))
                        Text(L.t(t)).font(MauiFont.sf(17)).foregroundColor(MauiColor.title)
                    }.padding(.vertical, 6)
                }.buttonStyle(PressStyle())
            }
            MauiButton(text: L.t("Filter")) { filterOpen = false; if !text.isEmpty { run(text) } }.padding(.top, 24)
            Spacer()
        }
        .padding(.horizontal, 14).padding(.top, 26)
    }

    private func priceField(_ value: Binding<String>, hint: String, unit: String) -> some View {
        HStack {
            TextField("", text: value, prompt: Text(hint).foregroundColor(MauiColor.gray)).keyboardType(.numberPad).font(MauiFont.sf(17)).foregroundColor(MauiColor.gray)
                .onChange(of: value.wrappedValue) { v in let d = v.filter(\.isNumber); if d != v { value.wrappedValue = d } }
            Text(unit).font(MauiFont.sf(13)).foregroundColor(MauiColor.gray)
        }
        .padding(.horizontal, 20).frame(height: 60).background(Color(hex: 0xF7F8FB)).clipShape(Capsule())
    }

    private func run(_ q: String) {
        let t = q.trimmingCharacters(in: .whitespaces)
        guard !t.isEmpty else { return }
        text = t; query = t; save(t)
        UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
        Task { await restart() }
    }

    private func restart() async { results = []; liked = [:]; end = false; await more() }

    private func more() async {
        guard !loading, !end, !query.isEmpty else { return }
        loading = true
        let q = query
        let r = await Shop.search(state.userId, keyword: q, offset: results.count, minPrice: Double(minPrice), maxPrice: Double(maxPrice), sort: sort)
        if q == query {
            let page = r.data?.items ?? []
            for p in page { liked[p.id] = p.liked }
            let known = Set(results.map(\.id))
            results += page.filter { !known.contains($0.id) }
            if page.count < Shop.page { end = true }
        }
        loading = false
    }

    private func save(_ t: String) { historyText = ([t] + history.filter { $0.caseInsensitiveCompare(t) != .orderedSame }).prefix(10).joined(separator: "\n") }
    private func remove(_ h: String) { historyText = history.filter { $0 != h }.joined(separator: "\n") }
}
