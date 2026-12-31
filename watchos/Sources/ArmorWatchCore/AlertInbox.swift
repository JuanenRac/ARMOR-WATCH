// ARMOR-WATCH - watchos/Sources/ArmorWatchCore/AlertInbox.swift
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
import Foundation

/// The alerts the watch is showing. It lives in memory only: nothing is written to the watch, and closing the app forgets everything.
///
/// The inbox starts switched off. Until the phone says (`.relay(enabled: true)`) that the option of the alerts of the watch is on, every alert is dropped; when the phone switches it off again, what was
/// pending is dropped too. `now` is a clock in seconds that never goes back.
public final class AlertInbox {
    private struct Entry {
        let alert: Alert
        var expiresAt: Int64
        var acknowledged = false
        var outcome: Bool?
    }

    private let now: () -> Int64
    private var entries: [Entry] = []   // oldest first
    private var sun: (summary: SolarSummary, expiresAt: Int64)?

    /// The solar view the phone sent last, until it expires.
    public func solar() -> SolarSummary? {
        guard let sun, sun.expiresAt > now() else { return nil }
        return sun.summary
    }

    /// Whether the phone allows alerts on the watch.
    public private(set) var enabled = false

    public init(now: @escaping () -> Int64) { self.now = now }

    /// What the screen shows: the alerts not yet expired, the most serious first and the newest first among equals.
    public func pending() -> [Alert] {
        dropExpired()
        let newestFirst = Array(entries.reversed().enumerated())
        return newestFirst.sorted { left, right in
            left.element.alert.severity.rank != right.element.alert.severity.rank ? left.element.alert.severity.rank > right.element.alert.severity.rank : left.offset < right.offset
        }.map { $0.element.alert }
    }

    /// True when the person has already confirmed this alert from the watch (the confirmation was handed over).
    public func isAcknowledged(_ alertId: String) -> Bool { entries.first { $0.alert.alertId == alertId }?.acknowledged == true }

    /// What the phone answered to the confirmation of this alert: true carried out, false not carried out, nil no answer (yet).
    public func outcome(_ alertId: String) -> Bool? { entries.first { $0.alert.alertId == alertId }?.outcome }

    /// Takes a message from the phone. Returns true when the screen has something new to show or to remove.
    @discardableResult
    public func accept(_ message: WatchMessage) -> Bool {
        switch message {
        case .relay(let on):
            let changed = enabled != on
            enabled = on
            let hadSolar = !enabled && sun != nil
            if !enabled { sun = nil }
            if !enabled && (!entries.isEmpty || hadSolar) {
                entries.removeAll()
                return true
            }
            return changed
        case .alert(let alert):
            guard enabled else { return false }
            dropExpired()
            entries.removeAll { $0.alert.alertId == alert.alertId }
            entries.append(Entry(alert: alert, expiresAt: now() + Int64(alert.ttlSeconds)))
            while entries.count > WatchProtocol.pendingMax {
                // the oldest alert that is not critical goes first; only when all are critical the oldest of them
                let victim = entries.firstIndex { $0.alert.severity != .critical } ?? 0
                entries.remove(at: victim)
            }
            return true
        case .solar(let summary):
            guard enabled else { return false }
            let before = solar()
            sun = (summary, now() + Int64(summary.ttlSeconds))
            return before?.title != summary.title || before?.text != summary.text
        case .alertClear(let id):
            // a confirmation that was carried out stays a moment to be read: the clear that follows its answer does not take it away
            guard enabled, let index = entries.firstIndex(where: { $0.alert.alertId == id }), entries[index].outcome != true else { return false }
            entries.remove(at: index)
            return true
        case .alertResult(let id, let done):
            // only an alert this watch confirmed takes an answer: a failure gives the button back, a success keeps the line for a short while
            dropExpired()
            guard enabled, let index = entries.firstIndex(where: { $0.alert.alertId == id }), entries[index].acknowledged, entries[index].outcome != true else { return false }
            entries[index].outcome = done
            if done { entries[index].expiresAt = now() + Int64(WatchProtocol.resultShownSeconds) } else { entries[index].acknowledged = false }
            return true
        case .alertAck:
            return false   // only the watch sends this one
        }
    }

    /// The person confirms an alert on the watch. Returns the id to hand to the phone, once: nil when the alert is unknown, expired, needs no confirmation or was already confirmed.
    public func acknowledge(_ alertId: String) -> String? {
        dropExpired()
        // the events of the battery service mode only warn: the watch never offers to confirm them, whatever the message says
        guard let index = entries.firstIndex(where: { $0.alert.alertId == alertId }), entries[index].alert.needsAck, !entries[index].acknowledged, !ServiceNotice.isService(entries[index].alert) else { return nil }
        entries[index].acknowledged = true
        entries[index].outcome = nil
        return alertId
    }

    /// Takes back the mark of `acknowledge` when the confirmation could not be handed to the phone, so the person can press again.
    public func undoAcknowledge(_ alertId: String) {
        if let index = entries.firstIndex(where: { $0.alert.alertId == alertId }) { entries[index].acknowledged = false }
    }

    private func dropExpired() {
        let limit = now()
        entries.removeAll { $0.expiresAt <= limit }
    }
}
