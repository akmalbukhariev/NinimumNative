import Foundation

/// The Ninimum server every app talks to (same as Android: https://ninimum.uz).
enum ApiConfig {
    static let baseURL = URL(string: "https://ninimum.uz/ninimum/api/v1/")!
    static let success = "100"
}

/// Error code the app uses when the server can't be reached (no internet, timeout).
let NETWORK_ERROR = "NETWORK_ERROR"

/// Every answer has the same envelope: resultCode ("100" = OK), resultMsg (already in Uzbek), resultData.
struct ApiResult<T> {
    let code: String
    let message: String?
    let data: T?
    var headers: [AnyHashable: Any] = [:]
    var ok: Bool { code == ApiConfig.success }
}

/// Thin client for the Ninimum REST API. The signed-in token goes as "Authorization: Bearer …", like Android.
final class NinimumApi {
    static let shared = NinimumApi()
    var token: String = ""

    private let session: URLSession = {
        let c = URLSessionConfiguration.default
        c.timeoutIntervalForRequest = 30
        c.timeoutIntervalForResource = 60
        return URLSession(configuration: c)
    }()

    func get<T: Decodable>(_ path: String, _ type: T.Type, auth: Bool = true) async -> ApiResult<T> {
        await call(path, method: "GET", body: nil, type, auth: auth)
    }
    func post<T: Decodable>(_ path: String, _ body: [String: Any?] = [:], _ type: T.Type = Empty.self, auth: Bool = true) async -> ApiResult<T> {
        await call(path, method: "POST", body: Self.json(body), type, auth: auth)
    }
    func put<T: Decodable>(_ path: String, _ body: [String: Any?] = [:], _ type: T.Type = Empty.self, auth: Bool = true) async -> ApiResult<T> {
        await call(path, method: "PUT", body: Self.json(body), type, auth: auth)
    }
    func delete<T: Decodable>(_ path: String, _ body: [String: Any?] = [:], _ type: T.Type = Empty.self, auth: Bool = true) async -> ApiResult<T> {
        await call(path, method: "DELETE", body: Self.json(body), type, auth: auth)
    }
    /// Body already encoded (orders, whose lists are built by Encodable models).
    func postEncodable<B: Encodable, T: Decodable>(_ path: String, _ body: B, _ type: T.Type, auth: Bool = true) async -> ApiResult<T> {
        await call(path, method: "POST", body: try? JSONEncoder().encode(body), type, auth: auth)
    }

    /// Multipart like Android: a "data" part with the JSON fields and JPEG "images" parts (reviews).
    func multipart(_ path: String, dataJson: String, images: [Data]) async -> ApiResult<Empty> {
        let boundary = "ninimum-\(UUID().uuidString)"
        var body = Data()
        func add(_ s: String) { body.append(s.data(using: .utf8)!) }
        add("--\(boundary)\r\nContent-Disposition: form-data; name=\"data\"\r\n\r\n\(dataJson)\r\n")
        for (i, image) in images.enumerated() {
            add("--\(boundary)\r\nContent-Disposition: form-data; name=\"images\"; filename=\"review_\(i).jpg\"\r\nContent-Type: image/jpeg\r\n\r\n")
            body.append(image); add("\r\n")
        }
        add("--\(boundary)--\r\n")
        var request = URLRequest(url: ApiConfig.baseURL.appendingPathComponent(path))
        request.httpMethod = "POST"
        request.setValue("multipart/form-data; boundary=\(boundary)", forHTTPHeaderField: "Content-Type")
        if !token.isEmpty { request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization") }
        request.httpBody = body
        return await send(request, Empty.self)
    }

    private static func json(_ body: [String: Any?]) -> Data? {
        let clean = body.compactMapValues { $0 }
        return try? JSONSerialization.data(withJSONObject: clean)
    }

    private func call<T: Decodable>(_ path: String, method: String, body: Data?, _ type: T.Type, auth: Bool) async -> ApiResult<T> {
        var request = URLRequest(url: ApiConfig.baseURL.appendingPathComponent(path))
        request.httpMethod = method
        if let body { request.httpBody = body; request.setValue("application/json", forHTTPHeaderField: "Content-Type") }
        if auth && !token.isEmpty { request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization") }
        return await send(request, type)
    }

    /// Runs a request and reads the envelope; a lost connection becomes NETWORK_ERROR instead of a crash.
    private func send<T: Decodable>(_ request: URLRequest, _ type: T.Type) async -> ApiResult<T> {
        do {
            let (data, response) = try await session.data(for: request)
            let http = response as? HTTPURLResponse
            let status = http?.statusCode ?? 0
            let headers = http?.allHeaderFields ?? [:]
            guard let root = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any] else {
                return ApiResult(code: status == 401 ? "TOKEN_INVALID" : "HTTP_\(status)", message: nil, data: nil, headers: headers)
            }
            let code = Lenient.string(root["resultCode"]) ?? "HTTP_\(status)"
            let message = Lenient.string(root["resultMsg"])
            var value: T? = nil
            var note = ""
            if let raw = root["resultData"], !(raw is NSNull), type != Empty.self {
                if let arr = raw as? [Any] { note = "rows=\(arr.count)" }
                if let d = try? JSONSerialization.data(withJSONObject: raw, options: [.fragmentsAllowed]) {
                    do { value = try JSONDecoder().decode(T.self, from: d) } catch { note += " DECODE_FAILED \(type)" }
                }
            }
            DebugLog.write("\(request.url?.lastPathComponent ?? "") \(status) \(code) \(note)")
            return ApiResult(code: code, message: message, data: value, headers: headers)
        } catch {
            DebugLog.write("\(request.url?.lastPathComponent ?? "") ERROR \((error as NSError).domain) \((error as NSError).code)")
            if (error as? URLError)?.code == .cancelled || error is CancellationError { return ApiResult(code: "CANCELLED", message: nil, data: nil) }
            return ApiResult(code: NETWORK_ERROR, message: nil, data: nil)
        }
    }

    /// A header by name, whatever its case ("access-token").
    static func header(_ headers: [AnyHashable: Any], _ name: String) -> String? {
        for (k, v) in headers where (k as? String)?.lowercased() == name.lowercased() { return v as? String }
        return nil
    }
}

/// For calls whose answer has no data we need.
struct Empty: Decodable {}

/// The server sends flags as true/1/"Y" and numbers sometimes as strings: read them leniently (like Android's lenient JSON).
enum Lenient {
    static func string(_ v: Any?) -> String? {
        switch v {
        case let s as String: return s
        case let n as NSNumber: return n.stringValue
        default: return nil
        }
    }
    static func double(_ v: Any?) -> Double? {
        switch v {
        case let n as NSNumber: return n.doubleValue
        case let s as String: return Double(s)
        default: return nil
        }
    }
}

struct AnyKey: CodingKey {
    var stringValue: String
    var intValue: Int? { nil }
    init(_ s: String) { stringValue = s }
    init?(stringValue: String) { self.stringValue = stringValue }
    init?(intValue: Int) { return nil }
}

/// Lenient field readers used by every model: a wrong type gives nil instead of failing the whole list.
extension KeyedDecodingContainer where K == AnyKey {
    func str(_ key: String) -> String? {
        let k = AnyKey(key)
        if let v = try? decodeIfPresent(String.self, forKey: k) { return v }
        if let v = try? decodeIfPresent(Int64.self, forKey: k) { return String(v) }
        if let v = try? decodeIfPresent(Double.self, forKey: k) { return String(v) }
        return nil
    }
    func dbl(_ key: String) -> Double? {
        let k = AnyKey(key)
        if let v = try? decodeIfPresent(Double.self, forKey: k) { return v }
        if let s = try? decodeIfPresent(String.self, forKey: k) { return Double(s) }
        return nil
    }
    func int(_ key: String) -> Int? { dbl(key).map { Int($0) } }
    func int64(_ key: String) -> Int64? { dbl(key).map { Int64($0) } }
    func flag(_ key: String) -> Bool {
        let k = AnyKey(key)
        if let v = try? decodeIfPresent(Bool.self, forKey: k) { return v }
        if let v = try? decodeIfPresent(Double.self, forKey: k) { return v != 0 }
        if let s = try? decodeIfPresent(String.self, forKey: k) { return ["true", "1", "y", "yes"].contains(s.lowercased()) }
        return false
    }
    func list<T: Decodable>(_ key: String, _ type: T.Type) -> [T] {
        (try? decodeIfPresent([Lossy<T>].self, forKey: AnyKey(key)))?.compactMap(\.value) ?? []
    }
    func obj<T: Decodable>(_ key: String, _ type: T.Type) -> T? { try? decodeIfPresent(T.self, forKey: AnyKey(key)) }
}

/// One list element that may fail to read without losing the rest of the list.
struct Lossy<T: Decodable>: Decodable {
    let value: T?
    init(from decoder: Decoder) throws { value = try? T(from: decoder) }
}

/// A list answer read element by element (bad rows are skipped, like Android's lenient reader).
struct ListOf<T: Decodable>: Decodable {
    let items: [T]
    init(from decoder: Decoder) throws {
        var c = try decoder.unkeyedContainer()
        var out: [T] = []
        while !c.isAtEnd { if let v = try? c.decode(Lossy<T>.self).value { out.append(v) } else { _ = try? c.decode(Lossy<Empty>.self) } }
        items = out
    }
}

/// Same rule as Android: 9 digits → 998XXXXXXXXX; 12 digits starting 998 stay; otherwise as typed.
enum PhoneNumbers {
    static func normalize(_ value: String?) -> String {
        var digits = (value ?? "").filter(\.isNumber)
        if digits.hasPrefix("00") { digits = String(digits.dropFirst(2)) }
        if digits.count == 9 { return "998" + digits }
        if digits.count == 12 && digits.hasPrefix("998") { return digits }
        return (value ?? "").trimmingCharacters(in: .whitespaces)
    }
    static func isValid(_ value: String?) -> Bool {
        let n = normalize(value)
        return n.count == 12 && n.hasPrefix("998") && n.allSatisfy(\.isNumber)
    }
    /// "+998 70 034 73 17" from any stored form of the number.
    static func pretty(_ raw: String?) -> String {
        let d = Array((raw ?? "").filter(\.isNumber))
        guard d.count == 12 else { return raw ?? "" }
        let s = String(d)
        func part(_ a: Int, _ b: Int) -> String { String(s[s.index(s.startIndex, offsetBy: a)..<s.index(s.startIndex, offsetBy: b)]) }
        return "+\(part(0, 3)) \(part(3, 5)) \(part(5, 8)) \(part(8, 10)) \(part(10, 12))"
    }
}

/// Debug builds only: one line per server call (endpoint name, HTTP status, result code; no bodies, tokens or personal data)
/// in Documents/api.log, so a test run on the phone can be checked afterwards.
enum DebugLog {
    static func write(_ line: String) {
        #if DEBUG
        guard let dir = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask).first else { return }
        let url = dir.appendingPathComponent("api.log")
        let f = DateFormatter(); f.dateFormat = "HH:mm:ss"
        let data = Data("\(f.string(from: Date())) \(line)\n".utf8)
        if let h = try? FileHandle(forWritingTo: url) { h.seekToEndOfFile(); h.write(data); try? h.close() } else { try? data.write(to: url) }
        #endif
    }
}
