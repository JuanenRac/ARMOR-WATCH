// =============================================================================
// ARMOR-WATCH - src/main/kotlin/armor/watch/AlertInbox.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package armor.watch

/**
 * The alerts the watch is showing. It lives in memory only: nothing is written to the watch, and closing the app forgets everything.
 *
 * The inbox starts switched off. Until the phone says (RelayState(true)) that the option of the alerts of the watch is on, every alert is
 * dropped; when the phone switches it off again, what was pending is dropped too. `now` is a clock in seconds that never goes back.
 */
class AlertInbox(private val now: () -> Long) {
    private class Entry(val alert: Alert, var expiresAt: Long, var acknowledged: Boolean = false, var outcome: Boolean? = null)

    private val entries = LinkedHashMap<String, Entry>()
    private var sun: Pair<SolarSummary, Long>? = null

    /** The solar view the phone sent last, until it expires. */
    fun solar(): SolarSummary? = sun?.takeIf { it.second > now() }?.first

    /** Whether the phone allows alerts on the watch. */
    var enabled: Boolean = false
        private set

    /** What the screen shows: the alerts not yet expired, the most serious first and the newest first among equals. */
    fun pending(): List<Alert> {
        dropExpired()
        return entries.values.map { it.alert }.reversed().sortedByDescending { it.severity.ordinal }
    }

    /** True when the person has already confirmed this alert from the watch (the confirmation was handed over). */
    fun isAcknowledged(alertId: String): Boolean = entries[alertId]?.acknowledged == true

    /** What the phone answered to the confirmation of this alert: true carried out, false not carried out, null no answer (yet). */
    fun outcome(alertId: String): Boolean? = entries[alertId]?.outcome

    /** Takes a message from the phone. Returns true when the screen has something new to show or to remove. */
    fun accept(message: WatchMessage): Boolean = when (message) {
        is RelayState -> {
            val changed = enabled != message.enabled
            enabled = message.enabled
            val hadSolar = !enabled && sun != null
            if (!enabled) sun = null
            if (!enabled && (entries.isNotEmpty() || hadSolar)) {
                entries.clear()
                true
            } else {
                changed
            }
        }
        is Alert -> if (!enabled) false else {
            dropExpired()
            entries.remove(message.alertId)
            entries[message.alertId] = Entry(message, now() + message.ttlSeconds)
            while (entries.size > WatchProtocol.PENDING_MAX) {
                // the oldest alert that is not critical goes first; only when all are critical the oldest of them
                val victim = entries.entries.firstOrNull { it.value.alert.severity != Severity.CRITICAL } ?: entries.entries.first()
                entries.remove(victim.key)
            }
            true
        }
        is SolarSummary -> if (!enabled) false else {
            val changed = solar()?.let { it.title != message.title || it.text != message.text } ?: true
            sun = message to now() + message.ttlSeconds
            changed
        }
        // a confirmation that was carried out stays a moment to be read: the clear that follows its answer does not take it away
        is AlertClear -> enabled && entries[message.alertId]?.outcome != true && entries.remove(message.alertId) != null
        is AlertResult -> enabled && answer(message)
        is AlertAck -> false // only the watch sends this one
    }

    /** Only an alert this watch confirmed takes an answer. A failure gives the button back; a success keeps the line for a short while. */
    private fun answer(result: AlertResult): Boolean {
        dropExpired()
        val entry = entries[result.alertId] ?: return false
        if (!entry.acknowledged || entry.outcome == true) return false
        entry.outcome = result.done
        if (result.done) entry.expiresAt = now() + WatchProtocol.RESULT_SHOWN_SECONDS else entry.acknowledged = false
        return true
    }

    /**
     * The person confirms an alert on the watch. Returns the message for the phone, once: null when the alert is unknown, expired,
     * needs no confirmation or was already confirmed. The alert stays on the screen, marked, until the phone clears it.
     */
    fun acknowledge(alertId: String): AlertAck? {
        dropExpired()
        val entry = entries[alertId] ?: return null
        // the events of the battery service mode only warn: the watch never offers to confirm them, whatever the message says
        if (!entry.alert.needsAck || entry.acknowledged || ServiceNotice.isService(entry.alert)) return null
        entry.acknowledged = true
        entry.outcome = null
        return AlertAck(alertId)
    }

    /** Takes back the mark of [acknowledge] when the confirmation could not be handed to the phone, so the person can press again. */
    fun undoAcknowledge(alertId: String) {
        entries[alertId]?.acknowledged = false
    }

    private fun dropExpired() {
        val limit = now()
        entries.values.removeAll { it.expiresAt <= limit }
    }
}
