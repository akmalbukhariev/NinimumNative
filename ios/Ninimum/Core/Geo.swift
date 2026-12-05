import Foundation
import CoreLocation

/// An address picked on the map (Android AppState.PickedAddress).
struct PickedAddress: Equatable { let address: String; let latitude: Double; let longitude: Double }

/// Yandex geocoder, same requests as Android ("lon,lat" order; search limited to Shahrisabz).
enum Geo {
    /// Delivery area for now: Shahrisabz (same box as the checkout check).
    static func inArea(_ lat: Double, _ lon: Double) -> Bool { (39.0...39.15).contains(lat) && (66.75...66.95).contains(lon) }
    static let shahrisabz = CLLocationCoordinate2D(latitude: 39.0577, longitude: 66.8309)

    private static func first(_ query: String) async -> [String: Any]? {
        guard let url = URL(string: "https://geocode-maps.yandex.ru/v1/?apikey=\(Secrets.yandexKey)&\(query)&lang=uz_UZ&format=json"),
              let (data, _) = try? await URLSession.shared.data(from: url),
              let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let response = root["response"] as? [String: Any],
              let collection = response["GeoObjectCollection"] as? [String: Any],
              let members = collection["featureMember"] as? [[String: Any]],
              let geo = members.first?["GeoObject"] as? [String: Any] else { return nil }
        return geo
    }

    private static func text(_ geo: [String: Any]) -> String? {
        ((geo["metaDataProperty"] as? [String: Any])?["GeocoderMetaData"] as? [String: Any])?["text"] as? String
    }

    static func address(_ lat: Double, _ lon: Double) async -> String {
        guard let geo = await first("geocode=\(lon),\(lat)") else { return "" }
        return text(geo) ?? ""
    }

    static func search(_ query: String) async -> PickedAddress? {
        let q = "\(query.trimmingCharacters(in: .whitespaces)), Shahrisabz, Qashqadaryo, Uzbekistan".addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? ""
        guard let geo = await first("geocode=\(q)&bbox=66.7500,39.0000~66.9500,39.1500&rspn=1&results=1"),
              let pos = (geo["Point"] as? [String: Any])?["pos"] as? String else { return nil }
        let p = pos.split(separator: " ").compactMap { Double($0) }
        guard p.count == 2 else { return nil }
        return PickedAddress(address: text(geo) ?? query, latitude: p[1], longitude: p[0])
    }
}
