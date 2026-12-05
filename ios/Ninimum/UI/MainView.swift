import SwiftUI

enum MainTab: Hashable { case home, catalog, search, favorites, cart, profile }

/// MAIN page: the selected tab's content and the MAUI AppTabBar (1 pt #E0E0E0 line, 56 high, 24 pt icons tinted red / grey, blue cart badge).
struct MainView: View {
    @EnvironmentObject var state: AppState

    var body: some View {
        VStack(spacing: 0) {
            Group {
                switch state.selectedTab {
                case .home, .search: HomeTab()
                case .catalog: CatalogTab()
                case .favorites: FavoritesTab()
                case .cart: CartTab()
                case .profile: ProfileTab()
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            Color(hex: 0xE0E0E0).frame(height: 1)
            HStack(spacing: 0) {
                tab(.home, "ic_home")
                tab(.catalog, "ic_categories")
                tab(.search, "ic_serach")
                tab(.favorites, "ic_favorite")
                tab(.cart, "ic_basket")
                tab(.profile, "ic_user")
            }
            .frame(height: 56).background(Color.white)
        }
        .background(Color.white.ignoresSafeArea())
        .navigationBarHidden(true)
    }

    private func tab(_ t: MainTab, _ icon: String) -> some View {
        Button {
            Haptics.click()
            if t == .search { state.path.append(Route.search); return }
            if [.favorites, .cart, .profile].contains(t) && !state.requireLogin() { return }
            state.selectedTab = t
        } label: {
            ZStack {
                MauiImage(icon, tint: state.selectedTab == t ? MauiColor.red : MauiColor.gray).frame(width: 24, height: 24)
                if t == .cart && state.cartCount > 0 {
                    Text(state.cartCount > 99 ? "99+" : "\(state.cartCount)").font(.system(size: 11, weight: .semibold)).foregroundColor(.white)
                        .padding(.horizontal, 4).frame(minWidth: 18, minHeight: 18).background(Capsule().fill(MauiColor.badge)).offset(x: 14, y: -11)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity).contentShape(Rectangle())
        }
        .buttonStyle(PressStyle())
        .accessibilityIdentifier("tab-\(t)")
    }
}

/// Tabs that the next step fills in.
struct TabPlaceholder: View {
    let title: String
    var body: some View {
        VStack(spacing: 14) {
            Spacer()
            MauiImage("logo").frame(width: 90, height: 90)
            Text(title).font(MauiFont.sf(22, .medium)).foregroundColor(MauiColor.title)
            GrayText(L.l("Bu bo‘lim keyingi bosqichda tayyor bo‘ladi.", "Этот раздел будет готов на следующем шаге.", "This section comes in the next step."))
            Spacer()
        }
        .padding(30)
    }
}

/// Server maintenance message (web admin → Sozlamalar → Ilova). The update prompt is left out until the app is in the App Store.
struct MaintenanceCheck: ViewModifier {
    @State private var config: AppConfig?
    func body(content: Content) -> some View {
        content
            .task { config = await Shop.appConfig().data }
            .alert(L.l("Texnik ishlar", "Технические работы", "Maintenance"), isPresented: Binding(get: { config?.maintenanceYn?.uppercased() == "Y" }, set: { _ in })) {
                Button(L.t("Ok")) { Task { config = await Shop.appConfig().data } }
            } message: {
                Text(config?.maintenanceMessage ?? L.l("Ilova vaqtincha ishlamayapti. Birozdan keyin qayta urinib ko‘ring.", "Приложение временно недоступно. Попробуйте позже.", "The app is temporarily unavailable. Please try later."))
            }
    }
}
