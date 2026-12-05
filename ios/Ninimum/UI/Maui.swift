import SwiftUI

/*
 * Copies of the MAUI customer app building blocks (same as Android's Maui.kt), so every screen looks like before:
 * InputView, CustomActionButton, PageHeaderView, LoadingView, SmsCodePopup, SelectionPopupView, QuestionPopupView.
 * MAUI used SF Pro for inputs, buttons and titles, which is the iPhone's own system font.
 */

enum MauiColor {
    static let red = Color(hex: 0xFD473C)          // PrimaryColor
    static let redButton = Color(hex: 0xFF4B4B)    // start / onboarding buttons
    static let green = Color(hex: 0x7CB518)        // "Ro‘yxatdan o‘tish" button
    static let title = Color(hex: 0x22292F)
    static let gray = Color(hex: 0x96979B)
    static let inputBg = Color(hex: 0xECECEF)
    static let inputText = Color(hex: 0x26313B)
    static let placeholder = Color(hex: 0x9B9BA1)
    static let otpBox = Color(hex: 0xF7F8FB)
    static let line = Color(hex: 0xD9D9D9)
    static let badge = Color(hex: 0x486BFF)
}

extension Color {
    init(hex: UInt32, alpha: Double = 1) {
        self.init(.sRGB, red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255, opacity: alpha)
    }
}

enum MauiFont {
    static func sf(_ size: CGFloat, _ weight: Font.Weight = .regular) -> Font { .system(size: size, weight: weight) }
    static func openSans(_ size: CGFloat, semibold: Bool = false) -> Font { .custom(semibold ? "OpenSans-SemiBold" : "OpenSans-Regular", size: size) }
}

/// A MAUI picture by its file name ("ic_phone.png" → asset "ic_phone").
struct MauiImage: View {
    let name: String
    var tint: Color? = nil
    init(_ name: String, tint: Color? = nil) { self.name = name.replacingOccurrences(of: ".png", with: "").replacingOccurrences(of: ".svg", with: ""); self.tint = tint }
    var body: some View {
        if let tint { Image(name).renderingMode(.template).resizable().scaledToFit().foregroundColor(tint) }
        else { Image(name).resizable().scaledToFit() }
    }
}

/// MAUI InputView: 60 pt pill (#ECECEF, radius 30), padding 20, title shown only while empty, SF 17.
struct MauiInput: View {
    @Binding var text: String
    var title: String? = nil
    var required = false
    var leftIcon: String? = nil
    var password = false
    var keyboard: UIKeyboardType = .default
    var readOnly = false
    var middleImage: String? = nil
    var rightIcon: String? = nil
    var onTap: (() -> Void)? = nil
    var onRightIcon: (() -> Void)? = nil
    var onSubmit: (() -> Void)? = nil
    @State private var shown = false


    var body: some View {
        HStack(spacing: 12) {
            if let leftIcon { MauiImage(leftIcon).frame(width: 28, height: 28) }
            HStack(spacing: 2) {
                if let middleImage { MauiImage(middleImage).frame(width: 20, height: 14) }
                let placeholder = (title ?? "") + (required && title != nil ? " *" : "")
                if readOnly {
                    Text(text.isEmpty ? placeholder : text).font(MauiFont.sf(17)).foregroundColor(text.isEmpty ? MauiColor.placeholder : MauiColor.inputText)
                        .frame(maxWidth: .infinity, alignment: .leading)
                } else if password && !shown {
                    SecureField("", text: $text, prompt: Text(placeholder).foregroundColor(MauiColor.placeholder))
                        .font(MauiFont.sf(17)).foregroundColor(MauiColor.inputText).onSubmit { onSubmit?() }
                } else {
                    TextField("", text: $text, prompt: Text(placeholder).foregroundColor(MauiColor.placeholder))
                        .font(MauiFont.sf(17)).foregroundColor(MauiColor.inputText).keyboardType(keyboard)
                        .textInputAutocapitalization(keyboard == .default ? .sentences : .never).autocorrectionDisabled(keyboard != .default)
                        .submitLabel(onSubmit == nil ? .done : .search).onSubmit { onSubmit?() }
                }
            }
            let right = password ? (shown ? "ic_eye_off" : "ic_eye_on") : rightIcon
            if let right {
                Button { Haptics.click(); if password { shown.toggle() } else { onRightIcon?() } } label: { MauiImage(right).frame(width: 24, height: 24).contentShape(Rectangle()) }
                    .buttonStyle(PressStyle()).accessibilityIdentifier("input-right")
            }
        }
        .padding(.horizontal, 20).frame(height: 60).background(MauiColor.inputBg).clipShape(Capsule())
        .contentShape(Capsule())
        .onTapGesture { onTap?() }
        .tint(MauiColor.red)
    }
}

/// MAUI CustomActionButton: 62 pt, radius 40, SF 18, optional 24 pt image right of the text.
struct MauiButton: View {
    let text: String
    var color: Color = MauiColor.red
    var textColor: Color = .white
    var image: String? = nil
    var enabled = true
    let action: () -> Void
    var body: some View {
        Button { Haptics.click(); action() } label: {
            HStack(spacing: 12) {
                Text(text).font(MauiFont.sf(18)).foregroundColor(textColor)
                if let image { MauiImage(image).frame(width: 24, height: 24) }
            }
            .frame(maxWidth: .infinity).frame(height: 62).background(color).clipShape(Capsule()).opacity(enabled ? 1 : 0.6)
        }
        .buttonStyle(PressStyle()).disabled(!enabled)
    }
}

/// MAUI PageHeaderView: back arrow (left_back 20 pt), centred title SF Medium 24 #22292F, optional right image.
struct PageHeader: View {
    let title: String
    var onBack: (() -> Void)? = nil
    var rightImage: String? = nil
    var onRight: (() -> Void)? = nil
    var body: some View {
        ZStack {
            Text(title).font(MauiFont.sf(24, .medium)).foregroundColor(MauiColor.title).lineLimit(1).padding(.horizontal, 44)
            HStack {
                if let onBack { Button { Haptics.click(); onBack() } label: { MauiImage("left_back").frame(width: 20, height: 20).frame(width: 35, height: 35) }.buttonStyle(PressStyle()).accessibilityIdentifier("back").padding(.leading, 5) }
                Spacer()
                if let rightImage { Button { onRight?() } label: { MauiImage(rightImage).frame(width: 20, height: 20).frame(width: 35, height: 35) }.padding(.trailing, 5) }
            }
        }
        .frame(minHeight: 40)
    }
}

/// Grey centred text used on the sign-in pages.
struct GrayText: View {
    let text: String
    var size: CGFloat = 17
    init(_ text: String, size: CGFloat = 17) { self.text = text; self.size = size }
    var body: some View {
        Text(text).font(MauiFont.sf(size)).foregroundColor(MauiColor.gray).multilineTextAlignment(.center).frame(maxWidth: .infinity)
    }
}

/// MAUI LoadingView: black veil at 50 % with the red spinner.
struct MauiLoading: View {
    let show: Bool
    var body: some View {
        if show {
            ZStack {
                Color.black.opacity(0.5).ignoresSafeArea()
                ProgressView().progressViewStyle(.circular).tint(MauiColor.red).scaleEffect(1.8)
            }
        }
    }
}

/// MAUI popup: light veil; the white card sits in the centre.
struct MauiPopup<Content: View>: View {
    var width: CGFloat = 320
    var corner: CGFloat = 30
    let onDismiss: () -> Void
    @ViewBuilder let content: () -> Content
    var body: some View {
        ZStack {
            Color.black.opacity(0.08).ignoresSafeArea().onTapGesture(perform: onDismiss)
            content().frame(width: width).background(Color.white).clipShape(RoundedRectangle(cornerRadius: corner))
                .shadow(color: .black.opacity(0.18), radius: 22, y: 6)
        }
    }
}

/// MAUI SelectionPopupView: rows of 72 pt (image 28×18, SF 17 text, 1 pt #D9D9D9 lines), radius 28.
struct SelectionPopup: View {
    let items: [(String, String?)]
    let onPick: (Int) -> Void
    let onDismiss: () -> Void
    var body: some View {
        MauiPopup(corner: 28, onDismiss: onDismiss) {
            VStack(spacing: 0) {
                ForEach(items.indices, id: \.self) { i in
                    Button { onPick(i) } label: {
                        HStack(spacing: 14) {
                            if let image = items[i].1 { MauiImage(image).frame(width: 28, height: 18) }
                            Text(items[i].0).font(MauiFont.sf(17)).foregroundColor(MauiColor.inputText)
                            Spacer()
                        }
                        .padding(.horizontal, 22).frame(height: 72).contentShape(Rectangle())
                    }.buttonStyle(PressStyle())
                    if i < items.count - 1 { MauiColor.line.frame(height: 1) }
                }
            }
        }
    }
}

/**
 * MAUI SmsCodePopup: 320 wide, radius 30, ✕ top right, 0:45 countdown that turns into a red "Qayta yuborish",
 * four #F7F8FB boxes (60 high, digits 32) with a red cursor, and the red "Tasdiqlash" button.
 */
struct SmsCodePopup: View {
    var error: String?
    let onConfirm: (String) -> Void
    let onResend: () -> Void
    let onDismiss: () -> Void
    @State private var code = ""
    @State private var seconds = 45
    @FocusState private var focused: Bool
    private let timer = Timer.publish(every: 1, on: .main, in: .common).autoconnect()

    var body: some View {
        MauiPopup(onDismiss: onDismiss) {
            ZStack(alignment: .topTrailing) {
                VStack(spacing: 16) {
                    VStack(spacing: 10) {
                        Text(L.t("AVerificationCodeWasSentToYourPhone")).font(MauiFont.sf(17)).foregroundColor(MauiColor.title)
                            .multilineTextAlignment(.center).frame(width: 260)
                        if seconds > 0 {
                            Text(String(format: "%d:%02d", seconds / 60, seconds % 60)).font(MauiFont.sf(17)).foregroundColor(MauiColor.gray).opacity(0.6)
                        } else {
                            Button { onResend(); seconds = 45; code = "" } label: { Text(L.t("Resend")).font(MauiFont.sf(17)).foregroundColor(MauiColor.red) }
                        }
                    }
                    ZStack {
                        TextField("", text: $code).keyboardType(.numberPad).textContentType(.oneTimeCode).focused($focused)
                            .frame(width: 1, height: 1).opacity(0.01)
                            .onChange(of: code) { v in
                                let digits = String(v.filter(\.isNumber).prefix(4))
                                if digits != v { code = digits }
                                if digits.count == 4 { onConfirm(digits) }
                            }
                        HStack(spacing: 10) {
                            ForEach(0..<4, id: \.self) { i in
                                ZStack {
                                    RoundedRectangle(cornerRadius: 4).fill(MauiColor.otpBox)
                                    let chars = Array(code)
                                    if i < chars.count { Text(String(chars[i])).font(MauiFont.sf(32)).foregroundColor(MauiColor.title) }
                                    else if i == chars.count { MauiColor.red.frame(width: 1.5, height: 36) }
                                }
                                .frame(height: 60)
                            }
                        }
                        .padding(.horizontal, 12).contentShape(Rectangle()).onTapGesture { focused = true }
                    }
                    if let error { Text(error).font(MauiFont.sf(15)).foregroundColor(MauiColor.red).multilineTextAlignment(.center) }
                    MauiButton(text: L.t("Confirm")) { onConfirm(code) }
                }
                .padding(.top, 34).padding([.horizontal, .bottom], 18)
                Button(action: onDismiss) { Text("✕").font(MauiFont.sf(22)).foregroundColor(MauiColor.gray) }.padding(.top, 14).padding(.trailing, 18)
            }
        }
        .onAppear { focused = true }
        .onReceive(timer) { _ in if seconds > 0 { seconds -= 1 } }
    }
}

/// MAUI QuestionPopupView: dark veil, white card (310, radius 30), grey "?" circle, question, grey "Ha" and red "Yo‘q" buttons.
struct MauiQuestion: View {
    let question: String
    let yes: String
    let no: String
    let onYes: () -> Void
    let onNo: () -> Void
    var body: some View {
        ZStack {
            Color.black.opacity(0.4).ignoresSafeArea()
            VStack(spacing: 14) {
                VStack(spacing: 10) {
                    Circle().stroke(MauiColor.gray, lineWidth: 2.5).frame(width: 100, height: 100)
                        .overlay(Text("?").font(MauiFont.sf(58)).foregroundColor(MauiColor.gray)).frame(width: 140, height: 140)
                    Text(question).font(MauiFont.sf(17)).foregroundColor(MauiColor.title).multilineTextAlignment(.center).frame(width: 260)
                }
                .padding(.top, 10).padding(.horizontal, 20)
                VStack(spacing: 10) {
                    Button(action: onYes) { Text(yes).font(MauiFont.sf(18)).foregroundColor(MauiColor.title).frame(maxWidth: .infinity).frame(height: 56).background(Color(hex: 0xDADADA)).clipShape(Capsule()) }
                    Button(action: onNo) { Text(no).font(MauiFont.sf(18)).foregroundColor(.white).frame(maxWidth: .infinity).frame(height: 56).background(MauiColor.red).clipShape(Capsule()) }
                }
                .buttonStyle(PressStyle())
            }
            .padding(10).frame(width: 310).background(Color.white.opacity(0.95)).clipShape(RoundedRectangle(cornerRadius: 30))
        }
    }
}

/// MAUI CustomCartView (black 85 %, 76×60, "+" and the basket) and CustomLikedView (black 40 %, 60×60, heart 40).
struct FlashBox: View {
    let kind: String?
    var body: some View {
        switch kind {
        case "cart":
            HStack(spacing: 3) { Text("+").font(MauiFont.sf(32, .bold)).foregroundColor(.white); MauiImage("ic_basket1").frame(width: 30, height: 30) }
                .frame(width: 76, height: 60).background(Color.black.opacity(0.85)).clipShape(RoundedRectangle(cornerRadius: 8))
        case "liked", "unliked":
            MauiImage(kind == "liked" ? "liked" : "ic_favorite", tint: kind == "liked" ? nil : .white).frame(width: 40, height: 40)
                .frame(width: 60, height: 60).background(Color.black.opacity(0.4)).clipShape(RoundedRectangle(cornerRadius: 5))
        default: EmptyView()
        }
    }
}

/// Alert with title, text and OK (MAUI DisplayAlert).
struct AlertMessage: Identifiable { let id = UUID(); let title: String; let text: String }
extension View {
    func mauiAlert(_ item: Binding<AlertMessage?>) -> some View {
        alert(item: item) { a in Alert(title: Text(a.title), message: Text(a.text), dismissButton: .default(Text(L.t("Ok")))) }
    }
}
