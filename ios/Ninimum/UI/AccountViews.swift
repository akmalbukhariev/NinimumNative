import SwiftUI

/**
 * MAUI MyProfilePage: name (24) and phone with the green "Tasdiqlangan" badge; rows with icons: Buyurtmalar,
 * Sozlama (opens: Til with flag, telefon "...347317", parol, taklif / Mening tarifim, red delete);
 * pink "Profildan chiqish" box with the "?" question. (Push notifications come later on iPhone, so that row is not shown yet.)
 */
struct ProfileTab: View {
    @EnvironmentObject var state: AppState
    @State private var settingsOpen = false
    @State private var langOpen = false
    @State private var askLogout = false

    var body: some View {
        ZStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    Text(state.user?.fullName.isEmpty == false ? state.user!.fullName : "—").font(MauiFont.sf(24, .medium)).foregroundColor(MauiColor.title)
                    HStack(spacing: 12) {
                        Text(PhoneNumbers.pretty(state.user?.phoneNumber)).font(MauiFont.sf(15)).foregroundColor(MauiColor.title)
                        Text(L.t("Verified")).font(MauiFont.sf(14, .medium)).foregroundColor(.white).padding(.horizontal, 12).padding(.vertical, 2).background(MauiColor.green).clipShape(Capsule())
                    }
                    .padding(.top, 4).padding(.bottom, 40)
                    VStack(spacing: 30) {
                        menuRow("ic_order", L.t("Orders_8b489f")) { state.path.append(Route.orders(0)) }
                        Button { Haptics.like(); withAnimation { settingsOpen.toggle() } } label: {
                            HStack(spacing: 10) {
                                MauiImage("ic_setting").frame(width: 24, height: 24).frame(width: 32, alignment: .leading)
                                Text(L.t("Settings")).font(MauiFont.sf(17)).foregroundColor(MauiColor.title)
                                Spacer()
                                MauiImage(settingsOpen ? "ic_arrow_up" : "ic_arrow_down").frame(width: 16, height: 16).frame(width: 24)
                            }.contentShape(Rectangle())
                        }.buttonStyle(PressStyle())
                    }
                    if settingsOpen {
                        VStack(spacing: 28) {
                            settingRow(L.t("Language"), value: AnyView(MauiImage(Language.all.first { $0.code == state.language }?.flag ?? "flag_uz").frame(width: 28, height: 18))) { langOpen = true }
                            let digits = (state.user?.phoneNumber ?? "").filter(\.isNumber)
                            settingRow(L.t("ChangePhoneNumber_ec3e8b"), value: AnyView(Text(digits.count >= 6 ? "..." + digits.suffix(6) : digits).font(MauiFont.sf(15)).foregroundColor(MauiColor.green))) { state.path.append(Route.phone) }
                            settingRow(L.t("ChangePassword")) { state.path.append(Route.password) }
                            if state.promoMode {
                                settingRow(L.l("Do‘stlarni taklif qilish", "Пригласить друзей", "Invite friends")) { state.path.append(Route.invite) }
                            } else {
                                settingRow(L.t("MyTariff"), value: AnyView(Text(state.hasTariff ? (state.subscription?.tariffName ?? "") : L.t("NoTariff")).font(MauiFont.sf(15)).foregroundColor(MauiColor.green))) { state.path.append(Route.myTariff) }
                            }
                            Button { Haptics.like(); state.path.append(Route.deleteAccount) } label: {
                                Text(L.t("DeleteAccount_fa848a")).font(MauiFont.sf(17)).foregroundColor(Color(hex: 0xEA1111)).frame(maxWidth: .infinity, alignment: .leading)
                            }.buttonStyle(PressStyle())
                        }
                        .padding(.leading, 64).padding(.top, 24)
                    }
                    Button { askLogout = true } label: {
                        HStack(spacing: 18) {
                            MauiImage("ic_logout").frame(width: 24, height: 24)
                            Text(L.t("SignOut")).font(MauiFont.sf(17)).foregroundColor(Color(hex: 0xEA1111))
                            Spacer()
                        }
                        .padding(.horizontal, 24).padding(.vertical, 14).background(Color(hex: 0xFEF1F2)).clipShape(RoundedRectangle(cornerRadius: 12))
                    }
                    .buttonStyle(PressStyle()).padding(.top, 30)
                }
                .padding(.horizontal, 20).padding(.top, 70).padding(.bottom, 24)
            }
            if langOpen {
                SelectionPopup(items: Language.all.map { ($0.name, $0.flag) }, onPick: { i in langOpen = false; state.setLanguage(Language.all[i].code) }, onDismiss: { langOpen = false })
            }
            if askLogout {
                MauiQuestion(question: L.t("SignOut") + "\n" + L.t("AreYouSure"), yes: L.t("Yes"), no: L.t("No"),
                             onYes: { askLogout = false; Task { await Auth.logout(); Session.signedOut(); state.signedOut(); state.selectedTab = .home } },
                             onNo: { askLogout = false })
            }
        }
        .task {
            await state.refreshTariff()
            if let u = await Auth.userInfo().data { state.user = u }
        }
    }

    private func menuRow(_ icon: String, _ text: String, _ action: @escaping () -> Void) -> some View {
        Button { Haptics.like(); action() } label: {
            HStack(spacing: 10) {
                MauiImage(icon).frame(width: 24, height: 24).frame(width: 32, alignment: .leading)
                Text(text).font(MauiFont.sf(17)).foregroundColor(MauiColor.title)
                Spacer()
                MauiImage("ic_arrow_right").frame(width: 16, height: 16).frame(width: 24)
            }.contentShape(Rectangle())
        }.buttonStyle(PressStyle())
    }

    private func settingRow(_ text: String, value: AnyView? = nil, _ action: @escaping () -> Void) -> some View {
        Button { Haptics.like(); action() } label: {
            HStack {
                Text(text).font(MauiFont.sf(17)).foregroundColor(MauiColor.title)
                Spacer()
                value
                MauiImage("ic_arrow_right").frame(width: 16, height: 16).frame(width: 24)
            }.contentShape(Rectangle())
        }.buttonStyle(PressStyle())
    }
}

/// MAUI form page: page header, content (padding 20,24, spacing 24), bottom button 56 high, radius 8, green when ready else grey.
struct FormPage<Content: View>: View {
    let title: String
    let button: String
    let busy: Bool
    let ready: Bool
    let onSubmit: () -> Void
    @ViewBuilder let content: () -> Content
    @Environment(\.dismiss) private var dismiss
    var body: some View {
        ZStack {
            VStack(spacing: 0) {
                PageHeader(title: title, onBack: { dismiss() }).padding(.horizontal, 6).padding(.top, 4)
                ScrollView { VStack(alignment: .leading, spacing: 24) { content() }.padding(.horizontal, 20).padding(.vertical, 24) }
                Button { Haptics.click(); onSubmit() } label: {
                    Text(button).font(MauiFont.sf(18, .medium)).foregroundColor(.white).frame(maxWidth: .infinity).frame(height: 56)
                        .background(ready ? MauiColor.green : Color(hex: 0xDADADA)).clipShape(RoundedRectangle(cornerRadius: 8))
                }
                .buttonStyle(PressStyle()).disabled(!ready || busy).padding(.horizontal, 15).padding(.bottom, 24)
            }
            MauiLoading(show: busy)
        }
        .background(Color.white.ignoresSafeArea()).navigationBarHidden(true)
    }
}

private struct ErrorText: View {
    let error: String?
    var body: some View { if let error { Text(error).font(MauiFont.sf(15)).foregroundColor(Color(hex: 0xEA1111)) } }
}

/// MAUI ChangePasswordPage.
struct ChangePasswordView: View {
    @EnvironmentObject var state: AppState
    @Environment(\.dismiss) private var dismiss
    @State private var current = ""
    @State private var new = ""
    @State private var repeatPw = ""
    @State private var busy = false
    @State private var error: String?

    var body: some View {
        FormPage(title: L.t("ChangePassword"), button: L.t("Change"), busy: busy, ready: !current.isEmpty && !new.isEmpty && !repeatPw.isEmpty, onSubmit: submit) {
            Text(L.t("ToChangeYourPasswordEnterYourCurrentPassword")).font(MauiFont.sf(17)).foregroundColor(MauiColor.title)
            VStack(spacing: 14) {
                MauiInput(text: $current, title: L.t("CurrentPassword"), required: true, password: true)
                MauiInput(text: $new, title: L.t("NewPassword"), required: true, password: true)
                MauiInput(text: $repeatPw, title: L.t("RepeatNewPassword"), required: true, password: true)
            }
            ErrorText(error: error)
        }
    }

    private func submit() {
        if new.count < 6 { error = L.t("PasswordMustContainAtLeast6Characters"); return }
        if new != repeatPw { error = L.t("PasswordsDoNotMatch"); return }
        error = nil; busy = true
        Task {
            let r = await Shop.changePassword(state.userId, current: current, new: new)
            busy = false
            if r.ok {
                if let s = Session.saved() { Session.signedIn(phone: s.phone, password: new, deviceToken: nil) }
                state.showToast("✓"); dismiss()
            } else { error = r.message ?? L.t("CouldNotChangeThePassword") }
        }
    }
}

/// MAUI ChangePhoneNumberPage: current number, warning, new number, ownership tick → SMS code popup → saved (the server checks the code).
struct ChangePhoneView: View {
    @EnvironmentObject var state: AppState
    @Environment(\.dismiss) private var dismiss
    @State private var phone = ""
    @State private var agree = false
    @State private var sms = false
    @State private var smsError: String?
    @State private var busy = false
    @State private var error: String?

    var body: some View {
        ZStack {
            FormPage(title: L.t("ChangePhoneNumber"), button: L.t("Continue"), busy: busy, ready: !phone.isEmpty && agree, onSubmit: submit) {
                VStack(alignment: .leading, spacing: 4) {
                    Text(L.t("YourCurrentPhoneNumber")).font(MauiFont.sf(17)).foregroundColor(MauiColor.gray)
                    Text(PhoneNumbers.pretty(state.user?.phoneNumber)).font(MauiFont.sf(17)).foregroundColor(MauiColor.green)
                }
                Text(L.t("EnterYourNewPhoneNumberTheNewNumber")).font(MauiFont.sf(17)).foregroundColor(MauiColor.title)
                Text(L.t("AttentionAfterVerificationYouWillNeedToSign")).font(MauiFont.sf(13)).foregroundColor(Color(hex: 0xEA1111)).frame(maxWidth: .infinity, alignment: .leading).padding(10).background(Color(hex: 0xFFF2F3)).clipShape(RoundedRectangle(cornerRadius: 8))
                MauiInput(text: $phone, title: L.t("NewPhoneNumber"), required: true, keyboard: .phonePad)
                Button { agree.toggle() } label: {
                    HStack(spacing: 12) {
                        MauiImage(agree ? "ic_check" : "ic_uncheck").frame(width: 24, height: 24)
                        Text(L.t("IConfirmThatTheEnteredPhoneNumberBelongs")).font(MauiFont.sf(16)).foregroundColor(MauiColor.title).multilineTextAlignment(.leading)
                    }
                }.buttonStyle(PressStyle())
                ErrorText(error: error)
            }
            if sms {
                SmsCodePopup(error: smsError, onConfirm: confirm, onResend: { Task { _ = await Auth.sendCode(phone) } }, onDismiss: { sms = false })
            }
        }
    }

    private func submit() {
        error = nil
        guard PhoneNumbers.isValid(phone) else { error = L.t("InvalidPhoneNumberExample901234567"); return }
        busy = true
        Task {
            let r = await Auth.sendCode(phone)
            busy = false
            if r.ok { smsError = nil; sms = true } else { error = r.message ?? L.t("SMSWasNotSent") }
        }
    }

    private func confirm(_ code: String) {
        busy = true
        Task {
            let r = await Shop.changePhone(state.userId, phone: phone, smsCode: code.trimmingCharacters(in: .whitespaces))
            busy = false
            if r.ok {
                sms = false
                let n = PhoneNumbers.normalize(phone)
                if let s = Session.saved() { Session.signedIn(phone: n, password: s.password, deviceToken: nil) }
                state.user?.phoneNumber = n
                state.showToast("✓"); dismiss()
            } else { smsError = r.message ?? L.t("CouldNotChangeThePhoneNumber") }
        }
    }
}

/// MAUI DeleteAccountPage: intro, "Why … * (select one or more)", reason ticks, other-reason box, thanks text, red button; confirm first.
struct DeleteAccountView: View {
    @EnvironmentObject var state: AppState
    @Environment(\.dismiss) private var dismiss
    private let reasons = ["PricesAreTooHighForMe", "TheServiceDidNotProvideTheValueI", "ICouldNotFindTheProductsOrOffers", "TheAppIsDifficultToUse",
                           "INoLongerUseTheApp", "IPreferAnotherServiceOrApp", "IEncounteredTechnicalIssues", "OtherReason"].map { L.t($0) }
    @State private var chosen = Set<String>()
    @State private var other = ""
    @State private var busy = false
    @State private var confirm = false
    @State private var error: String?

    var body: some View {
        ZStack {
            VStack(spacing: 0) {
                PageHeader(title: L.t("DeleteAccount"), onBack: { dismiss() }).padding(.horizontal, 6).padding(.top, 4)
                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        Text(L.t("BeforeDeletingYourAccountWeWouldLikeTo")).font(MauiFont.sf(15)).foregroundColor(Color(hex: 0x55585E))
                        (Text(L.t("WhyDoYouWantToDeleteYourAccount")) + Text(" * ").bold() + Text(L.t("SelectOneOrMoreReasons"))).font(MauiFont.sf(18, .medium)).foregroundColor(MauiColor.title)
                        VStack(alignment: .leading, spacing: 8) {
                            ForEach(reasons, id: \.self) { r in
                                Button { if chosen.contains(r) { chosen.remove(r) } else { chosen.insert(r) } } label: {
                                    HStack(spacing: 10) {
                                        RoundedRectangle(cornerRadius: 3).stroke(MauiColor.red, lineWidth: 2).frame(width: 20, height: 20)
                                            .overlay(chosen.contains(r) ? RoundedRectangle(cornerRadius: 3).fill(MauiColor.red).overlay(Image(systemName: "checkmark").font(.system(size: 12, weight: .bold)).foregroundColor(.white)) : nil)
                                        Text(r).font(MauiFont.sf(16)).foregroundColor(MauiColor.title).multilineTextAlignment(.leading)
                                        Spacer()
                                    }.padding(.horizontal, 4).padding(.vertical, 6).contentShape(Rectangle())
                                }.buttonStyle(PressStyle())
                            }
                            if chosen.contains(reasons.last!) {
                                TextField("", text: $other, prompt: Text(L.t("BrieflyDescribeTheReason") + " *").foregroundColor(MauiColor.gray)).font(MauiFont.sf(16))
                                    .padding(.horizontal, 12).frame(height: 48).background(Color(hex: 0xF5F6F8)).clipShape(RoundedRectangle(cornerRadius: 10))
                            }
                        }
                        Text(L.t("ThankYouForYourFeedbackAfterTheAccount")).font(MauiFont.sf(14)).foregroundColor(Color(hex: 0x777A80)).padding(.top, 4)
                        ErrorText(error: error)
                        Button {
                            if chosen.isEmpty { error = L.t("SelectAtLeastOneReasonForDeletingThe") }
                            else if chosen.contains(reasons.last!) && other.trimmingCharacters(in: .whitespaces).isEmpty { error = L.t("OtherReasonIsSelectedPleaseBrieflyDescribeThe") }
                            else { error = nil; confirm = true }
                        } label: {
                            Text(L.t("DeleteAccount")).font(MauiFont.sf(17, .medium)).foregroundColor(.white).frame(maxWidth: .infinity).frame(height: 52).background(Color(hex: 0xEA1111)).clipShape(RoundedRectangle(cornerRadius: 10))
                        }
                        .buttonStyle(PressStyle()).padding(.top, 8).padding(.bottom, 20)
                    }
                    .padding(.horizontal, 20).padding(.top, 22)
                }
            }
            MauiLoading(show: busy)
        }
        .background(Color.white.ignoresSafeArea()).navigationBarHidden(true)
        .alert(L.t("DeleteAccount"), isPresented: $confirm) {
            Button(L.t("Delete"), role: .destructive) { Task { await delete() } }
            Button(L.t("Cancel"), role: .cancel) {}
        } message: { Text(L.t("AfterTheAccountIsDeletedItCannotBe")) }
    }

    private func delete() async {
        busy = true; defer { busy = false }
        let text = (reasons.filter { chosen.contains($0) && $0 != reasons.last! } + [other.trimmingCharacters(in: .whitespaces)].filter { !$0.isEmpty }).joined(separator: "; ")
        let r = await Shop.deleteAccount(state.userId, reasons: text)
        if r.ok {
            state.showToast(L.t("AccountDeleted"))
            Session.signedOut(); state.signedOut(); state.path = NavigationPath(); state.selectedTab = .home
        } else { error = r.message ?? L.t("CouldNotDeleteTheAccountPleaseTryAgain") }
    }
}

private func tariffColor(_ i: Int) -> Color { i == 0 ? Color(hex: 0x76B900) : i == 1 ? Color(hex: 0xFF8700) : Color(hex: 0xFF403B) }

/// MAUI TariffsPage: one card (292 wide, coloured 3 px border, radius 30, coloured head, "Oyiga", big price, ✓ benefits, round button). Only Silver is offered.
struct TariffsView: View {
    @EnvironmentObject var state: AppState
    @State private var tariffs: [Tariff]?
    @State private var busy = false

    var body: some View {
        ZStack {
            PageScaffold(title: L.t("Tariffs")) {
                ScrollView {
                    VStack(spacing: 12) {
                        if let list = tariffs, list.isEmpty { Text(L.t("CouldNotLoadTariffs")).font(MauiFont.sf(16)).foregroundColor(MauiColor.gray).padding(.top, 80) }
                        if let list = tariffs, !list.isEmpty {
                            TabView {
                                ForEach(list.indices, id: \.self) { i in card(list[i], i) }
                            }
                            .tabViewStyle(.page(indexDisplayMode: list.count > 1 ? .always : .never)).frame(height: 590)
                            Text(L.t("OurPartnersArePharmaciesAndRetailStoresYou")).font(MauiFont.sf(14, .medium)).foregroundColor(Color(hex: 0x9C9CA3)).multilineTextAlignment(.center).padding(.horizontal, 38).padding(.bottom, 24)
                        }
                    }
                    .padding(.top, 14)
                }
            }
            MauiLoading(show: tariffs == nil || busy)
        }
        .task { tariffs = (await Shop.tariffs().data?.items ?? []).filter { $0.tariffName?.trimmingCharacters(in: .whitespaces).lowercased() == "silver" } }
    }

    private func card(_ t: Tariff, _ i: Int) -> some View {
        let color = tariffColor(i)
        let current = state.hasTariff && state.subscription?.tariffId == t.tariffId
        let name = (t.tariffName ?? "").uppercased()
        let speed = name.contains("PLATINUM") ? "DeliveryWithinOneHour" : name.contains("GOLD") ? "DeliveryWithinThreeHours" : name.contains("SILVER") ? "DeliveryWithinTheDay" : i == 0 ? "DeliveryWithinTheDay" : i == 1 ? "DeliveryWithinThreeHours" : "FastDelivery"
        var desc: [String] = []
        if let d = t.description, !d.isEmpty { desc.append(d) }
        if t.useProductRules { desc += t.productBenefits.map { "\($0.productName ?? ""): \($0.discountPercent)%" } }
        if let days = t.recurringOrderDays, days > 0 { desc.append(L.l("Davriy buyurtma: har \(days) kunda (rozilik bilan)", "Регулярный заказ: каждые \(days) дней (с согласия)", "Recurring order: every \(days) days (with consent)")) }
        return VStack(spacing: 0) {
            Text(t.tariffName ?? "").font(MauiFont.sf(32)).foregroundColor(.white).frame(maxWidth: .infinity).frame(height: 95).background(color)
            VStack(alignment: .leading, spacing: 0) {
                Text(L.t("PerMonth")).font(MauiFont.sf(15)).foregroundColor(Color(hex: 0x20262E))
                HStack(alignment: .lastTextBaseline, spacing: 6) {
                    Text(num(t.price)).font(MauiFont.sf(54, .bold)).foregroundColor(Color(hex: 0x20262E)).lineLimit(1).minimumScaleFactor(0.6)
                    Text(L.t("UZS")).font(MauiFont.sf(22, .bold)).foregroundColor(Color(hex: 0x20262E))
                }
                ScrollView {
                    VStack(alignment: .leading, spacing: 12) {
                        benefit("ic_check_circle", t.freeDelivery ? L.t("FreeDelivery") : L.l("Standart yetkazish", "Стандартная доставка", "Standard delivery"))
                        benefit("ic_check_circle", L.t(speed))
                        benefit("ic_check_circle", L.t("DiscountsFromOurPartners"))
                        benefit(i == 0 ? "ic_uncheck_circle" : "ic_check_circle", L.t("PartnerServices"))
                        if !desc.isEmpty { benefit("ic_check_circle", desc.joined(separator: "\n")) }
                    }
                }
                Button { Task { await buy(t) } } label: {
                    Text(L.t(current ? "CurrentTariff" : state.hasTariff ? "ChangeTariff" : "Buy")).font(MauiFont.sf(20, .bold)).foregroundColor(.white).frame(maxWidth: .infinity).frame(height: 58).background(color).clipShape(Capsule())
                }
                .buttonStyle(PressStyle()).disabled(current || busy).padding(.top, 10)
            }
            .padding(.leading, 10).padding(.top, 10).padding(.trailing, 28).padding(.bottom, 24)
        }
        .frame(width: 292, height: 570).background(Color.white).clipShape(RoundedRectangle(cornerRadius: 30)).overlay(RoundedRectangle(cornerRadius: 30).stroke(color, lineWidth: 3))
    }

    private func benefit(_ icon: String, _ text: String) -> some View {
        HStack(alignment: .top, spacing: 14) {
            MauiImage(icon).frame(width: 22, height: 22).padding(.top, 3).frame(width: 32, alignment: .leading)
            Text(text).font(MauiFont.sf(17)).foregroundColor(Color(hex: 0x20262E))
        }
    }

    private func buy(_ t: Tariff) async {
        busy = true; defer { busy = false }
        let r = await Shop.tariffCheckout(state.userId, t.tariffId)
        if r.ok, let d = r.data, let url = d.paymentUrl, !url.isEmpty { PaymentLinks.url = url; state.path.append(Route.payment("TARIFF", d.subscriptionId)) }
        else { state.showToast(r.message ?? L.t("CouldNotStartTariffPayment")) }
    }
}

/// MAUI MyTariffPage: orange-bordered box with status/plan/dates/price, change and cancel buttons; or the "no tariff" box; tariff history. Cancelling keeps the plan until it ends.
struct MyTariffView: View {
    @EnvironmentObject var state: AppState
    @State private var history: [Subscription] = []
    @State private var historyOpen = false
    @State private var loading = true
    @State private var confirm = false

    var body: some View {
        ZStack {
            PageScaffold(title: L.t("MyTariff")) {
                ScrollView {
                    VStack(alignment: .leading, spacing: 24) {
                        if let s = state.subscription, state.hasTariff {
                            VStack(alignment: .leading, spacing: 14) {
                                line(L.t("Status"), L.t("Active"), Color(hex: 0x16A34A))
                                line(L.t("TariffPlan"), s.tariffName ?? "")
                                line(L.t("SubscriptionDate"), tashkentDate(s.startDate))
                                line(L.t("UntilTariffEnds"), remaining(s.endDate))
                                line(L.t("Price"), num(s.price) + " " + L.t("UZS"))
                                line(L.t("TariffEndDate"), tashkentDate(s.endDate))
                                if !state.promoMode { redButton(L.t("ChangeTariff")) { state.path.append(Route.tariffs) }.padding(.top, 6) }
                                if s.cancelled {
                                    let end = tashkentDate(s.endDate)
                                    Text(L.l("Tarif bekor qilingan. \(end) gacha amal qiladi.", "Тариф отменён. Действует до \(end).", "Plan cancelled. Valid until \(end).")).font(MauiFont.sf(16, .medium)).foregroundColor(Color(hex: 0xB45309))
                                } else {
                                    Button { confirm = true } label: {
                                        Text(L.t("CancelTariff")).font(MauiFont.sf(17, .bold)).foregroundColor(Color(hex: 0xFF4A3F)).frame(maxWidth: .infinity).frame(height: 54).background(Color.white).clipShape(RoundedRectangle(cornerRadius: 12)).overlay(RoundedRectangle(cornerRadius: 12).stroke(Color(hex: 0xFF4A3F)))
                                    }.buttonStyle(PressStyle())
                                }
                            }
                            .padding(14).overlay(RoundedRectangle(cornerRadius: 10).stroke(Color(hex: 0xF78A08)))
                        } else if !loading {
                            VStack(alignment: .leading, spacing: 16) {
                                Text(L.t("YouDoNotHaveAnActiveTariffPlease")).font(MauiFont.sf(17)).foregroundColor(MauiColor.title)
                                redButton(L.t("SubscribeToATariff_1c0091")) { state.path.append(Route.tariffs) }
                            }
                            .padding(18).background(Color(hex: 0xF7F8FB)).clipShape(RoundedRectangle(cornerRadius: 10)).overlay(RoundedRectangle(cornerRadius: 10).stroke(Color(hex: 0xDADADA)))
                        }
                        if !history.isEmpty {
                            VStack(alignment: .leading, spacing: 10) {
                                Button { historyOpen.toggle() } label: {
                                    HStack(spacing: 14) { Text(L.t("TariffHistory")).font(MauiFont.sf(15, .medium)).foregroundColor(MauiColor.gray); MauiImage(historyOpen ? "ic_arrow_up" : "ic_arrow_down").frame(width: 24, height: 24) }
                                }.buttonStyle(PressStyle())
                                if historyOpen {
                                    ForEach(history) { h in
                                        VStack(alignment: .leading, spacing: 14) {
                                            line(L.t("TariffPlan"), h.tariffName ?? "")
                                            line(L.t("SubscriptionDate"), tashkentDate(h.startDate))
                                            if let e = h.endDate, !e.isEmpty { line(L.t("SubscriptionEndDate"), tashkentDate(e)) }
                                            line(L.t("Price"), num(h.price) + " " + L.t("UZS"))
                                        }
                                        .padding(10).frame(maxWidth: .infinity, alignment: .leading).background(Color(hex: 0xF7F8FB)).clipShape(RoundedRectangle(cornerRadius: 10)).overlay(RoundedRectangle(cornerRadius: 10).stroke(Color(hex: 0xDADADA)))
                                    }
                                }
                            }
                        }
                    }
                    .padding(.horizontal, 20).padding(.vertical, 24)
                }
            }
            MauiLoading(show: loading)
        }
        .task {
            await state.refreshTariff()
            let currentId = state.hasTariff ? state.subscription?.subscriptionId : nil
            history = (await Shop.subscriptionList(state.userId).data?.items ?? []).filter { !($0.startDate ?? "").isEmpty && $0.subscriptionId != currentId }
            loading = false
        }
        .alert(L.t("CancelTariff"), isPresented: $confirm) {
            Button(L.t("CancelTariff"), role: .destructive) {
                guard let id = state.subscription?.subscriptionId else { return }
                Task { let r = await Shop.cancelSubscription(state.userId, id); if r.ok { await state.refreshTariff() } else { state.showToast(r.message ?? L.t("CouldNotCancelTariff")) } }
            }
            Button(L.t("DoNotCancel"), role: .cancel) {}
        } message: { Text(L.t("CancelTariffConfirmation")) }
    }

    private func line(_ label: String, _ value: String, _ color: Color = MauiColor.title) -> some View {
        HStack(spacing: 10) { Text(label).font(MauiFont.sf(17)).foregroundColor(MauiColor.gray); Text(value).font(MauiFont.sf(17, .medium)).foregroundColor(color) }
    }

    private func redButton(_ text: String, _ action: @escaping () -> Void) -> some View {
        Button(action: action) { Text(text).font(MauiFont.sf(17, .bold)).foregroundColor(.white).frame(maxWidth: .infinity).frame(height: 54).background(Color(hex: 0xFF4A3F)).clipShape(RoundedRectangle(cornerRadius: 12)) }.buttonStyle(PressStyle())
    }

    private func remaining(_ end: String?) -> String {
        let f = DateFormatter(); f.dateFormat = "dd.MM.yyyy"; f.timeZone = TimeZone(identifier: "Asia/Tashkent")
        guard let d = f.date(from: tashkentDate(end)) else { return "" }
        var cal = Calendar(identifier: .gregorian); cal.timeZone = f.timeZone
        let days = max(0, cal.dateComponents([.day], from: cal.startOfDay(for: Date()), to: d).day ?? 0)
        return L.t("DaysRemaining", days)
    }
}

/// MAUI InvitePage: tariff line (green), explanation, orange-bordered code box with Share / Copy, progress "n / m do‘st".
struct InviteView: View {
    @EnvironmentObject var state: AppState
    @State private var ref: Referral?

    var body: some View {
        ZStack {
            PageScaffold(title: L.l("Do‘stlarni taklif qilish", "Пригласить друзей", "Invite friends")) {
                if let r = ref {
                    let needed = max(1, r.friendsNeeded)
                    ScrollView {
                        VStack(alignment: .leading, spacing: 20) {
                            if state.hasTariff, let s = state.subscription {
                                let end = tashkentDate(s.endDate), n = s.tariffName ?? ""
                                Text(L.l("\(n) tarifingiz \(end) gacha faol", "Ваш тариф \(n) активен до \(end)", "Your \(n) plan is active until \(end)")).font(MauiFont.sf(17, .medium)).foregroundColor(Color(hex: 0x16A34A))
                            }
                            Text(r.rewarded ? L.l("Siz bir oylik tarifni oldingiz. Rahmat!", "Вы получили тариф на месяц. Спасибо!", "You have received your free month. Thank you!")
                                 : L.l("Chegirma narxida xarid qilish uchun \(needed) ta do‘stingizni taklif qiling. Do‘stingiz ro‘yxatdan o‘tishda kodingizni kiritsa, 1 oy tarif unga bepul beriladi. \(needed) ta do‘st kiritgach, 1 oy tarif sizga ham bepul beriladi.",
                                       "Чтобы покупать со скидкой, пригласите друзей: \(needed). Друг вводит ваш код при регистрации и получает тариф на 1 месяц бесплатно. Когда код введут \(needed) друзей, вы тоже получите 1 месяц бесплатно.",
                                       "To buy at the discount price, invite \(needed) friends. A friend who enters your code at registration gets 1 free month. Once \(needed) friends have entered it, you get 1 free month too."))
                                .font(MauiFont.sf(17)).foregroundColor(MauiColor.title)
                            let code = r.code ?? "—"
                            VStack(alignment: .leading, spacing: 14) {
                                Text(L.l("Sizning promo kodingiz", "Ваш промокод", "Your promo code")).font(MauiFont.sf(17)).foregroundColor(MauiColor.gray)
                                Text(code).font(MauiFont.sf(30, .bold)).foregroundColor(MauiColor.title).textSelection(.enabled)
                                if let c = r.code, !c.isEmpty {
                                    let text = L.l("Ninimum ilovasini o‘rnating va ro‘yxatdan o‘tishda \(c) promo kodini kiriting: 1 oy tarif bepul!", "Установите приложение Ninimum и при регистрации введите промокод \(c): тариф на 1 месяц бесплатно!", "Install the Ninimum app and enter promo code \(c) at registration: 1 free month!")
                                    ShareLink(item: text) {
                                        Text(L.l("Do‘stlarga yuborish", "Отправить друзьям", "Send to friends")).font(MauiFont.sf(17, .bold)).foregroundColor(.white).frame(maxWidth: .infinity).frame(height: 54).background(Color(hex: 0xFF4A3F)).clipShape(RoundedRectangle(cornerRadius: 12))
                                    }
                                    Button { UIPasteboard.general.string = c; state.showToast("✓") } label: {
                                        Text(L.l("Nusxa olish", "Скопировать", "Copy")).font(MauiFont.sf(16, .medium)).foregroundColor(Color(hex: 0xFF4A3F)).frame(maxWidth: .infinity).frame(height: 48).overlay(RoundedRectangle(cornerRadius: 12).stroke(Color(hex: 0xFF4A3F)))
                                    }.buttonStyle(PressStyle())
                                }
                            }
                            .padding(16).frame(maxWidth: .infinity, alignment: .leading).overlay(RoundedRectangle(cornerRadius: 10).stroke(Color(hex: 0xF78A08)))
                            VStack(alignment: .leading, spacing: 10) {
                                Text(L.l("\(r.friendsCount) / \(needed) do‘st", "Друзей: \(r.friendsCount) из \(needed)", "\(r.friendsCount) of \(needed) friends")).font(MauiFont.sf(18, .medium)).foregroundColor(MauiColor.title)
                                ProgressView(value: min(1, Double(r.friendsCount) / Double(needed))).tint(Color(hex: 0x16A34A))
                            }
                        }
                        .padding(.horizontal, 20).padding(.vertical, 24)
                    }
                } else { Color.white }
            }
            MauiLoading(show: ref == nil)
        }
        .task { ref = await Shop.referral().data; await state.refreshTariff() }
    }
}
