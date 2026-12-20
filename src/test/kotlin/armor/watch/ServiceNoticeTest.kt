// =============================================================================
// ARMOR-WATCH - src/test/kotlin/armor/watch/ServiceNoticeTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package armor.watch

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The events of the battery service mode: how hard the watch warns, what it raises and takes away, and that it never offers to confirm one. */
class ServiceNoticeTest {
    private var clock = 1_000L
    private val phone = SimulatedPhone()
    private val session = WatchSession(phone) { clock }

    private fun relay(on: Boolean) = """{"type":"relay","protocolVersion":1,"enabled":$on}"""
    private fun alert(id: String, severity: String = "info", needsAck: Boolean = false, ttl: Int = 120) =
        """{"type":"alert","protocolVersion":1,"alertId":"$id","severity":"$severity","title":"Title $id","text":"Text $id","needsAck":$needsAck,"ttlSeconds":$ttl}"""
    private fun clear(id: String) = """{"type":"alert_clear","protocolVersion":1,"alertId":"$id"}"""
    private fun receive(raw: String, sender: String? = null) = session.receive(WatchProtocol.PATH_TO_WATCH, raw, sender)

    @Test
    fun theStrengthFollowsTheSeverityAndOnlyForTheEventsOfTheMode() {
        fun a(id: String, s: Severity) = Alert(id, s, "t", "x", false, 60)
        assertEquals(NoticeStrength.SOFT, ServiceNotice.strengthOf(a("svc-open-1", Severity.INFO)))
        assertEquals(NoticeStrength.STRONG, ServiceNotice.strengthOf(a("svc-q-1", Severity.WARNING)))
        assertEquals(NoticeStrength.STRONGEST, ServiceNotice.strengthOf(a("svc-cut-n3", Severity.CRITICAL)))
        for (s in Severity.entries) assertNull(ServiceNotice.strengthOf(a("al-1", s)))
        assertNull(ServiceNotice.strengthOf(a("service-1", Severity.CRITICAL)))
    }

    @Test
    fun theVibrationGrowsWithTheStrengthAndStartsWithAPause() {
        val soft = ServiceNotice.PATTERNS.getValue(NoticeStrength.SOFT)
        val strong = ServiceNotice.PATTERNS.getValue(NoticeStrength.STRONG)
        val strongest = ServiceNotice.PATTERNS.getValue(NoticeStrength.STRONGEST)
        for (p in listOf(soft, strong, strongest)) { assertEquals(0L, p[0]); assertTrue(p.size % 2 == 0 && p.all { it >= 0 }) }
        assertTrue(soft.sum() < strong.sum() && strong.sum() < strongest.sum())
        assertTrue(soft.max() <= 150)   // a soft one is a single short buzz
        assertEquals(NoticeStrength.entries.toSet(), ServiceNotice.PATTERNS.keys)
    }

    @Test
    fun nothingIsRaisedWhileTheAlertsAreOff() {
        val r = receive(alert("svc-open-1"))
        assertFalse(r.changed); assertEquals(ServiceNotice.Action.None, r.action)
        assertEquals(WatchScreen.Off, session.screen())
    }

    @Test
    fun anEventOfTheModeRaisesANotificationOfItsStrengthAndShowsOnTheScreen() {
        receive(relay(true))
        val soft = receive(alert("svc-open-1")).action as ServiceNotice.Action.Raise
        assertEquals(NoticeStrength.SOFT, soft.strength); assertEquals("svc-open-1", soft.alert.alertId)
        assertEquals(NoticeStrength.STRONG, (receive(alert("svc-q-1", "warning", ttl = 600)).action as ServiceNotice.Action.Raise).strength)
        assertEquals(NoticeStrength.STRONGEST, (receive(alert("svc-cut-n3", "critical", ttl = 600)).action as ServiceNotice.Action.Raise).strength)
        val lines = (session.screen() as WatchScreen.Alerts).lines
        assertEquals(setOf("svc-open-1", "svc-q-1", "svc-cut-n3"), lines.map { it.alertId }.toSet())
        assertTrue(lines.all { it.service })
    }

    @Test
    fun anAlertThatIsNotAnEventOfTheModeRaisesNothingAsBefore() {
        receive(relay(true))
        val r = receive(alert("al-1", "critical", needsAck = true))
        assertTrue(r.changed); assertEquals(ServiceNotice.Action.None, r.action)
        assertFalse((session.screen() as WatchScreen.Alerts).lines.single().service)
    }

    @Test
    fun theWatchNeverOffersToConfirmAnEventOfTheModeEvenIfTheMessageAsksForIt() {
        receive(relay(true))
        receive(alert("svc-q-1", "warning", needsAck = true))
        val line = (session.screen() as WatchScreen.Alerts).lines.single()
        assertFalse(line.canConfirm); assertFalse(line.confirmed)
        assertEquals(ConfirmResult.NOTHING_TO_CONFIRM, session.confirm("svc-q-1"))
        assertTrue(phone.received.isEmpty())   // nothing went back to the phone
    }

    @Test
    fun theClearOfAnEventTakesItsNotificationAwayAndTheClearOfAnotherAlertDoesNot() {
        receive(relay(true))
        receive(alert("svc-q-1", "warning")); receive(alert("al-1"))
        assertEquals(ServiceNotice.Action.Take("svc-q-1"), receive(clear("svc-q-1")).action)
        assertEquals(ServiceNotice.Action.None, receive(clear("al-1")).action)
        assertEquals(ServiceNotice.Action.None, receive(clear("svc-q-1")).action)   // it was already gone
    }

    @Test
    fun switchingTheAlertsOffTakesEveryNotificationAwayButOnlyWhenItChangedSomething() {
        receive(relay(true)); receive(alert("svc-open-1"))
        assertEquals(ServiceNotice.Action.TakeAll, receive(relay(false)).action)
        assertEquals(ServiceNotice.Action.None, receive(relay(false)).action)
        assertEquals(ServiceNotice.Action.None, receive(relay(true)).action)
    }

    @Test
    fun aMessageThatIsNotValidOrComesOnAnotherPathChangesNothing() {
        receive(relay(true))
        assertEquals(ServiceNotice.Action.None, receive("not json").action)
        assertEquals(ServiceNotice.Action.None, receive("""{"type":"alert","protocolVersion":1,"alertId":"svc-x","severity":"info","title":" ","text":"x","needsAck":false,"ttlSeconds":60}""").action)
        assertEquals(ServiceNotice.Action.None, session.receive("/armor/other", alert("svc-open-1")).action)
    }

    @Test
    fun anotherPhoneCannotRaiseOrTakeAwayNotificationsWhileTheWatchListensToOne() {
        session.bindSender = true
        receive(relay(true), "phone-a")
        assertTrue(receive(alert("svc-q-1", "warning"), "phone-a").action is ServiceNotice.Action.Raise)
        assertEquals(ServiceNotice.Action.None, receive(alert("svc-q-2", "warning"), "phone-b").action)
        assertEquals(ServiceNotice.Action.None, receive(relay(false), "phone-b").action)
        assertEquals(ServiceNotice.Action.None, receive(clear("svc-q-1"), "phone-b").action)
    }

    @Test
    fun theNotificationNumberIsStableForTheSameAlertSoAQuestionAskedAgainTakesTheOldOnesPlace() {
        assertEquals(ServiceNotice.notificationId("svc-q-1"), ServiceNotice.notificationId("svc-q-1"))
        assertTrue(ServiceNotice.notificationId("svc-q-1") != ServiceNotice.notificationId("svc-q-2"))
        assertTrue(ServiceNotice.notificationId("svc-" + "z".repeat(60)) >= 0)
    }

    @Test
    fun theEventsAreThoseOfTheContractOfTheAlerts() {
        for (id in listOf("svc-q-c3c3c3c312345678", "svc-open-c3c3c3c312345678", "svc-end-c3c3c3c312345678", "svc-data-c3c3c3c312345678", "svc-err-o1", "svc-cut-n41")) {
            assertTrue(id.length <= 64 && Regex("^[A-Za-z0-9_-]{1,64}$").matches(id), id)
            assertTrue(WatchProtocol.parse(alert(id)) is Alert)
        }
    }
}
