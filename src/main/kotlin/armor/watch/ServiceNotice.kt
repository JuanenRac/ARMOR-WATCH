// =============================================================================
// ARMOR-WATCH - src/main/kotlin/armor/watch/ServiceNotice.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package armor.watch

/** How hard the wrist is told. */
enum class NoticeStrength { SOFT, STRONG, STRONGEST }

/**
 * The events of the battery service mode (a module of a battery group taken away, replaced, added or moved). The phone writes each one as an ordinary alert, in the language of the person,
 * and gives its id the prefix "svc-"; that prefix is how the watch knows it is an event of the mode. The watch only warns: it raises a notification with a soft vibration for every event, a
 * stronger one for the questions that wait for an answer (severity warning) and the strongest for a cut in the chain of a group (severity critical), and it never offers to confirm one.
 */
object ServiceNotice {
    const val ID_PREFIX = "svc-"

    /** The vibration of each strength, as the system takes it: pause, buzz, pause, buzz... (milliseconds). */
    val PATTERNS: Map<NoticeStrength, LongArray> = mapOf(
        NoticeStrength.SOFT to longArrayOf(0, 120),
        NoticeStrength.STRONG to longArrayOf(0, 250, 150, 250),
        NoticeStrength.STRONGEST to longArrayOf(0, 400, 150, 400, 150, 400),
    )

    fun isService(alertId: String): Boolean = alertId.startsWith(ID_PREFIX)
    fun isService(alert: Alert): Boolean = isService(alert.alertId)

    /** The strength of the notification of an alert, or null when it is not an event of the mode (the watch raises nothing for those). */
    fun strengthOf(alert: Alert): NoticeStrength? = if (!isService(alert)) null else when (alert.severity) {
        Severity.INFO -> NoticeStrength.SOFT
        Severity.WARNING -> NoticeStrength.STRONG
        Severity.CRITICAL -> NoticeStrength.STRONGEST
    }

    /** What the watch does with a message that the session accepted: raise a notification, take one away, or nothing. */
    sealed interface Action {
        data class Raise(val alert: Alert, val strength: NoticeStrength) : Action
        data class Take(val alertId: String) : Action
        data object TakeAll : Action
        data object None : Action
    }

    /** [accepted] is what the session answered when it took the message (true: the alerts are on and the message changed something). */
    fun actionFor(message: WatchMessage?, accepted: Boolean): Action = when {
        message == null -> Action.None
        !accepted -> Action.None
        message is RelayState -> if (!message.enabled) Action.TakeAll else Action.None
        message is Alert -> strengthOf(message)?.let { Action.Raise(message, it) } ?: Action.None
        message is AlertClear -> if (isService(message.alertId)) Action.Take(message.alertId) else Action.None
        else -> Action.None
    }

    /** A stable number for the notification of an alert, so that a question that is asked again takes the place of the old one. */
    fun notificationId(alertId: String): Int = alertId.hashCode() and 0x7fffffff
}
