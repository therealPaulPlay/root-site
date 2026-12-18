import Capacitor
import CoreLocation
import UIKit

@objc(AtHomeDetectionPlugin)
public class AtHomeDetectionPlugin: CAPPlugin, CAPBridgedPlugin {
    public let identifier = "AtHomeDetectionPlugin"
    public let jsName = "AtHomeDetection"
    public let pluginMethods: [CAPPluginMethod] = [
        CAPPluginMethod(name: "enable", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "disable", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getState", returnType: CAPPluginReturnPromise)
    ]

    // Notifies the web app on state changes
    public override func load() {
        AtHomeDetectionMonitor.shared.onChange = { [weak self] in self?.notifyListeners("change", data: [:]) }
    }

    @objc func enable(_ call: CAPPluginCall) {
        Task { @MainActor in
            let monitor = AtHomeDetectionMonitor.shared
            guard await monitor.requestAuthorization() else {
                call.reject("Location permission denied", "PERMISSION")
                return
            }
            // The current location becomes the product's home
            guard let location = await monitor.currentLocation() else {
                call.reject("Location unavailable")
                return
            }
            monitor.add(productId: call.getString("productId", ""), location: location)
            call.resolve()
        }
    }

    @objc func disable(_ call: CAPPluginCall) {
        DispatchQueue.main.async {
            AtHomeDetectionMonitor.shared.remove(productId: call.getString("productId", ""))
            call.resolve()
        }
    }

    @objc func getState(_ call: CAPPluginCall) {
        let home = AtHomeDetectionMonitor.shared.homes[call.getString("productId", "")]
        call.resolve(["enabled": home != nil, "home": home == true])
    }
}

/// Monitors a region around the home of each product, notifications of a product are silenced while inside
final class AtHomeDetectionMonitor: NSObject, CLLocationManagerDelegate {
    static let shared = AtHomeDetectionMonitor()

    private let manager = CLLocationManager()
    private let defaults = UserDefaults(suiteName: NativeStoragePlugin.suiteName)
    private var locationContinuation: CheckedContinuation<CLLocation?, Never>?
    var onChange: (() -> Void)?

    // productId -> whether this device is at home, read by the notification service extension
    private(set) var homes: [String: Bool] {
        get { defaults?.dictionary(forKey: "atHomeDetection") as? [String: Bool] ?? [:] }
        set {
            defaults?.set(newValue, forKey: "atHomeDetection")
            onChange?()
        }
    }

    // Region monitoring needs precise location, and background access to work while the app is closed
    private var hasPermissions: Bool {
        manager.authorizationStatus == .authorizedAlways && manager.accuracyAuthorization == .fullAccuracy
    }

    func start() {
        manager.delegate = self
        NotificationCenter.default.addObserver(self, selector: #selector(refresh), name: UIApplication.didBecomeActiveNotification, object: nil)
    }

    // iOS only offers background access ("Always") as an upgrade in a second prompt
    @MainActor
    func requestAuthorization() async -> Bool {
        if manager.authorizationStatus == .notDetermined {
            manager.requestWhenInUseAuthorization()
            await promptAnswered()
        }
        if manager.authorizationStatus == .authorizedWhenInUse {
            manager.requestAlwaysAuthorization()
            await promptAnswered()
        }
        return hasPermissions
    }

    // Declining doesn't trigger a callback, so wait until the prompt is gone and the app is active again
    @MainActor
    private func promptAnswered() async {
        try? await Task.sleep(nanoseconds: 1_000_000_000) // Until the prompt is shown
        while UIApplication.shared.applicationState != .active {
            try? await Task.sleep(nanoseconds: 100_000_000)
        }
        try? await Task.sleep(nanoseconds: 500_000_000) // Until the authorization is updated
    }

    @MainActor
    func currentLocation() async -> CLLocation? {
        await withCheckedContinuation { continuation in
            locationContinuation = continuation
            manager.requestLocation()
        }
    }

    func add(productId: String, location: CLLocation) {
        homes[productId] = true
        manager.startMonitoring(for: CLCircularRegion(center: location.coordinate, radius: 150, identifier: productId))
    }

    func remove(productId: String) {
        manager.monitoredRegions.filter { $0.identifier == productId }.forEach(manager.stopMonitoring)
        homes[productId] = nil
    }

    private func setHome(productId: String, home: Bool) {
        if homes[productId] != nil { homes[productId] = home }
    }

    @objc private func refresh() {
        if hasPermissions {
            manager.monitoredRegions.forEach(manager.requestState)
        } else {
            // Location access was revoked, turn at-home detection off
            manager.monitoredRegions.forEach(manager.stopMonitoring)
            homes = [:]
        }
    }

    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        locationContinuation?.resume(returning: locations.last)
        locationContinuation = nil
    }

    func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        locationContinuation?.resume(returning: nil)
        locationContinuation = nil
    }

    // Called when entering or leaving a region, and in response to requestState
    func locationManager(_ manager: CLLocationManager, didDetermineState state: CLRegionState, for region: CLRegion) {
        if state != .unknown { setHome(productId: region.identifier, home: state == .inside) }
    }

    func locationManager(_ manager: CLLocationManager, monitoringDidFailFor region: CLRegion?, withError error: Error) {
        if let region { setHome(productId: region.identifier, home: false) }
    }
}
