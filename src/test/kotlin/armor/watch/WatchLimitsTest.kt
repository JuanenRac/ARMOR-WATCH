// =============================================================================
// ARMOR-WATCH - src/test/kotlin/armor/watch/WatchLimitsTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package armor.watch

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The exact edges of every limit of the messages and of the inbox: one step inside is taken, one step outside is refused. */
class WatchLimitsTest {
    private fun alertJson(
        id: String = "al-1",
        severity: String = "\"warning\"",
        title: String = "\"Title\"",
        text: String = "\"Text\"",
        needsAck: String = "true",
        ttl: String = "60",
        version: String = "1",
    ) = """{"type":"alert","protocolVersion":$version,"alertId":"$id","severity":$severity,"title":$title,"text":$text,"needsAck":$needsAck,"ttlSeconds":$ttl}"""

    private fun solarJson(title: String = "\"Title\"", text: String = "\"Text\"", ttl: String = "60") =
        """{"type":"solar","protocolVersion":1,"title":$title,"text":$text,"ttlSeconds":$ttl}"""

    private fun quoted(length: Int) = "\"" + "x".repeat(length) + "\""

    @Test
    fun theRawTextIsTakenUpToItsLimitAndNotOneCharacterMore() {
        val base = alertJson()
        val exact = " ".repeat(WatchProtocol.RAW_MAX - base.length) + base
        assertEquals(WatchProtocol.RAW_MAX, exact.length)
        assertNotNull(WatchProtocol.parse(exact))
        assertNull(WatchProtocol.parse(" $exact"))
    }

    @Test
    fun theLengthOfAnAlertIdIsBetweenOneAndSixtyFour() {
        assertNotNull(WatchProtocol.parse(alertJson(id = "a")))
        assertNotNull(WatchProtocol.parse(alertJson(id = "a".repeat(64))))
        assertNull(WatchProtocol.parse(alertJson(id = "a".repeat(65))))
        assertNull(WatchProtocol.parse(alertJson(id = "")))
        for (bad in listOf("a b", "a/b", "a.b", "a:b", "\\u00e9", "a\\n", "a\\u0000")) {
            assertNull(WatchProtocol.parse(alertJson(id = bad)), bad)
        }
        for (good in listOf("A_z-9", "_", "-", "0")) assertNotNull(WatchProtocol.parse(alertJson(id = good)), good)
    }

    @Test
    fun theTitleAndTheTextStopAtTheirLimits() {
        assertNotNull(WatchProtocol.parse(alertJson(title = quoted(1))))
        assertNotNull(WatchProtocol.parse(alertJson(title = quoted(WatchProtocol.TITLE_MAX))))
        assertNull(WatchProtocol.parse(alertJson(title = quoted(WatchProtocol.TITLE_MAX + 1))))
        assertNotNull(WatchProtocol.parse(alertJson(text = quoted(WatchProtocol.TEXT_MAX))))
        assertNull(WatchProtocol.parse(alertJson(text = quoted(WatchProtocol.TEXT_MAX + 1))))
        assertNotNull(WatchProtocol.parse(solarJson(title = quoted(WatchProtocol.TITLE_MAX), text = quoted(WatchProtocol.TEXT_MAX))))
        assertNull(WatchProtocol.parse(solarJson(title = quoted(WatchProtocol.TITLE_MAX + 1))))
        assertNull(WatchProtocol.parse(solarJson(text = quoted(WatchProtocol.TEXT_MAX + 1))))
    }

    @Test
    fun aBlankOrEmptyTextIsRefusedButTheTextIsKeptAsItCame() {
        for (blank in listOf("\"\"", "\" \"", "\"   \"", "\"\\t\"", "\"\\n\"")) {
            assertNull(WatchProtocol.parse(alertJson(title = blank)), "title $blank")
            assertNull(WatchProtocol.parse(alertJson(text = blank)), "text $blank")
            assertNull(WatchProtocol.parse(solarJson(title = blank)), "solar title $blank")
            assertNull(WatchProtocol.parse(solarJson(text = blank)), "solar text $blank")
        }
        val alert = assertIs<Alert>(WatchProtocol.parse(alertJson(title = "\" padded \"")))
        assertEquals(" padded ", alert.title)
    }

    @Test
    fun theTimeToLiveIsAcceptedOnlyBetweenItsTwoLimits() {
        val low = WatchProtocol.TTL_MIN_SECONDS
        val high = WatchProtocol.TTL_MAX_SECONDS
        assertEquals(low, assertIs<Alert>(WatchProtocol.parse(alertJson(ttl = "$low"))).ttlSeconds)
        assertEquals(high, assertIs<Alert>(WatchProtocol.parse(alertJson(ttl = "$high"))).ttlSeconds)
        assertEquals(high, assertIs<SolarSummary>(WatchProtocol.parse(solarJson(ttl = "$high"))).ttlSeconds)
        for (bad in listOf("${low - 1}", "${high + 1}", "0", "-1", "-5", "2147483647")) {
            assertNull(WatchProtocol.parse(alertJson(ttl = bad)), "alert ttl $bad")
            assertNull(WatchProtocol.parse(solarJson(ttl = bad)), "solar ttl $bad")
        }
    }

    @Test
    fun aNumberThatIsNotAWholeNumberOfIntRangeIsNeverTakenAsOne() {
        for (bad in listOf("60.0", "60.5", "6e1", "3000000000", "\"60\"", "true", "null", "[60]", "{}")) {
            assertNull(WatchProtocol.parse(alertJson(ttl = bad)), "ttl $bad")
        }
        for (bad in listOf("1.0", "2", "0", "\"1\"", "true", "null", "1e0")) {
            assertNull(WatchProtocol.parse(alertJson(version = bad)), "version $bad")
        }
    }

    @Test
    fun aFlagThatIsNotARealBooleanIsRefused() {
        assertEquals(false, assertIs<Alert>(WatchProtocol.parse(alertJson(needsAck = "false"))).needsAck)
        for (bad in listOf("\"true\"", "1", "0", "null", "[]")) {
            assertNull(WatchProtocol.parse(alertJson(needsAck = bad)), "needsAck $bad")
        }
        for (bad in listOf("\"true\"", "1", "null", "\"\"")) {
            assertNull(WatchProtocol.parse("""{"type":"relay","protocolVersion":1,"enabled":$bad}"""), "enabled $bad")
        }
        assertNull(WatchProtocol.parse("""{"type":"relay","protocolVersion":1}"""))
    }

    @Test
    fun theSeverityAndTheTypeAreCaseSensitiveAndNeverNull() {
        for (bad in listOf("\"Critical\"", "\"INFO\"", "\"\"", "\"error\"", "null", "1")) {
            assertNull(WatchProtocol.parse(alertJson(severity = bad)), "severity $bad")
        }
        for (bad in listOf("\"ALERT\"", "\"Alert\"", "\"\"", "\"alert \"", "\"solar2\"", "1", "null", "true")) {
            assertNull(WatchProtocol.parse("""{"type":$bad,"protocolVersion":1,"alertId":"a"}"""), "type $bad")
        }
        assertNull(WatchProtocol.parse("""{"protocolVersion":1,"alertId":"a"}"""))
        assertNull(WatchProtocol.parse("""{"type":"alert_clear","alertId":"a"}"""))
        assertNull(Severity.fromWire(null))
        assertNull(Severity.fromWire(""))
        assertNull(Severity.fromWire("WARNING"))
        assertEquals(Severity.WARNING, Severity.fromWire("warning"))
    }

    @Test
    fun aClearOrAnAckWithoutAValidIdIsRefused() {
        for (type in listOf("alert_clear", "alert_ack")) {
            assertNull(WatchProtocol.parse("""{"type":"$type","protocolVersion":1}"""), type)
            assertNull(WatchProtocol.parse("""{"type":"$type","protocolVersion":1,"alertId":7}"""), type)
            assertNull(WatchProtocol.parse("""{"type":"$type","protocolVersion":1,"alertId":null}"""), type)
            assertNull(WatchProtocol.parse("""{"type":"$type","protocolVersion":1,"alertId":"${"a".repeat(65)}"}"""), type)
        }
        assertEquals(AlertClear("a"), WatchProtocol.parse("""{"type":"alert_clear","protocolVersion":1,"alertId":"a"}"""))
        assertEquals(AlertAck("a"), WatchProtocol.parse("""{"type":"alert_ack","protocolVersion":1,"alertId":"a"}"""))
    }

    @Test
    fun fieldsTheContractDoesNotKnowAreIgnoredAndAMissingOneIsRefused() {
        val extra = alertJson().dropLast(1) + ""","extra":{"deep":[1,2,3]}}"""
        assertEquals(Alert("al-1", Severity.WARNING, "Title", "Text", true, 60), WatchProtocol.parse(extra))
        for (key in listOf("alertId", "severity", "title", "text", "needsAck", "ttlSeconds", "protocolVersion")) {
            val obj = org.json.JSONObject(alertJson())
            obj.remove(key)
            assertNull(WatchProtocol.parse(obj.toString()), "without $key")
        }
        for (key in listOf("title", "text", "ttlSeconds", "protocolVersion")) {
            val obj = org.json.JSONObject(solarJson())
            obj.remove(key)
            assertNull(WatchProtocol.parse(obj.toString()), "solar without $key")
        }
    }

    @Test
    fun theEncodedAcknowledgementKeepsItsLimitsAndTheLongestIdTravels() {
        val longest = "z".repeat(64)
        val raw = WatchProtocol.encode(AlertAck(longest))
        assertTrue(raw.length <= WatchProtocol.RAW_MAX)
        assertEquals(AlertAck(longest), WatchProtocol.parse(raw))
    }

    @Test
    fun theTargetsKeepTheirOrderAndNeverShareTheInputList() {
        val capable = mutableListOf("a", "b")
        val chosen = WatchProtocol.targets(capable, listOf("c"))
        capable.add("z")
        assertEquals(listOf("a", "b"), chosen)
        assertEquals(listOf("c", "c"), WatchProtocol.targets(emptySet<String>(), listOf("c", "c")))
    }

    @Test
    fun theCapabilityOfTheOtherSideIsNeverTheOwn() {
        assertFalse(WatchProtocol.CAPABILITY_PHONE == WatchProtocol.CAPABILITY_WATCH)
        assertFalse(WatchProtocol.PATH_TO_WATCH == WatchProtocol.PATH_TO_PHONE)
    }
}

/** The inbox at its edges: the clock, the limit of alerts, the order after a replacement and what the switch does twice. */
class AlertInboxEdgesTest {
    private var clock = 500L
    private val inbox = AlertInbox { clock }

    private fun alert(id: String, severity: Severity = Severity.WARNING, needsAck: Boolean = true, ttl: Int = 60) =
        Alert(id, severity, "Title $id", "Text $id", needsAck, ttl)

    @Test
    fun theSwitchSaidTwiceChangesNothingTheSecondTime() {
        assertFalse(inbox.accept(RelayState(false)))
        assertTrue(inbox.accept(RelayState(true)))
        assertFalse(inbox.accept(RelayState(true)))
        assertTrue(inbox.accept(RelayState(false)))
        assertFalse(inbox.accept(RelayState(false)))
    }

    @Test
    fun aClearOrASolarViewWhileOffIsDropped() {
        assertFalse(inbox.accept(AlertClear("a")))
        assertFalse(inbox.accept(SolarSummary("t", "x", 60)))
        assertNull(inbox.solar())
        assertNull(inbox.acknowledge("a"))
    }

    @Test
    fun whenOnlyCriticalAlertsArriveTheOldestOfThemGoesFirst() {
        inbox.accept(RelayState(true))
        for (i in 1..WatchProtocol.PENDING_MAX + 1) inbox.accept(alert("c$i", Severity.CRITICAL))
        val ids = inbox.pending().map { it.alertId }
        assertEquals(WatchProtocol.PENDING_MAX, ids.size)
        assertFalse("c1" in ids)
        assertEquals("c${WatchProtocol.PENDING_MAX + 1}", ids.first())
    }

    @Test
    fun aNewCriticalAlertPushesOutTheOldestOneThatIsNotCritical() {
        inbox.accept(RelayState(true))
        for (i in 1..WatchProtocol.PENDING_MAX) inbox.accept(alert("w$i", Severity.WARNING))
        inbox.accept(alert("crit", Severity.CRITICAL))
        val ids = inbox.pending().map { it.alertId }
        assertEquals(WatchProtocol.PENDING_MAX, ids.size)
        assertFalse("w1" in ids)
        assertTrue("w2" in ids)
        assertEquals("crit", ids.first())
    }

    @Test
    fun theLimitIsReachedExactlyWithoutEvictingAnything() {
        inbox.accept(RelayState(true))
        for (i in 1..WatchProtocol.PENDING_MAX) inbox.accept(alert("a$i"))
        assertEquals(WatchProtocol.PENDING_MAX, inbox.pending().size)
        assertTrue("a1" in inbox.pending().map { it.alertId })
    }

    @Test
    fun alertsThatExpiredDoNotCountTowardsTheLimit() {
        inbox.accept(RelayState(true))
        for (i in 1..WatchProtocol.PENDING_MAX) inbox.accept(alert("old$i", ttl = 5))
        clock += 5
        inbox.accept(alert("fresh", Severity.INFO))
        assertEquals(listOf("fresh"), inbox.pending().map { it.alertId })
    }

    @Test
    fun anAlertSentAgainMovesToTheNewestPlaceWithAFreshTimeToLiveAndConfirmationMark() {
        inbox.accept(RelayState(true))
        inbox.accept(alert("a", ttl = 10))
        inbox.accept(alert("b", ttl = 100))
        assertEquals(AlertAck("a"), inbox.acknowledge("a"))
        clock += 8
        inbox.accept(alert("a", ttl = 10))
        assertEquals(listOf("a", "b"), inbox.pending().map { it.alertId })
        assertFalse(inbox.isAcknowledged("a"))
        clock += 8
        assertEquals(listOf("a", "b"), inbox.pending().map { it.alertId })
        assertEquals(AlertAck("a"), inbox.acknowledge("a"))
    }

    @Test
    fun undoingAConfirmationOfAnUnknownAlertIsHarmlessAndTheRealOneCanBePressedAgain() {
        inbox.accept(RelayState(true))
        inbox.undoAcknowledge("nobody")
        inbox.accept(alert("a"))
        assertEquals(AlertAck("a"), inbox.acknowledge("a"))
        assertNull(inbox.acknowledge("a"))
        inbox.undoAcknowledge("a")
        assertFalse(inbox.isAcknowledged("a"))
        assertEquals(AlertAck("a"), inbox.acknowledge("a"))
    }

    @Test
    fun anExpiredAlertIsNotAcknowledgedAndIsNeverReportedAsConfirmed() {
        inbox.accept(RelayState(true))
        inbox.accept(alert("a", ttl = 5))
        inbox.acknowledge("a")
        clock += 5
        assertNull(inbox.acknowledge("a"))
        inbox.pending()
        assertFalse(inbox.isAcknowledged("a"))
    }

    @Test
    fun anEventOfTheServiceModeIsNeverConfirmedEvenIfItAsksForIt() {
        inbox.accept(RelayState(true))
        inbox.accept(alert("svc-q-1", needsAck = true))
        assertNull(inbox.acknowledge("svc-q-1"))
        assertFalse(inbox.isAcknowledged("svc-q-1"))
    }

    @Test
    fun theSolarViewChangesOnlyWhenItsWordsChangeAndIsNewAgainAfterItExpired() {
        inbox.accept(RelayState(true))
        assertTrue(inbox.accept(SolarSummary("t", "x", 10)))
        assertFalse(inbox.accept(SolarSummary("t", "x", 100)))
        assertTrue(inbox.accept(SolarSummary("t", "y", 10)))
        assertTrue(inbox.accept(SolarSummary("u", "y", 10)))
        clock += 10
        assertNull(inbox.solar())
        assertTrue(inbox.accept(SolarSummary("u", "y", 10)))
        assertNotNull(inbox.solar())
    }

    @Test
    fun theSolarViewOfASecondMessageReplacesTheTimeOfTheFirst() {
        inbox.accept(RelayState(true))
        inbox.accept(SolarSummary("t", "x", 10))
        clock += 9
        inbox.accept(SolarSummary("t", "x", 10))
        clock += 9
        assertNotNull(inbox.solar())
        clock += 1
        assertNull(inbox.solar())
    }
}
