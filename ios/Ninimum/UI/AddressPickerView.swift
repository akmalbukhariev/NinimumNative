import SwiftUI
import MapKit
import CoreLocation

/**
 * MAUI AddressPage, same behaviour:
 * - map mode (start, after a map move, "Xarita", the keyboard's done key, "Mening joylashuvim"): a short white panel with
 *   the address field and red "Saqlash" (and the "no delivery here" note when the pin is outside Shahrisabz);
 * - search mode (tap the field, or drag the panel up): the panel rises to 620 and shows "Xarita", the hint and
 *   "Mening joylashuvim"; "Saqlash" is hidden. "Xarita" / done finds the typed address, moves the map there and goes back to map mode.
 * Moving the map lifts the pin, clears the text, and 0.7 s after the map stops drops the pin and asks Yandex for the address.
 * The map stays inside Shahrisabz. "Saqlash" asks "Is this the correct delivery address?" before returning.
 */
struct AddressPickerView: View {
    @Environment(\.dismiss) private var dismiss
    var start: PickedAddress?
    let onPick: (PickedAddress) -> Void

    private enum Mode { case map, search }
    @State private var mode: Mode = .map
    @State private var center = Geo.shahrisabz
    @State private var moveTo: MapMove?
    @State private var text = ""
    @State private var pendingSearch = false
    @State private var settingText = false
    @State private var pinUp = false
    @State private var lookup: Task<Void, Never>?
    @State private var busy = false
    @State private var dragExtra: CGFloat = 0
    @State private var confirm = false
    @State private var alert: AlertMessage?
    @State private var ready = false
    @FocusState private var fieldFocused: Bool
    @StateObject private var locator = Locator()

    private var inArea: Bool { Geo.inArea(center.latitude, center.longitude) }
    private var panelHeight: CGFloat {
        let base: CGFloat = mode == .search ? 620 : (inArea ? 220 : 300)
        return max(inArea ? 220 : 300, min(620, base + dragExtra))
    }

    var body: some View {
        // Pinned to the full screen size so the keyboard covers the map instead of pushing the page (and its header) up.
        GeometryReader { geo in
            page.frame(width: geo.size.width, height: geo.size.height)
        }
        .ignoresSafeArea(.keyboard, edges: .bottom)
    }

    private var page: some View {
        VStack(spacing: 0) {
            PageHeader(title: L.t("DeliveryAddress"), onBack: { dismiss() }).frame(height: 50)
            ZStack(alignment: .bottom) {
                CenterMap(start: startCoordinate, moveTo: $moveTo,
                          onStart: { mapStarted() }, onMoved: { c, byUser in mapStopped(c, byUser: byUser) })
                VStack {
                    Text("Qashqadaryo • Shahrisabz").font(.system(size: 14, weight: .bold)).foregroundColor(MauiColor.title)
                        .padding(.horizontal, 12).padding(.vertical, 7).background(Color.white.opacity(0.93))
                        .clipShape(RoundedRectangle(cornerRadius: 16)).overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: 0xE7E7E7)))
                        .padding(.top, 14)
                    Spacer()
                }
                // Centre pin (lifts 10 while the map moves); centred on the visible map above the panel.
                VStack(spacing: -10) {
                    Circle().fill(MauiColor.red).frame(width: 44, height: 44).overlay(Circle().fill(.white).frame(width: 14, height: 14))
                    MauiColor.red.frame(width: 3, height: 24)
                }
                .offset(y: pinUp ? -10 : 0).animation(.easeOut(duration: 0.1), value: pinUp)
                .frame(maxWidth: .infinity, maxHeight: .infinity).offset(y: -29).allowsHitTesting(false)
                Button { Haptics.click(); Task { await myLocation() } } label: {
                    Text("➤").font(.system(size: 30)).foregroundColor(MauiColor.title).rotationEffect(.degrees(-45)).frame(width: 58, height: 58).background(Circle().fill(.white).shadow(radius: 6))
                }
                .buttonStyle(PressStyle()).frame(maxWidth: .infinity, alignment: .trailing).padding(.trailing, 20).padding(.bottom, panelHeight + 20).opacity(mode == .map ? 1 : 0)
                panel
            }
            .ignoresSafeArea(.keyboard, edges: .bottom)
        }
        .background(Color.white.ignoresSafeArea())
        .edgeSwipe { dismiss() }
        .ignoresSafeArea(.keyboard, edges: .bottom)
        .overlay(MauiLoading(show: busy))
        .mauiAlert($alert)
        .alert(L.t("ConfirmAddress"), isPresented: $confirm) {
            Button(L.t("Yes")) { onPick(PickedAddress(address: text, latitude: center.latitude, longitude: center.longitude)); dismiss() }
            Button(L.t("No"), role: .cancel) {}
        } message: { Text(L.t("IsThisTheCorrectDeliveryAddress")) }
        .task { await open() }
        .onChange(of: fieldFocused) { f in if f { show(.search) } }
        .onChange(of: text) { _ in if !settingText { pendingSearch = true } }
    }

    private var panel: some View {
        VStack(alignment: .leading, spacing: 14) {
            Capsule().fill(Color(hex: 0xBDBDBD)).frame(width: 54, height: 5).frame(maxWidth: .infinity)
            HStack(spacing: 12) {
                TextField("", text: $text, prompt: Text(L.t("WhereShouldTheOrderBeDelivered") + " *").foregroundColor(Color(hex: 0x8F8F99)))
                    .font(.system(size: 17)).foregroundColor(MauiColor.title).tint(MauiColor.red).focused($fieldFocused)
                    .submitLabel(.done).onSubmit { Task { await searchThenMap() } }
                    .padding(.horizontal, 14).frame(height: 56).background(Color(hex: 0xEDEDF0)).clipShape(RoundedRectangle(cornerRadius: 14))
                if mode == .search {
                    Button { Haptics.click(); Task { await searchThenMap() } } label: { Text(L.t("Map")).font(.system(size: 17)).foregroundColor(Color(hex: 0x111111)).frame(width: 80, height: 56) }
                        .buttonStyle(PressStyle())
                }
            }
            if mode == .search {
                Text(L.t("QashqadaryoDistrictStreetHouseOrNearbyLandmark")).font(.system(size: 16)).foregroundColor(Color(hex: 0x8F8F99))
                Button { Haptics.click(); hideKeyboard(); show(.map); Task { await myLocation() } } label: {
                    HStack {
                        Text("➤").font(.system(size: 28)).rotationEffect(.degrees(-45)).frame(width: 40)
                        Text(L.t("MyLocation")).font(.system(size: 19))
                        Spacer()
                        Text("›").font(.system(size: 34)).foregroundColor(Color(hex: 0x8F8F99))
                    }.foregroundColor(MauiColor.title).frame(height: 56).contentShape(Rectangle())
                }.buttonStyle(PressStyle())
                Color(hex: 0xE5E5E5).frame(height: 1)
            } else {
                if ready && !inArea { Text(L.t("DeliveryIsNotAvailableHereYetChooseAnother").replacingOccurrences(of: "\\n", with: "\n")).font(.system(size: 16)).foregroundColor(Color(hex: 0xB00000)) }
                Button { Haptics.click(); Task { await save() } } label: {
                    Text(L.t("Save")).font(.system(size: 17)).foregroundColor(.white).frame(maxWidth: .infinity).frame(height: 56).background(MauiColor.red).clipShape(RoundedRectangle(cornerRadius: 12))
                }.buttonStyle(PressStyle())
            }
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 24).padding(.top, 12)
        .frame(height: panelHeight, alignment: .top)
        .frame(maxWidth: .infinity)
        .background(TopRounded(radius: 28).fill(.white).ignoresSafeArea(edges: .bottom))
        .contentShape(Rectangle())
        // Drag the panel: up opens search mode, down goes back to the map (MAUI PanGestureRecognizer, switch at 450).
        .gesture(DragGesture(minimumDistance: 8).onChanged { g in dragExtra = -g.translation.height }.onEnded { _ in
            let h = panelHeight
            dragExtra = 0
            if h > 450 { show(.search) } else { hideKeyboard(); show(.map) }
        })
    }

    private var startCoordinate: CLLocationCoordinate2D {
        if let s = start, Geo.inArea(s.latitude, s.longitude) { return CLLocationCoordinate2D(latitude: s.latitude, longitude: s.longitude) }
        return Geo.shahrisabz
    }

    private func show(_ m: Mode) { withAnimation(.easeOut(duration: 0.18)) { mode = m } }
    private func hideKeyboard() { fieldFocused = false }
    private func setText(_ value: String) { settingText = true; text = value; pendingSearch = false; DispatchQueue.main.async { settingText = false } }

    /// Saved coordinates first (1 km), then the saved address text, else Shahrisabz (3 km).
    private func open() async {
        if let s = start, Geo.inArea(s.latitude, s.longitude) {
            center = startCoordinate; setText(s.address)
            if s.address.isEmpty { await refreshAddress(center) }
        } else if let s = start, !s.address.isEmpty, let found = await Geo.search(s.address) {
            move(to: CLLocationCoordinate2D(latitude: found.latitude, longitude: found.longitude), km: 1); setText(found.address)
        } else {
            move(to: Geo.shahrisabz, km: 3); await refreshAddress(Geo.shahrisabz)
        }
        ready = true
    }

    private func move(to c: CLLocationCoordinate2D, km: Double) { center = c; moveTo = MapMove(center: c, km: km) }

    private func mapStarted() {
        lookup?.cancel()
        pinUp = true
        setText("")
    }

    private func mapStopped(_ c: CLLocationCoordinate2D, byUser: Bool) {
        center = c
        guard byUser else { pinUp = false; return }
        lookup?.cancel()
        lookup = Task {
            try? await Task.sleep(nanoseconds: 700_000_000)
            if Task.isCancelled { return }
            pinUp = false
            await refreshAddress(c)
            hideKeyboard(); show(.map)
        }
    }

    private func refreshAddress(_ c: CLLocationCoordinate2D) async {
        let a = await Geo.address(c.latitude, c.longitude)
        if center.latitude == c.latitude && center.longitude == c.longitude && !pendingSearch { setText(a) }
    }

    /// Finds the typed text (only if it was typed); true when the map could move there.
    private func searchTyped() async -> Bool {
        guard pendingSearch else { return true }
        let q = text.trimmingCharacters(in: .whitespaces)
        guard !q.isEmpty else { return false }
        busy = true; defer { busy = false }
        guard let r = await Geo.search(q), Geo.inArea(r.latitude, r.longitude) else {
            alert = AlertMessage(title: L.t("AddressNotFound"), text: L.t("EnterADistrictStreetHouseOrLandmarkIn")); return false
        }
        move(to: CLLocationCoordinate2D(latitude: r.latitude, longitude: r.longitude), km: 1)
        setText(r.address)
        return true
    }

    /// "Xarita" and the keyboard's done key.
    private func searchThenMap() async {
        hideKeyboard()
        if await searchTyped() { show(.map) } else { show(.search) }
    }

    private func myLocation() async {
        busy = true
        let c = await locator.current()
        busy = false
        guard let c else { alert = AlertMessage(title: L.t("Location"), text: L.t(locator.denied ? "LocationPermissionMessage" : "CouldNotDetermineYourCurrentLocation")); return }
        guard Geo.inArea(c.latitude, c.longitude) else { alert = AlertMessage(title: L.t("QashqadaryoRegion"), text: L.t("ForNowAnAddressCanOnlyBeSelected")); return }
        move(to: c, km: 1)
        setText("")
        await refreshAddress(c)
        show(.map)
    }

    private func save() async {
        if pendingSearch { let found = await searchTyped(); if !found { return } }
        guard inArea, !text.trimmingCharacters(in: .whitespaces).isEmpty else {
            alert = AlertMessage(title: L.t("Address"), text: L.t("PleaseSelectADeliveryAddress")); return
        }
        confirm = true
    }
}

/// Rectangle with only the top corners rounded (the MAUI panel's RoundRectangle 28,28,0,0).
struct TopRounded: Shape {
    let radius: CGFloat
    func path(in rect: CGRect) -> Path {
        Path(UIBezierPath(roundedRect: rect, byRoundingCorners: [.topLeft, .topRight], cornerRadii: CGSize(width: radius, height: radius)).cgPath)
    }
}

struct MapMove: Equatable { let center: CLLocationCoordinate2D; let km: Double
    static func == (a: MapMove, b: MapMove) -> Bool { a.center.latitude == b.center.latitude && a.center.longitude == b.center.longitude && a.km == b.km }
}

/// Apple map kept inside Shahrisabz (no zooming out past ~5 km); reports when the person starts moving it and where it stops.
struct CenterMap: UIViewRepresentable {
    let start: CLLocationCoordinate2D
    @Binding var moveTo: MapMove?
    let onStart: () -> Void
    let onMoved: (CLLocationCoordinate2D, Bool) -> Void

    func makeUIView(context: Context) -> MKMapView {
        let map = MKMapView()
        map.delegate = context.coordinator
        map.showsUserLocation = true
        map.pointOfInterestFilter = .excludingAll
        let area = MKCoordinateRegion(center: CLLocationCoordinate2D(latitude: 39.075, longitude: 66.85), span: MKCoordinateSpan(latitudeDelta: 0.15, longitudeDelta: 0.2))
        map.cameraBoundary = MKMapView.CameraBoundary(coordinateRegion: area)
        map.cameraZoomRange = MKMapView.CameraZoomRange(maxCenterCoordinateDistance: 12_000)
        map.setRegion(MKCoordinateRegion(center: start, latitudinalMeters: 2000, longitudinalMeters: 2000), animated: false)
        return map
    }

    func updateUIView(_ map: MKMapView, context: Context) {
        if let m = moveTo {
            context.coordinator.programmatic = true
            map.setRegion(MKCoordinateRegion(center: m.center, latitudinalMeters: m.km * 2000, longitudinalMeters: m.km * 2000), animated: false)
            DispatchQueue.main.async { moveTo = nil; context.coordinator.programmatic = false }
        }
    }

    func makeCoordinator() -> Coordinator { Coordinator(self) }

    final class Coordinator: NSObject, MKMapViewDelegate {
        let parent: CenterMap
        var programmatic = false
        private var byUser = false
        init(_ parent: CenterMap) { self.parent = parent }
        func mapView(_ mapView: MKMapView, regionWillChangeAnimated animated: Bool) {
            // A pan or pinch by the person has gesture recognizers in a began/changed state.
            byUser = !programmatic && (mapView.subviews.first?.gestureRecognizers?.contains { $0.state == .began || $0.state == .changed } ?? false)
            if byUser { parent.onStart() }
        }
        func mapView(_ mapView: MKMapView, regionDidChangeAnimated animated: Bool) {
            parent.onMoved(mapView.centerCoordinate, byUser)
            byUser = false
        }
    }
}

/// One-shot "my location" with the when-in-use permission.
final class Locator: NSObject, ObservableObject, CLLocationManagerDelegate {
    @Published var location: CLLocationCoordinate2D?
    private(set) var denied = false

    /// The phone's position once (asks for permission the first time); nil when it can't be read.
    func current() async -> CLLocationCoordinate2D? {
        await withCheckedContinuation { cont in
            request { ok in cont.resume(returning: ok ? self.location : nil) }
        }
    }
    private let manager = CLLocationManager()
    private var done: ((Bool) -> Void)?

    override init() { super.init(); manager.delegate = self; manager.desiredAccuracy = kCLLocationAccuracyBest }

    func request(_ done: @escaping (Bool) -> Void) {
        self.done = done
        switch manager.authorizationStatus {
        case .notDetermined: manager.requestWhenInUseAuthorization()
        case .denied, .restricted: denied = true; done(false); self.done = nil
        default: denied = false; manager.requestLocation()
        }
    }

    func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        guard done != nil else { return }
        switch manager.authorizationStatus {
        case .authorizedWhenInUse, .authorizedAlways: manager.requestLocation()
        case .denied, .restricted: denied = true; done?(false); done = nil
        default: break
        }
    }
    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        if let l = locations.last { location = l.coordinate }
        let d = done; done = nil
        DispatchQueue.main.async { d?(true) }
    }
    func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) { done?(false); done = nil }
}
