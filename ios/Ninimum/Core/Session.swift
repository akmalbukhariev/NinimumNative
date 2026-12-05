import Foundation
import Security

/// What the phone remembers between starts, like Android: phone + password for the automatic sign-in and the
/// device key from the last SMS-confirmed sign-in (so the server doesn't ask for a code again).
/// Password and device key live in the iOS Keychain (encrypted), the phone number in UserDefaults.
enum Session {
    struct Saved { let phone: String; let password: String; let deviceToken: String }

    private static let phoneKey = "phone_number"
    private static let passwordKey = "password"
    private static let deviceKey = "device_token"

    static func saved() -> Saved? {
        let phone = UserDefaults.standard.string(forKey: phoneKey) ?? ""
        let password = Keychain.read(passwordKey) ?? ""
        guard !phone.isEmpty, !password.isEmpty else { return nil }
        return Saved(phone: phone, password: password, deviceToken: Keychain.read(deviceKey) ?? "")
    }

    static var deviceToken: String { Keychain.read(deviceKey) ?? "" }

    static func signedIn(phone: String, password: String, deviceToken: String?) {
        UserDefaults.standard.set(phone, forKey: phoneKey)
        Keychain.write(passwordKey, password)
        if let deviceToken, !deviceToken.isEmpty { Keychain.write(deviceKey, deviceToken) }
    }

    /// Sign-out forgets the password; the device key stays so the next sign-in on this phone needs no SMS.
    static func signedOut() { Keychain.delete(passwordKey) }
}

/// Small Keychain wrapper (generic passwords for this app only).
enum Keychain {
    private static let service = "uz.ninimum.app"

    static func write(_ key: String, _ value: String) {
        delete(key)
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword, kSecAttrService as String: service, kSecAttrAccount as String: key,
            kSecValueData as String: Data(value.utf8), kSecAttrAccessible as String: kSecAttrAccessibleAfterFirstUnlock,
        ]
        SecItemAdd(query as CFDictionary, nil)
    }

    static func read(_ key: String) -> String? {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword, kSecAttrService as String: service, kSecAttrAccount as String: key,
            kSecReturnData as String: true, kSecMatchLimit as String: kSecMatchLimitOne,
        ]
        var out: AnyObject?
        guard SecItemCopyMatching(query as CFDictionary, &out) == errSecSuccess, let data = out as? Data else { return nil }
        return String(data: data, encoding: .utf8)
    }

    static func delete(_ key: String) {
        let query: [String: Any] = [kSecClass as String: kSecClassGenericPassword, kSecAttrService as String: service, kSecAttrAccount as String: key]
        SecItemDelete(query as CFDictionary)
    }
}

/// App language (uz default, ru, en), chosen inside the app like Android (not the phone's language).
enum Language {
    static let all: [(code: String, name: String, flag: String)] = [("uz", "O'zbekcha", "flag_uz"), ("ru", "Русский", "flag_ru"), ("en", "English", "flag_en")]
    static var current: String {
        get { UserDefaults.standard.string(forKey: "language") ?? "uz" }
        set { UserDefaults.standard.set(newValue, forKey: "language") }
    }
    /// The language can also be changed in the iPhone's Settings app (Settings → Ninimum → Language). iOS restarts the app
    /// after that change; when the phone's choice differs from the one seen last time, the app takes it over.
    static func followPhoneSetting() {
        let phone = Bundle.main.preferredLocalizations.first.map { String($0.prefix(2)) } ?? "uz"
        let seen = UserDefaults.standard.string(forKey: "phone_language_seen")
        if let seen, seen != phone, all.contains(where: { $0.code == phone }) { current = phone }
        UserDefaults.standard.set(phone, forKey: "phone_language_seen")
    }
    /// A choice made inside the app also becomes the app's iPhone language (system buttons, map, photo picker follow it after a restart).
    static func choose(_ code: String) {
        current = code
        UserDefaults.standard.set([code], forKey: "AppleLanguages")
        UserDefaults.standard.set(code, forKey: "phone_language_seen")
    }
    /// First start shows the Hudud/Til page and the onboarding, like Android.
    static var firstRun: Bool {
        get { !UserDefaults.standard.bool(forKey: "first_run_done") }
        set { UserDefaults.standard.set(!newValue, forKey: "first_run_done") }
    }
}

/// Texts from Localizable.strings (exported from the Android strings, uz/ru/en), in the app's own language.
enum L {
    private static var bundles: [String: Bundle] = [:]
    private static func bundle(_ lang: String) -> Bundle {
        if let b = bundles[lang] { return b }
        let b = Bundle.main.path(forResource: lang, ofType: "lproj").flatMap(Bundle.init(path:)) ?? .main
        bundles[lang] = b
        return b
    }
    /// `L.t("SignIn")`, or with values: `L.t("CheckoutInsufficientStock", 3)`.
    static func t(_ key: String, _ args: CVarArg...) -> String {
        // A text equal to its key is fine ("Settings" in English); only a really missing one falls back to Uzbek.
        let missing = "\u{1}missing"
        let text = bundle(Language.current).localizedString(forKey: key, value: missing, table: nil)
        let fallback = text == missing ? bundle("uz").localizedString(forKey: key, value: key, table: nil) : text
        guard !args.isEmpty else { return fallback }
        // Every value goes in as text, so a number in a "%1$@" place can never crash the app (Android allows both).
        var out = fallback
        for (i, a) in args.enumerated() {
            let v = "\(a)"
            for p in ["%\(i + 1)$@", "%\(i + 1)$d", "%\(i + 1)$s"] { out = out.replacingOccurrences(of: p, with: v) }
            if i == 0 { for p in ["%@", "%d", "%s"] { if let r = out.range(of: p) { out.replaceSubrange(r, with: v) } } }
        }
        return out
    }
    /// Small texts the Android app wrote in code: (uz, ru, en).
    static func l(_ uz: String, _ ru: String, _ en: String) -> String {
        switch Language.current { case "ru": return ru; case "en": return en; default: return uz }
    }
}

/// "12 000 so‘m" like the Android app.
func money(_ value: Double?) -> String {
    let f = NumberFormatter()
    f.numberStyle = .decimal; f.groupingSeparator = " "; f.maximumFractionDigits = 0
    return "\(f.string(from: NSNumber(value: (value ?? 0).rounded())) ?? "0") \(L.l("so‘m", "сум", "UZS"))"
}
func money(_ value: Int) -> String { money(Double(value)) }

/// Server time (epoch ms, ISO with offset, or local "yyyy-MM-dd HH:mm:ss") → "dd.MM.yyyy HH:mm" in Asia/Tashkent (Android tashkentTime).
func tashkentTime(_ value: String?) -> String {
    guard let v = value?.trimmingCharacters(in: .whitespaces), !v.isEmpty else { return "—" }
    let zone = TimeZone(identifier: "Asia/Tashkent")!
    let out = DateFormatter(); out.locale = Locale(identifier: "en_US_POSIX"); out.timeZone = zone; out.dateFormat = "dd.MM.yyyy HH:mm"
    if let ms = Int64(v) { return out.string(from: Date(timeIntervalSince1970: Double(ms) / 1000)) }
    let iso = ISO8601DateFormatter()
    for opts: ISO8601DateFormatter.Options in [[.withInternetDateTime, .withFractionalSeconds], [.withInternetDateTime]] {
        iso.formatOptions = opts
        if let d = iso.date(from: v) { return out.string(from: d) }
    }
    let local = DateFormatter(); local.locale = Locale(identifier: "en_US_POSIX"); local.timeZone = zone; local.dateFormat = "yyyy-MM-dd'T'HH:mm:ss"
    let cut = String(v.replacingOccurrences(of: " ", with: "T").prefix(19))
    if let d = local.date(from: cut) { return out.string(from: d) }
    local.dateFormat = "yyyy-MM-dd'T'HH:mm"
    if let d = local.date(from: String(cut.prefix(16))) { return out.string(from: d) }
    return v
}

/// Only the day part "dd.MM.yyyy" (Android tashkentDate).
func tashkentDate(_ value: String?) -> String { String(tashkentTime(value).split(separator: " ").first ?? "—") }
