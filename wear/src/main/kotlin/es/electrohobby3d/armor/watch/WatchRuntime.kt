// =============================================================================
// ARMOR-WATCH - wear/src/main/kotlin/es/electrohobby3d/armor/watch/WatchRuntime.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.armor.watch

import armor.watch.ConfirmResult
import armor.watch.PhoneLink
import armor.watch.SolarSummary
import armor.watch.WatchScreen
import armor.watch.WatchSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What the Android parts share: one [WatchSession] behind a lock (the service of the Data Layer and the screen are on different threads) and the screen model as a flow that the
 * Compose screen collects. No Android class is used here, so it is tested on a computer.
 */
class WatchRuntime(link: PhoneLink, bindSender: Boolean = false, boundSender: String? = null, private val onBoundSender: (String?) -> Unit = {}, now: () -> Long) {
    private val lock = Any()
    private val session = WatchSession(link, now).also { it.bindSender = bindSender; it.restoreBoundSender(boundSender) }
    private var keptSender = boundSender
    private val state = MutableStateFlow<WatchScreen>(WatchScreen.Off)

    /** Whether only the phone that switched the alerts on is listened to (the setting `bindSender` of the contract). */
    var bindSender: Boolean
        get() = synchronized(lock) { session.bindSender }
        set(value) = synchronized(lock) { session.bindSender = value }

    /** What the screen draws now. */
    val screen: StateFlow<WatchScreen> = state.asStateFlow()

    private val sun = MutableStateFlow<SolarSummary?>(null)

    /** The solar view, or null. */
    val solar: StateFlow<SolarSummary?> = sun.asStateFlow()

    private fun publish() {
        state.value = session.screen()
        sun.value = session.solar()
        if (session.boundSender != keptSender) {
            keptSender = session.boundSender
            onBoundSender(keptSender)
        }
    }

    /** A text from the phone on [path]; true when the screen changed. */
    fun onPhoneMessage(path: String, raw: String, sender: String? = null): Boolean = synchronized(lock) {
        val changed = session.onPhoneMessage(path, raw, sender)
        publish()
        changed
    }

    /** The same, and what the watch must do about a notification (see [WatchSession.receive]). */
    fun receive(path: String, raw: String, sender: String? = null): WatchSession.Received = synchronized(lock) {
        val received = session.receive(path, raw, sender)
        publish()
        received
    }

    /** Whether something of the phone [sender] is listened to (the setting `bindSender`). */
    fun listensTo(sender: String?): Boolean = synchronized(lock) { session.listensTo(sender) }

    /** Looks again at the clock: an alert that expired leaves the screen. */
    fun refresh() = synchronized(lock) { publish() }

    /** The person pressed the confirm button of [alertId]. It waits for the Data Layer, so it is not called on the main thread. */
    fun confirm(alertId: String): ConfirmResult {
        // the lock is not held while the link works: the screen asks for it every second on the main thread
        val ack = synchronized(lock) { session.beginConfirm(alertId).also { publish() } } ?: return ConfirmResult.NOTHING_TO_CONFIRM
        if (session.deliver(ack)) return ConfirmResult.SENT
        synchronized(lock) {
            session.failedConfirm(alertId)
            publish()
        }
        return ConfirmResult.LINK_DOWN
    }
}
