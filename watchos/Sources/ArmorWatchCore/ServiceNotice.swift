// ARMOR-WATCH - watchos/Sources/ArmorWatchCore/ServiceNotice.swift
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
import Foundation

/// How hard the wrist is told.
public enum NoticeStrength: Int, CaseIterable, Sendable {
    case soft, strong, strongest
}

/// The events of the battery service mode (a module of a battery group taken away, replaced, added or moved). The phone writes each one as an ordinary alert, in the language of the person, and gives its
/// id the prefix "svc-"; that prefix is how the watch knows it is an event of the mode. The watch only warns: it raises a notification with a soft tap for every event, a stronger one for the
/// questions that wait for an answer (severity warning) and the strongest for a cut in the chain of a group (severity critical), and it never offers to confirm one. A port of the Kotlin core
/// (ServiceNotice.kt) and of the Wear OS notification. Written without a Mac: not built or run yet.
public enum ServiceNotice {
    public static let idPrefix = "svc-"

    /// How many taps each strength gives: the stronger the more (the Wear OS notification gives the same in vibration time).
    public static let taps: [NoticeStrength: Int] = [.soft: 1, .strong: 2, .strongest: 3]

    public static func isService(_ alertId: String) -> Bool { alertId.hasPrefix(idPrefix) }
    public static func isService(_ alert: Alert) -> Bool { isService(alert.alertId) }

    /// The strength of the notification of an alert, or nil when it is not an event of the mode (the watch raises nothing for those).
    public static func strength(of alert: Alert) -> NoticeStrength? {
        guard isService(alert) else { return nil }
        switch alert.severity {
        case .info: return .soft
        case .warning: return .strong
        case .critical: return .strongest
        }
    }

    /// What the watch does with a message that the session accepted: raise a notification, take one away, or nothing.
    public enum Action: Equatable, Sendable {
        case raise(Alert, NoticeStrength)
        case take(String)
        case takeAll
        case none
    }

    /// `accepted` is what the session answered when it took the message (true: the alerts are on and the message changed something).
    public static func action(for message: WatchMessage?, accepted: Bool) -> Action {
        guard let message, accepted else { return .none }
        switch message {
        case .relay(let enabled): return enabled ? .none : .takeAll
        case .alert(let alert): return strength(of: alert).map { .raise(alert, $0) } ?? .none
        case .alertClear(let alertId): return isService(alertId) ? .take(alertId) : .none
        case .solar, .alertAck, .alertResult: return .none
        }
    }

    /// The identifier of the notification of an alert, so that a question that is asked again takes the place of the old one.
    public static func notificationId(_ alertId: String) -> String { "armor-" + alertId }
}
