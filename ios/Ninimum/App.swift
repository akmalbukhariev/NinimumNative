import SwiftUI

@main
struct NinimumApp: App {
    @StateObject private var state = AppState.shared
    var body: some Scene {
        WindowGroup {
            RootView().environmentObject(state)
                .preferredColorScheme(.light)
        }
    }
}

/// Pages opened on top of the shop (Android routes).
enum Route: Hashable {
    case search
    case product(Int64)
    case reviews(Int64)
    case questions(Int64)
    case list(Int64, String)
    case checkout
    case payment(String, Int64)
    case orders(Int64)
    case tariffs, myTariff, invite, language, password, phone, deleteAccount
}

/// Launch (MAUI AppEntryShell): first run → Hudud/Til page; saved sign-in → automatic sign-in; otherwise the shop as a guest.
struct RootView: View {
    @EnvironmentObject var state: AppState
    @State private var stage: Stage = .start
    enum Stage { case start, firstLaunch, onboarding, shop }

    var body: some View {
        ZStack {
            switch stage {
            case .start: StartView()
            case .firstLaunch: FirstLaunchView { stage = .onboarding }.id(state.language)
            case .onboarding: OnboardingView { Language.firstRun = false; stage = .shop }.id(state.language)
            case .shop:
                NavigationStack(path: $state.path) {
                    MainView()
                        .modifier(MaintenanceCheck())
                        .swipeBackEnabled()
                        .navigationDestination(for: Route.self) { RouteView(route: $0).swipeBackEnabled() }
                }
                .fullScreenCover(isPresented: $state.showLogin) { LoginFlow().environmentObject(state) }
                // A language change redraws every screen with the new texts; the open page, tab and sign-in stay as they are.
                .id(state.language)
            }
            FlashBox(kind: state.flash).allowsHitTesting(false)
            if let toast = state.toast {
                VStack { Spacer(); Text(toast).font(MauiFont.sf(15)).foregroundColor(.white).multilineTextAlignment(.center)
                    .padding(.horizontal, 18).padding(.vertical, 12).background(Color.black.opacity(0.8)).clipShape(Capsule()).padding(.bottom, 90).padding(.horizontal, 24) }
                    .allowsHitTesting(false).transition(.opacity)
            }
        }
        .task { await start() }
    }

    private func start() async {
        guard stage == .start else { return }
        Language.followPhoneSetting()
        if state.language != Language.current { state.language = Language.current }
        if Language.firstRun { stage = .firstLaunch; return }
        if let saved = Session.saved() {
            if case .signedIn(let user, _) = await Auth.login(phone: saved.phone, password: saved.password, deviceToken: saved.deviceToken) {
                Session.signedIn(phone: saved.phone, password: saved.password, deviceToken: user.deviceToken)
                state.signedIn(user)
            }
        } else {
            await state.refreshTariff()
        }
        stage = .shop   // signed in or guest: the shop opens either way (guests sign in when they need to)
    }
}

/// White page with the logo while the app starts.
struct StartView: View {
    var body: some View { ZStack { Color.white.ignoresSafeArea(); MauiImage("logo").frame(width: 130, height: 130) } }
}

/// Pages that later steps fill in show a short note meanwhile.
struct RouteView: View {
    let route: Route
    var body: some View {
        switch route {
        case .search: SearchView()
        case .product(let id): ProductView(id: id).id(id)
        case .reviews(let id): ReviewsView(id: id)
        case .questions(let id): QuestionsView(id: id)
        case .list(let id, let title): ProductListView(categoryId: id, title: title)
        case .checkout: CheckoutView()
        case .payment(let kind, let id): PaymentView(kind: kind, id: id)
        case .orders(let id): OrdersView(openOrderId: id)
        case .tariffs: TariffsView()
        case .myTariff: MyTariffView()
        case .invite: InviteView()
        case .password: ChangePasswordView()
        case .phone: ChangePhoneView()
        case .deleteAccount: DeleteAccountView()
        default: ComingSoonView()
        }
    }
}

struct ComingSoonView: View {
    @Environment(\.dismiss) private var dismiss
    var body: some View {
        VStack(spacing: 16) {
            PageHeader(title: "Ninimum", onBack: { dismiss() })
            Spacer()
            MauiImage("logo").frame(width: 90, height: 90)
            GrayText(L.l("Bu sahifa tez orada qo‘shiladi.", "Эта страница скоро появится.", "This page is coming soon."))
            Spacer()
        }
        .padding(20).navigationBarHidden(true)
    }
}
