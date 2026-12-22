// =============================================================================
// ARMOR-WATCH - src/test/kotlin/armor/watch/AppUpdateTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package armor.watch

import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppUpdateTest {
    private val contract = JSONObject(File("docs/watch_update_contract.json").readText())
    private val installed = PackageFacts("es.electrohobby3d.armor", 5, "0.0.5", setOf("aa"))

    private fun sha(data: ByteArray) = MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }

    @Test
    fun theNamesAndLimitsAreThoseOfTheContract() {
        val paths = contract.getJSONObject("paths")
        assertEquals(paths.getString("offer"), UpdateProtocol.PATH_OFFER)
        assertEquals(paths.getString("state"), UpdateProtocol.PATH_STATE)
        assertEquals(paths.getString("apk"), UpdateProtocol.PATH_APK)
        val limits = contract.getJSONObject("limits")
        assertEquals(limits.getInt("rawMax"), UpdateProtocol.RAW_MAX)
        assertEquals(limits.getLong("sizeMax"), UpdateProtocol.SIZE_MAX)
        assertEquals(contract.getJSONObject("statuses").keySet(), UpdateStatus.entries.map { it.wire }.toSet())
    }

    @Test
    fun theOffersOfTheContractAreReadAndTheBadOnesAreNot() {
        val valid = contract.getJSONArray("valid")
        for (index in 0 until valid.length()) {
            val example = valid.getJSONObject(index)
            if (example.getString("type") == "update_offer") assertNotNull(UpdateProtocol.parseOffer(example.toString()), example.toString())
        }
        val invalid = contract.getJSONArray("invalid")
        for (index in 0 until invalid.length()) assertNull(UpdateProtocol.parseOffer(invalid.getJSONObject(index).toString()), invalid.getJSONObject(index).getString("why"))
        assertNull(UpdateProtocol.parseOffer("not json"))
        assertNull(UpdateProtocol.parseOffer("{\"type\":\"update_offer\"," + " ".repeat(600) + "}"))
    }

    @Test
    fun theAnswerIsWrittenAsTheContractShowsIt() {
        val example = contract.getJSONArray("valid").getJSONObject(1)
        val written = JSONObject(UpdateProtocol.encodeState(UpdateStatus.SEND, 6, installed))
        assertEquals(example.keySet(), written.keySet())
        for (key in example.keySet()) assertEquals(example.get(key).toString(), written.get(key).toString(), key)
    }

    @Test
    fun theFileIsAskedForOnlyWhenItIsNewerAndFits() {
        val offer = UpdateOffer("0.0.6", 6, 1_000_000, "a".repeat(64))
        assertEquals(UpdateStatus.SEND, UpdateCheck.answer(offer, installed, 100_000_000))
        assertEquals(UpdateStatus.NOT_NEWER, UpdateCheck.answer(offer.copy(versionCode = 5), installed, 100_000_000))
        assertEquals(UpdateStatus.NOT_NEWER, UpdateCheck.answer(offer.copy(versionCode = 4), installed, 100_000_000))
        assertEquals(UpdateStatus.REFUSED, UpdateCheck.answer(offer, installed, 1_000_000))
    }

    @Test
    fun onlyTheWholeFileWithItsSha256IsKept() {
        val data = ByteArray(40_000) { (it % 251).toByte() }
        val offer = UpdateOffer("0.0.6", 6, data.size.toLong(), sha(data))
        val target = File.createTempFile("armor-watch-update", ".apk")
        try {
            assertTrue(UpdateCheck.receive(data.inputStream(), offer, target))
            assertContentEquals(data, target.readBytes())
            for (wrong in listOf(data.copyOf(data.size - 1), data.copyOf(data.size + 1), data.copyOf().also { it[7] = 99 })) {
                assertFalse(UpdateCheck.receive(wrong.inputStream(), offer, target))
                assertFalse(target.exists())
            }
            val cut = object : InputStream() {
                override fun read(): Int = throw java.io.IOException("the phone went away")
            }
            assertFalse(UpdateCheck.receive(cut, offer, target))
            assertFalse(target.exists())
        } finally {
            target.delete()
        }
    }

    @Test
    fun onlyTheSameAppNewerAndSignedAlikeMayBeInstalled() {
        val good = installed.copy(versionCode = 6, versionName = "0.0.6")
        assertTrue(UpdateCheck.installable(good, installed, 6))
        assertTrue(UpdateCheck.installable(good, installed))
        assertFalse(UpdateCheck.installable(null, installed))
        assertFalse(UpdateCheck.installable(good.copy(packageName = "com.example.other"), installed))
        assertFalse(UpdateCheck.installable(good.copy(versionCode = 5), installed))
        assertFalse(UpdateCheck.installable(good, installed, 7))
        assertFalse(UpdateCheck.installable(good.copy(signers = setOf("bb")), installed))
        assertFalse(UpdateCheck.installable(good.copy(signers = emptySet()), installed))
    }
}
