// =============================================================================
// ARMOR-WATCH - src/test/kotlin/armor/watch/WatchGapsTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package armor.watch

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Gaps left by the other tests: who the session listens to, every branch of what the watch does with a message, the prefix of the events and a final line break. */
class WatchGapsTest {
    private var clock = 1_000L
    private val phone = SimulatedPhone()
    private val session = WatchSession(phone) { clock }

    private fun relay(on: Boolean) = """{"type":"relay","protocolVersion":1,"enabled":$on}"""
    private fun alert(id: String, severity: String = "warning", ttl: Int = 60) =
        """{"type":"alert","protocolVersion":1,"alertId":"$id","severity":"$severity","title":"Title","text":"Text","needsAck":false,"ttlSeconds":$ttl}"""
    private fun solar(ttl: Int = 60) = """{"type":"solar","protocolVersion":1,"title":"Sun","text":"3 kW","ttlSeconds":$ttl}"""
    private fun receive(raw: String, sender: String? = null) = session.receive(WatchProtocol.PATH_TO_WATCH, raw, sender)
    private fun a(id: String, severity: Severity = Severity.INFO) = Alert(id, severity, "t", "x", false, 60)

    @Test
    fun everySenderIsListenedToWhileTheWatchIsNotBound() {
        for (sender in listOf(null, "", "phone-a", "node-b")) assertTrue(session.listensTo(sender), "unbound $sender")
        receive(relay(true), "phone-a")   // not bound: the phone that switched it on is not remembered
        session.bindSender = true
        assertTrue(session.listensTo("phone-b"))
        assertTrue(session.listensTo(null))
    }

    @Test
    fun onceBoundOnlyThePhoneThatSwitchedOnIsListenedToAndASenderlessMessageAlwaysIs() {
        session.bindSender = true
        assertTrue(session.listensTo("phone-b"))   // nobody is bound yet
        receive(relay(true), "phone-a")
        assertTrue(session.listensTo("phone-a"))
        assertTrue(session.listensTo(null))
        assertFalse(session.listensTo("phone-b"))
        assertFalse(session.listensTo(""))
        assertFalse(session.listensTo("PHONE-A"))   // the node id is compared exactly
        receive(relay(false), "phone-b")   // another phone cannot free it
        assertFalse(session.listensTo("phone-b"))
        receive(relay(false), "phone-a")
        assertTrue(session.listensTo("phone-b"))
    }

    @Test
    fun theSolarViewOfTheSessionIsHiddenWhileOffAndGoneWhenItExpires() {
        assertNull(session.solar())
        receive(solar())
        assertNull(session.solar())
        receive(relay(true))
        assertTrue(receive(solar(ttl = 10)).changed)
        assertNotNull(session.solar())
        clock += 9
        assertNotNull(session.solar())
        clock += 1
        assertNull(session.solar())
        receive(solar())
        receive(relay(false))
        assertNull(session.solar())
    }

    @Test
    fun aSolarViewOrAnAckChangesTheScreenButRaisesNothing() {
        receive(relay(true))
        val r = receive(solar())
        assertTrue(r.changed); assertEquals(ServiceNotice.Action.None, r.action)
        val ack = receive("""{"type":"alert_ack","protocolVersion":1,"alertId":"svc-q-1"}""")
        assertFalse(ack.changed); assertEquals(ServiceNotice.Action.None, ack.action)
    }

    @Test
    fun aMessageOfTheEventsOnAnotherPathIsNeverActedOnEvenWhileOn() {
        receive(relay(true))
        for (path in listOf("", "/armor/alert/", "/armor/ALERT", WatchProtocol.PATH_TO_PHONE)) {
            val r = session.receive(path, alert("svc-q-1"))
            assertFalse(r.changed, path); assertEquals(ServiceNotice.Action.None, r.action, path)
        }
        assertEquals(WatchScreen.Quiet, session.screen())
    }

    @Test
    fun theActionOfEveryKindOfMessageWithAndWithoutTheAcceptance() {
        val svc = a("svc-q-1", Severity.WARNING)
        assertEquals(ServiceNotice.Action.None, ServiceNotice.actionFor(null, true))
        assertEquals(ServiceNotice.Action.None, ServiceNotice.actionFor(null, false))
        for (m in listOf(svc, RelayState(false), AlertClear("svc-q-1"), RelayState(true), SolarSummary("t", "x", 10), AlertAck("svc-q-1"))) {
            assertEquals(ServiceNotice.Action.None, ServiceNotice.actionFor(m, false), "$m not accepted")
        }
        assertEquals(ServiceNotice.Action.Raise(svc, NoticeStrength.STRONG), ServiceNotice.actionFor(svc, true))
        assertEquals(ServiceNotice.Action.TakeAll, ServiceNotice.actionFor(RelayState(false), true))
        assertEquals(ServiceNotice.Action.None, ServiceNotice.actionFor(RelayState(true), true))
        assertEquals(ServiceNotice.Action.Take("svc-q-1"), ServiceNotice.actionFor(AlertClear("svc-q-1"), true))
        assertEquals(ServiceNotice.Action.None, ServiceNotice.actionFor(SolarSummary("t", "x", 10), true))
        assertEquals(ServiceNotice.Action.None, ServiceNotice.actionFor(AlertAck("svc-q-1"), true))
    }

    @Test
    fun onlyTheExactLowerCasePrefixMakesAnEventOfTheMode() {
        assertTrue(ServiceNotice.isService("svc-"))
        assertTrue(ServiceNotice.isService("svc--"))
        for (id in listOf("", "svc", "svc_", "SVC-1", "Svc-1", " svc-1", "xsvc-1", "service-1", "sv-c-1")) assertFalse(ServiceNotice.isService(id), "'$id'")
        assertEquals(NoticeStrength.SOFT, ServiceNotice.strengthOf(a("svc-", Severity.INFO)))
        assertNull(ServiceNotice.strengthOf(a("SVC-1", Severity.CRITICAL)))
        assertEquals(ServiceNotice.Action.None, ServiceNotice.actionFor(AlertClear("SVC-1"), true))
        assertEquals(ServiceNotice.Action.Take("svc-"), ServiceNotice.actionFor(AlertClear("svc-"), true))
    }

    @Test
    fun theNotificationNumberIsNeverNegativeEvenWhenTheHashIsTheSmallestInt() {
        assertEquals(0, ServiceNotice.notificationId(""))
        assertEquals(Int.MIN_VALUE, "polygenelubricants".hashCode())   // the well-known string whose hash is the smallest Int
        assertEquals(0, ServiceNotice.notificationId("polygenelubricants"))
        for (id in listOf("a", "svc-q-1", "svc-" + "Z".repeat(60), "~".repeat(64))) assertTrue(ServiceNotice.notificationId(id) >= 0, id)
    }

    @Test
    fun aFinalOrLeadingLineBreakDoesNotSpoilAMessageButTextAfterTheObjectIsNotRelied() {
        val raw = alert("a")
        assertEquals(WatchProtocol.parse(raw), WatchProtocol.parse(raw + "\n"))
        assertEquals(WatchProtocol.parse(raw), WatchProtocol.parse("\n" + raw))
        assertEquals(WatchProtocol.parse(raw), WatchProtocol.parse(raw + "\r\n"))
        assertNotNull(WatchProtocol.parse(relay(true) + "\n"))
        assertNotNull(WatchProtocol.parse(solar() + "\n"))
        assertNotNull(WatchProtocol.parse("""{"type":"alert_clear","protocolVersion":1,"alertId":"a"}""" + "\n"))
        assertNull(WatchProtocol.parse("\n"))
    }

    @Test
    fun aFinalLineBreakDoesNotSpoilTheOfferNorTheEncodedAck() {
        val digest = "0123456789abcdef".repeat(4)
        val offer = """{"type":"update_offer","protocolVersion":1,"versionName":"0.0.6","versionCode":6,"size":1000,"sha256":"$digest"}"""
        assertEquals(UpdateOffer("0.0.6", 6, 1000, digest), UpdateProtocol.parseOffer(offer + "\n"))
        assertNull(UpdateProtocol.parseOffer("\n"))
        assertFalse(WatchProtocol.encode(AlertAck("a")).endsWith("\n"))
    }

    @Test
    fun aMessageIsTakenTheSameWhateverTheOrderOfItsKeys() {
        val shuffled = """{"ttlSeconds":60,"needsAck":false,"text":"Text","title":"Title","severity":"warning","alertId":"a","protocolVersion":1,"type":"alert"}"""
        assertEquals(WatchProtocol.parse(alert("a")), WatchProtocol.parse(shuffled))
    }
}
