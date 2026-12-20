// ARMOR-WATCH - watchos/App/ServiceNotifier.swift
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
import ArmorWatchCore
import Foundation
import UserNotifications
import WatchKit

/// The notification of an event of the battery service mode: soft for every event, stronger for a question that waits and the strongest for a cut in the chain of a group. It never has a button (the
/// watch only warns) and it has no sound of its own, only the tap of the wrist; one notification per alert, so a question asked again takes the place of the old one. Memory of the alert stays in the
/// core: this only draws what the core decided. The same as the Wear OS service, written without a Mac: not built or worn yet.
final class ServiceNotifier {
    static let shared = ServiceNotifier()

    private let center = UNUserNotificationCenter.current()

    /// Asks once for the permission to notify; a person who says no still sees the alerts on the screen of the app.
    func start() {
        center.requestAuthorization(options: [.alert]) { _, _ in }
    }

    func apply(_ action: ServiceNotice.Action) {
        switch action {
        case .raise(let alert, let strength): raise(alert, strength)
        case .take(let alertId): take(alertId)
        case .takeAll: center.removeAllDeliveredNotifications(); center.removeAllPendingNotificationRequests()
        case .none: break
        }
    }

    private func raise(_ alert: Alert, _ strength: NoticeStrength) {
        let content = UNMutableNotificationContent()
        content.title = alert.title
        content.body = alert.text
        content.sound = nil   // a tap of the wrist, never a sound
        content.threadIdentifier = "armor-service"
        content.interruptionLevel = strength == .strongest ? .timeSensitive : .active
        let request = UNNotificationRequest(identifier: ServiceNotice.notificationId(alert.alertId), content: content, trigger: nil)
        center.add(request)
        tap(strength)
    }

    private func take(_ alertId: String) {
        let identifier = ServiceNotice.notificationId(alertId)
        center.removeDeliveredNotifications(withIdentifiers: [identifier])
        center.removePendingNotificationRequests(withIdentifiers: [identifier])
    }

    /// The taps of the strength, a moment apart, with the haptic of the watch.
    private func tap(_ strength: NoticeStrength) {
        let count = ServiceNotice.taps[strength] ?? 1
        let kind: WKHapticType = strength == .strongest ? .failure : (strength == .strong ? .notification : .click)
        for index in 0..<count {
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.35 * Double(index)) { WKInterfaceDevice.current().play(kind) }
        }
    }
}
