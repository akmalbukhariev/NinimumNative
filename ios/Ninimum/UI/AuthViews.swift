import SwiftUI

/// "Ninimum.uz" in red with a dark dot (MAUI login wordmark).
struct NinimumWordmark: View {
    var size: CGFloat = 36
    var body: some View {
        (Text("Ninimum").foregroundColor(MauiColor.red) + Text(".").foregroundColor(MauiColor.title) + Text("uz").foregroundColor(MauiColor.red))
            .font(.system(size: size, weight: .black))
    }
}

/// MAUI StartPage: logo 130, "Ninimum.uz", Hudud and Til fields, "Davom etish", version.
struct FirstLaunchView: View {
    @EnvironmentObject var state: AppState
    let onContinue: () -> Void
    @State private var langOpen = false
    var body: some View {
        let current = Language.all.first { $0.code == state.language } ?? Language.all[0]
        ZStack {
            Color.white.ignoresSafeArea()
            VStack(spacing: 0) {
                Spacer()
                MauiImage("logo").frame(width: 130, height: 130)
                Text("Ninimum.uz").font(.system(size: 36, weight: .black)).foregroundColor(.red).padding(.top, 20)
                MauiInput(text: .constant("Qashqadaryo"), title: L.t("Region_2bb95f"), readOnly: true).padding(.top, 30)
                MauiInput(text: .constant(current.name), title: L.t("Language_802fc1"), readOnly: true, middleImage: current.flag, onTap: { langOpen = true }).padding(.top, 12)
                MauiButton(text: L.t("Continue"), color: MauiColor.redButton, image: "right", action: onContinue).padding(.top, 40)
                Spacer()
                Text("v. " + (Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "")).font(MauiFont.sf(17)).foregroundColor(MauiColor.gray).padding(.bottom, 50)
            }
            .padding(.horizontal, 30)
            if langOpen {
                SelectionPopup(items: Language.all.map { ($0.name, $0.flag) }, onPick: { i in langOpen = false; state.setLanguage(Language.all[i].code) }, onDismiss: { langOpen = false })
            }
        }
    }
}

/// MAUI OnboardingPage: 4 red gradient cards (radius 30, 450 high), dots, grey description, "Boshlash" on the last card.
struct OnboardingView: View {
    let onFinish: () -> Void
    @State private var page = 0
    private var slides: [(title: String, big: String, desc: String, image: String)] {
        [(L.t("OnboardingDiscountTitle"), "15%", L.t("OnboardingDiscountDescription"), "onboarding_discount"),
         (L.t("OnboardingOfferTitle"), "50%", L.t("OnboardingOfferDescription"), "onboarding_offer"),
         (L.t("OnboardingBabyTitle"), L.t("OnboardingBabyBigText"), L.t("OnboardingBabyDescription"), "onboarding_baby"),
         (L.t("OnboardingOnlineTitle"), L.t("OnboardingOnlineBigText"), L.t("OnboardingOnlineDescription"), "onboarding_online")]
    }
    var body: some View {
        let s = slides
        VStack(spacing: 0) {
            HStack { Spacer(); Button(L.t("Skip"), action: onFinish).font(MauiFont.sf(16)).foregroundColor(Color(hex: 0xB7B7BC)) }.padding(.horizontal, 28).padding(.top, 10)
            TabView(selection: $page) {
                ForEach(s.indices, id: \.self) { i in
                    ZStack(alignment: .topLeading) {
                        LinearGradient(colors: [Color(hex: 0xFF4747), Color(hex: 0xFF5C56)], startPoint: .topLeading, endPoint: .bottomTrailing)
                        VStack(alignment: .leading, spacing: 10) {
                            Text(s[i].title).font(MauiFont.sf(20, .bold)).foregroundColor(.white)
                            Text(s[i].big).font(MauiFont.sf(52, .bold)).foregroundColor(.white).lineLimit(1).minimumScaleFactor(0.6)
                        }
                        .padding(.leading, 28).padding(.top, 32)
                        VStack { Spacer(); HStack { Spacer(); MauiImage(s[i].image).frame(width: 185, height: 185).padding(.trailing, 38).padding(.bottom, 18) } }
                    }
                    .frame(height: 450).clipShape(RoundedRectangle(cornerRadius: 30)).padding(.horizontal, 16).tag(i)
                }
            }
            .tabViewStyle(.page(indexDisplayMode: .never)).frame(height: 470).padding(.top, 28)
            HStack(spacing: 10) {
                ForEach(s.indices, id: \.self) { i in Capsule().fill(i == page ? MauiColor.red : Color(hex: 0xE3E3E6)).frame(width: i == page ? 24 : 8, height: 8) }
            }
            .padding(.top, 18).animation(.easeInOut, value: page)
            Text(s[page].desc).font(MauiFont.sf(17)).foregroundColor(Color(hex: 0x9C9CA3)).multilineTextAlignment(.center).lineLimit(3).padding(.horizontal, 38).padding(.top, 24)
            Spacer()
            if page == s.count - 1 { MauiButton(text: L.t("Start"), color: MauiColor.redButton, image: "right", action: onFinish).padding(.horizontal, 24).padding(.bottom, 24) }
        }
        .background(Color.white.ignoresSafeArea())
    }
}

/// Sign-in pages shown over the shop for a guest (login → authorization → registration, forgot password).
struct LoginFlow: View {
    @State private var path = NavigationPath()
    enum Page: Hashable { case authorization, register(String, String), forgot(String) }
    var body: some View {
        NavigationStack(path: $path) {
            LoginView(path: $path)
                .swipeBackEnabled()
                .navigationDestination(for: Page.self) { page in
                    Group {
                        switch page {
                        case .authorization: AuthorizationView(path: $path)
                        case .register(let phone, let code): RegisterView(phone: phone, code: code)
                        case .forgot(let phone): ForgotPasswordView(phone: phone)
                        }
                    }
                    .swipeBackEnabled()
                }
        }
    }
}

private func loginError(_ code: String, _ message: String?) -> String {
    switch code {
    case "PASSWORD_IS_NOT_MATCHED": return L.t("IncorrectPassword")
    case "USER_NOT_EXIST": return L.t("UserNotFound")
    case NETWORK_ERROR: return L.t("NoInternetConnection")
    default: return message ?? L.t("AnErrorOccurred")
    }
}

/// MAUI LoginPage: logo, "Ninimum.uz", grey text, phone and password pills, red "Parolni unutdingizmi?", red "Kirish", green "Ro‘yxatdan o‘tish".
struct LoginView: View {
    @EnvironmentObject var state: AppState
    @Environment(\.dismiss) private var dismiss
    @Binding var path: NavigationPath
    @State private var phone = ""
    @State private var password = ""
    @State private var busy = false
    @State private var sms = false
    @State private var smsError: String?
    @State private var alert: AlertMessage?

    var body: some View {
        ZStack {
            ScrollView {
                VStack(spacing: 24) {
                    HStack { Button { dismiss() } label: { Text("✕").font(MauiFont.sf(24)).foregroundColor(MauiColor.gray) }; Spacer() }
                    VStack(spacing: 20) { MauiImage("logo").frame(width: 130, height: 130); NinimumWordmark() }
                    GrayText(L.t("AllAppFeaturesAreAvailableOnlyToRegistered"), size: 15)
                    VStack(spacing: 14) {
                        MauiInput(text: $phone, title: L.t("PhoneNumber"), required: true, leftIcon: "ic_phone", keyboard: .phonePad)
                        MauiInput(text: $password, title: L.t("Password"), required: true, leftIcon: "ic_lock", password: true)
                    }
                    HStack { Button(L.t("ForgotYourPassword")) { path.append(LoginFlow.Page.forgot(phone)) }.font(MauiFont.sf(17)).foregroundColor(MauiColor.red); Spacer() }
                    MauiButton(text: L.t("SignIn"), image: "right") { Task { await signIn() } }
                    GrayText(L.t("IfYouHaveNotRegisteredYet"))
                    MauiButton(text: L.t("Register"), color: MauiColor.green) { path.append(LoginFlow.Page.authorization) }
                }
                .padding(.horizontal, 30).padding(.top, 20).padding(.bottom, 40)
            }
            .scrollDismissesKeyboard(.interactively)
            MauiLoading(show: busy)
            if sms {
                SmsCodePopup(error: smsError, onConfirm: { code in Task { await confirm(code) } },
                             onResend: { Task { _ = await Auth.login(phone: phone, password: password) } }, onDismiss: { sms = false })
            }
        }
        .background(Color.white.ignoresSafeArea()).navigationBarHidden(true).mauiAlert($alert)
    }

    private func signIn() async {
        if phone.trimmingCharacters(in: .whitespaces).isEmpty { alert = AlertMessage(title: L.t("Error"), text: L.t("EnterPhoneNumber")); return }
        if password.isEmpty { alert = AlertMessage(title: L.t("Error"), text: L.t("PleaseEnterPassword")); return }
        busy = true; defer { busy = false }
        switch await Auth.login(phone: phone, password: password, deviceToken: Session.deviceToken) {
        case .signedIn(let user, _): finish(user)
        case .smsSent: smsError = nil; sms = true
        case .failed(let code, let message): alert = AlertMessage(title: L.t("Error"), text: loginError(code, message))
        }
    }

    private func confirm(_ code: String) async {
        guard code.count == 4 else { smsError = L.t("IncorrectCode"); return }
        busy = true; defer { busy = false }
        switch await Auth.login(phone: phone, password: password, smsCode: code) {
        case .signedIn(let user, _): sms = false; finish(user)
        case .failed(_, let message): smsError = message ?? L.t("IncorrectCode")
        case .smsSent: smsError = L.t("IncorrectCode")
        }
    }

    private func finish(_ user: UserDto) {
        Session.signedIn(phone: PhoneNumbers.normalize(phone), password: password, deviceToken: user.deviceToken)
        state.signedIn(user)
        state.showLogin = false
    }
}

/// MAUI AuthorizationPage: phone → "Yuborish" → SMS code popup → registration page.
struct AuthorizationView: View {
    @Environment(\.dismiss) private var dismiss
    @Binding var path: NavigationPath
    @State private var phone = ""
    @State private var busy = false
    @State private var sms = false
    @State private var smsError: String?
    @State private var alert: AlertMessage?

    var body: some View {
        ZStack {
            ScrollView {
                VStack(spacing: 24) {
                    PageHeader(title: L.t("Authorization"), onBack: { dismiss() })
                    GrayText(L.t("PleaseEnterYourPhoneNumber"))
                    MauiInput(text: $phone, title: L.t("PhoneNumber"), required: true, leftIcon: "ic_phone", keyboard: .phonePad)
                    MauiButton(text: L.t("Send"), image: "right") { Task { await send() } }
                    GrayText(L.t("YouCanUseThePlatformWithThisPhone"))
                }
                .padding(.leading, 20).padding(.trailing, 30).padding(.top, 20).padding(.bottom, 50)
            }
            MauiLoading(show: busy)
            if sms {
                SmsCodePopup(error: smsError, onConfirm: { code in Task { await check(code) } }, onResend: { Task { _ = await Auth.sendCode(phone) } }, onDismiss: { sms = false })
            }
        }
        .background(Color.white.ignoresSafeArea()).navigationBarHidden(true).mauiAlert($alert)
    }

    private func send() async {
        guard PhoneNumbers.isValid(phone) else { alert = AlertMessage(title: L.t("Error"), text: L.t("InvalidPhoneNumberExample901234567")); return }
        busy = true; defer { busy = false }
        let r = await Auth.sendCode(phone)
        if r.ok { smsError = nil; sms = true } else { alert = AlertMessage(title: L.t("Error"), text: r.message ?? L.t("SMSWasNotSent")) }
    }

    private func check(_ code: String) async {
        busy = true; defer { busy = false }
        let r = await Auth.checkCode(phone, code)
        if r.ok { sms = false; path.append(LoginFlow.Page.register(PhoneNumbers.normalize(phone), code)) }
        else { smsError = r.message ?? L.t("IncorrectCode") }
    }
}

/// MAUI RegisterPage: Ism*, Familiya, Manzil* (map), Parol*, Parol takroriy*, promo code (promo period), agreement tick, "Ro‘yxatdan o‘tish".
struct RegisterView: View {
    @EnvironmentObject var state: AppState
    @Environment(\.dismiss) private var dismiss
    let phone: String
    let code: String
    @State private var first = ""
    @State private var last = ""
    @State private var password = ""
    @State private var repeatPassword = ""
    @State private var promo = ""
    @State private var agree = false
    @State private var address: PickedAddress?
    @State private var picking = false
    @State private var busy = false
    @State private var alert: AlertMessage?
    @State private var welcome: String?

    var body: some View {
        ZStack {
            VStack(spacing: 0) {
                PageHeader(title: L.t("Register"), onBack: { dismiss() }).frame(height: 50)
                ScrollView {
                    VStack(spacing: 20) {
                        GrayText(L.t("ToUseAllFeaturesOfThisAppPlease"))
                        MauiInput(text: $first, title: L.t("FirstName_231ae8"), required: true, leftIcon: "ic_user")
                        MauiInput(text: $last, title: L.t("LastName_f40b4b"), leftIcon: "ic_user")
                        MauiInput(text: .constant(address?.address ?? ""), title: L.t("Address"), required: true, leftIcon: "ic_location", readOnly: true, onTap: { picking = true })
                        MauiInput(text: $password, title: L.t("Password"), required: true, leftIcon: "ic_lock", password: true)
                        MauiInput(text: $repeatPassword, title: L.t("RepeatPassword_b7aca1"), required: true, leftIcon: "ic_lock", password: true)
                        if state.promoMode {
                            MauiInput(text: $promo, title: L.l("Promo kod (ixtiyoriy)", "Промокод (необязательно)", "Promo code (optional)"), leftIcon: "ic_user")
                                .onChange(of: promo) { v in let u = v.uppercased().trimmingCharacters(in: .whitespaces); if u != v { promo = u } }
                        }
                        Button { agree.toggle() } label: {
                            HStack(spacing: 12) {
                                MauiImage(agree ? "ic_check" : "ic_uncheck").frame(width: 24, height: 24).frame(width: 30)
                                Text(L.t("IConfirmThatAllEnteredInformationIsCorrect")).font(MauiFont.sf(17)).foregroundColor(MauiColor.title).multilineTextAlignment(.leading)
                                Spacer()
                            }
                        }.buttonStyle(PressStyle()).padding(.leading, 20)
                        MauiButton(text: L.t("Register"), image: "right") { Task { await register() } }
                        GrayText(L.t("EnteringAnotherPersonSInformationMayViolateThe"))
                    }
                    .padding(.leading, 20).padding(.trailing, 30).padding(.top, 10).padding(.bottom, 50)
                }
                .scrollDismissesKeyboard(.interactively)
            }
            MauiLoading(show: busy)
        }
        .background(Color.white.ignoresSafeArea()).navigationBarHidden(true).mauiAlert($alert)
        .fullScreenCover(isPresented: $picking) { AddressPickerView(start: address) { address = $0 } }
        .alert(L.l("Tabriklaymiz!", "Поздравляем!", "Congratulations!"), isPresented: Binding(get: { welcome != nil }, set: { if !$0 { welcome = nil } })) {
            Button(L.t("Ok")) { state.showLogin = false }
        } message: { Text(welcome ?? "") }
        .task { if let r = await Shop.referralSettings().data { state.referral = r } }
    }

    private func register() async {
        let problem: String? = {
            if first.trimmingCharacters(in: .whitespaces).isEmpty { return L.t("FirstName_231ae8") + " *" }
            if address == nil { return L.t("PleaseSelectYourAddress") }
            if password.isEmpty { return L.t("PleaseEnterPassword") }
            if password.count < 6 { return L.t("PasswordMustContainAtLeast6Characters") }
            if repeatPassword.isEmpty { return L.t("PleaseConfirmPassword") }
            if !agree { return L.t("PleaseSelectTheConfirmationCheckbox") }
            if password != repeatPassword { return L.t("PasswordsDoNotMatch") }
            return nil
        }()
        if let problem { alert = AlertMessage(title: L.t("Warning"), text: problem); return }
        guard let a = address else { return }
        busy = true; defer { busy = false }
        let r = await Auth.register(firstName: first.trimmingCharacters(in: .whitespaces), lastName: last.trimmingCharacters(in: .whitespaces),
                                    latitude: a.latitude, longitude: a.longitude, address: a.address, phone: phone, password: password,
                                    referralCode: promo.isEmpty ? nil : promo, smsCode: code)
        guard r.ok else { alert = AlertMessage(title: L.t("Warning"), text: r.message ?? L.t("CouldNotRegister")); return }
        Session.signedIn(phone: phone, password: password, deviceToken: r.data?.deviceToken)
        if case .signedIn(let user, _) = await Auth.login(phone: phone, password: password, deviceToken: r.data?.deviceToken) {
            state.signedIn(user)
            if let sub = await Shop.activeSubscription(user.id).data, sub.isActive {
                let w = "\(sub.tariffName ?? "") · \(tashkentDate(sub.endDate))"
                welcome = L.l("Sizga bepul tarif berildi: \(w) gacha.", "Вам подарен тариф: до \(w).", "You got a free plan: until \(w).")
            } else {
                state.showLogin = false
            }
        } else {
            dismiss()
        }
    }
}

/// MAUI ForgotPasswordPage: phone from the login page, "Vaqtinchalik parol yuborish".
struct ForgotPasswordView: View {
    @Environment(\.dismiss) private var dismiss
    let phone: String
    @State private var number = ""
    @State private var busy = false
    @State private var alert: AlertMessage?
    @State private var sent = false

    var body: some View {
        ZStack {
            ScrollView {
                VStack(spacing: 24) {
                    PageHeader(title: L.t("ResetPassword"), onBack: { dismiss() })
                    GrayText(L.t("ANewTemporaryPasswordWillBeSentBy"))
                    MauiInput(text: $number, title: L.t("PhoneNumber"), required: true, leftIcon: "ic_phone", keyboard: .phonePad, readOnly: !phone.isEmpty)
                    MauiButton(text: L.t("SendTemporaryPassword"), image: "right") { Task { await send() } }
                    GrayText(L.t("AfterReceivingTheSMSSignInWithThis"), size: 16)
                }
                .padding(.leading, 20).padding(.trailing, 30).padding(.top, 20).padding(.bottom, 50)
            }
            MauiLoading(show: busy)
        }
        .background(Color.white.ignoresSafeArea()).navigationBarHidden(true).mauiAlert($alert)
        .alert(L.t("Information"), isPresented: $sent) { Button(L.t("Ok")) { dismiss() } } message: { Text(L.t("ATemporaryPasswordWasSentToYourPhone")) }
        .onAppear { if number.isEmpty { number = phone } }
    }

    private func send() async {
        if number.trimmingCharacters(in: .whitespaces).isEmpty { alert = AlertMessage(title: L.t("Error"), text: L.t("EnterYourPhoneNumberFirst")); return }
        busy = true; defer { busy = false }
        let r = await Shop.sendTemporaryPassword(number)
        if r.ok { sent = true } else { alert = AlertMessage(title: L.t("Error"), text: r.message ?? L.t("CouldNotSendTheTemporaryPassword")) }
    }
}
