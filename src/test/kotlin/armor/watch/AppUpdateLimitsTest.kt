// =============================================================================
// ARMOR-WATCH - src/test/kotlin/armor/watch/AppUpdateLimitsTest.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package armor.watch

import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The exact edges of the offer of an update, of the room it needs and of the file that arrives. */
class AppUpdateLimitsTest {
    private val digest = "0123456789abcdef".repeat(4)
    private val installed = PackageFacts("es.electrohobby3d.armor", 5, "0.0.5", setOf("aa"))

    private fun offerJson(
        name: String = "\"0.0.6\"",
        code: String = "6",
        size: String = "1000",
        sha: String = "\"$digest\"",
        type: String = "\"update_offer\"",
        version: String = "1",
    ) = """{"type":$type,"protocolVersion":$version,"versionName":$name,"versionCode":$code,"size":$size,"sha256":$sha}"""

    private fun sha(data: ByteArray) = MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }

    @Test
    fun aWellFormedOfferIsReadWithAllItsFields() {
        assertEquals(UpdateOffer("0.0.6", 6, 1000, digest), UpdateProtocol.parseOffer(offerJson()))
    }

    @Test
    fun theRawOfferIsTakenUpToItsLimitAndNotOneCharacterMore() {
        val base = offerJson()
        val exact = " ".repeat(UpdateProtocol.RAW_MAX - base.length) + base
        assertEquals(UpdateProtocol.RAW_MAX, exact.length)
        assertNotNull(UpdateProtocol.parseOffer(exact))
        assertNull(UpdateProtocol.parseOffer(" $exact"))
    }

    @Test
    fun theVersionNameHasItsLengthAndItsFirstCharacterChecked() {
        val longest = "1" + "a".repeat(40)
        assertEquals(41, longest.length)
        assertNotNull(UpdateProtocol.parseOffer(offerJson(name = "\"$longest\"")))
        assertNull(UpdateProtocol.parseOffer(offerJson(name = "\"${longest}a\"")))
        assertNotNull(UpdateProtocol.parseOffer(offerJson(name = "\"7\"")))
        assertNotNull(UpdateProtocol.parseOffer(offerJson(name = "\"1.2.3-rc+4\"")))
        for (bad in listOf("\"\"", "\".1\"", "\"-1\"", "\"+1\"", "\"1 2\"", "\"1/2\"", "\"1_2\"", "\"1\\n\"", "\"\\u00e91\"", "null", "6", "true")) {
            assertNull(UpdateProtocol.parseOffer(offerJson(name = bad)), "name $bad")
        }
    }

    @Test
    fun theVersionCodeIsBetweenOneAndTheLargestInt() {
        assertEquals(1, UpdateProtocol.parseOffer(offerJson(code = "1"))?.versionCode)
        assertEquals(Int.MAX_VALUE, UpdateProtocol.parseOffer(offerJson(code = "${Int.MAX_VALUE}"))?.versionCode)
        for (bad in listOf("0", "-1", "${Int.MAX_VALUE.toLong() + 1}", "9999999999999", "6.0", "\"6\"", "null", "true", "[6]")) {
            assertNull(UpdateProtocol.parseOffer(offerJson(code = bad)), "code $bad")
        }
    }

    @Test
    fun theSizeIsBetweenOneByteAndTheLimitAndNeverAFraction() {
        assertEquals(1L, UpdateProtocol.parseOffer(offerJson(size = "1"))?.size)
        assertEquals(UpdateProtocol.SIZE_MAX, UpdateProtocol.parseOffer(offerJson(size = "${UpdateProtocol.SIZE_MAX}"))?.size)
        for (bad in listOf("0", "-1", "${UpdateProtocol.SIZE_MAX + 1}", "1.5", "1e3", "\"1000\"", "null", "false")) {
            assertNull(UpdateProtocol.parseOffer(offerJson(size = bad)), "size $bad")
        }
    }

    @Test
    fun theDigestMustBeExactlySixtyFourLowerCaseHexCharacters() {
        for (bad in listOf(digest.dropLast(1), digest + "0", digest.uppercase(), digest.replaceRange(0, 1, "g"), digest.replaceRange(0, 1, " "), "")) {
            assertNull(UpdateProtocol.parseOffer(offerJson(sha = "\"$bad\"")), "sha ${bad.length}")
        }
        for (bad in listOf("null", "0", "[]")) assertNull(UpdateProtocol.parseOffer(offerJson(sha = bad)), "sha $bad")
    }

    @Test
    fun theTypeAndTheVersionOfTheProtocolAreExact() {
        for (bad in listOf("\"Update_Offer\"", "\"update_state\"", "\"\"", "null", "1")) {
            assertNull(UpdateProtocol.parseOffer(offerJson(type = bad)), "type $bad")
        }
        for (bad in listOf("0", "2", "1.0", "\"1\"", "null", "true")) {
            assertNull(UpdateProtocol.parseOffer(offerJson(version = bad)), "version $bad")
        }
    }

    @Test
    fun anOfferThatIsNotAnObjectOrLacksAFieldIsRefusedWithoutThrowing() {
        for (raw in listOf("", "{", "[]", "null", "7", "\"update_offer\"", "{}", "{\"type\":\"update_offer\"}")) {
            assertNull(UpdateProtocol.parseOffer(raw), raw)
        }
        for (key in listOf("type", "protocolVersion", "versionName", "versionCode", "size", "sha256")) {
            val obj = JSONObject(offerJson())
            obj.remove(key)
            assertNull(UpdateProtocol.parseOffer(obj.toString()), "without $key")
        }
        val extra = offerJson().dropLast(1) + ""","note":"ignored"}"""
        assertNotNull(UpdateProtocol.parseOffer(extra))
    }

    @Test
    fun theRoomIsJudgedToTheByte() {
        val offer = UpdateOffer("0.0.6", 6, 1_000, digest)
        val needed = 2 * offer.size + UpdateProtocol.SPARE_BYTES
        assertEquals(UpdateStatus.SEND, UpdateCheck.answer(offer, installed, needed))
        assertEquals(UpdateStatus.REFUSED, UpdateCheck.answer(offer, installed, needed - 1))
        assertEquals(UpdateStatus.REFUSED, UpdateCheck.answer(offer, installed, 0))
        assertEquals(UpdateStatus.REFUSED, UpdateCheck.answer(offer, installed, -1))
        assertEquals(UpdateStatus.SEND, UpdateCheck.answer(offer, installed, Long.MAX_VALUE))
    }

    @Test
    fun anOfferThatIsNotNewerIsNeverAskedForWhateverTheRoom() {
        val offer = UpdateOffer("0.0.5", 5, 1_000, digest)
        assertEquals(UpdateStatus.NOT_NEWER, UpdateCheck.answer(offer, installed, Long.MAX_VALUE))
        assertEquals(UpdateStatus.NOT_NEWER, UpdateCheck.answer(offer, installed, 0))
        assertEquals(UpdateStatus.SEND, UpdateCheck.answer(offer.copy(versionCode = 6), installed, Long.MAX_VALUE))
        assertEquals(UpdateStatus.NOT_NEWER, UpdateCheck.answer(offer.copy(versionCode = Int.MIN_VALUE), installed, Long.MAX_VALUE))
    }

    @Test
    fun theLargestOfferNeedsRoomForTwoCopiesPlusTheSpareAndDoesNotOverflow() {
        val offer = UpdateOffer("9.9.9", Int.MAX_VALUE, UpdateProtocol.SIZE_MAX, digest)
        val needed = 2 * UpdateProtocol.SIZE_MAX + UpdateProtocol.SPARE_BYTES
        assertTrue(needed > 0)
        assertEquals(UpdateStatus.SEND, UpdateCheck.answer(offer, installed, needed))
        assertEquals(UpdateStatus.REFUSED, UpdateCheck.answer(offer, installed, needed - 1))
    }

    private fun withTarget(block: (File) -> Unit) {
        val target = File.createTempFile("armor-watch-limits", ".apk")
        try {
            block(target)
        } finally {
            target.delete()
        }
    }

    /** A stream that gives out at most [chunk] bytes at a time, as a slow link does. */
    private fun slow(data: ByteArray, chunk: Int): InputStream = object : InputStream() {
        private var position = 0
        override fun read(): Int = if (position < data.size) data[position++].toInt() and 0xff else -1
        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (position >= data.size) return -1
            val count = minOf(chunk, length, data.size - position)
            System.arraycopy(data, position, buffer, offset, count)
            position += count
            return count
        }
    }

    @Test
    fun aFileOfTheSizeOfTheBufferOrItsMultiplesIsKeptWhole() {
        for (size in listOf(1, 8191, 8192, 8193, 16384)) {
            val data = ByteArray(size) { (it * 7 % 253).toByte() }
            val offer = UpdateOffer("0.0.6", 6, size.toLong(), sha(data))
            withTarget { target ->
                assertTrue(UpdateCheck.receive(ByteArrayInputStream(data), offer, target), "size $size")
                assertEquals(size.toLong(), target.length())
            }
        }
    }

    @Test
    fun aFileThatArrivesInTinyPiecesIsKeptWhole() {
        val data = ByteArray(5000) { (it % 199).toByte() }
        val offer = UpdateOffer("0.0.6", 6, data.size.toLong(), sha(data))
        withTarget { target ->
            assertTrue(UpdateCheck.receive(slow(data, 1), offer, target))
            assertEquals(sha(data), sha(target.readBytes()))
        }
        withTarget { target ->
            assertTrue(UpdateCheck.receive(slow(data, 4097), offer, target))
        }
    }

    @Test
    fun anEmptyOrOneByteShortOrOneByteLongStreamLeavesNoFile() {
        val data = ByteArray(3000) { (it % 97).toByte() }
        val offer = UpdateOffer("0.0.6", 6, data.size.toLong(), sha(data))
        withTarget { target ->
            assertFalse(UpdateCheck.receive(ByteArrayInputStream(ByteArray(0)), offer, target))
            assertFalse(target.exists())
        }
        withTarget { target ->
            assertFalse(UpdateCheck.receive(ByteArrayInputStream(data.copyOf(data.size - 1)), offer, target))
            assertFalse(target.exists())
        }
        withTarget { target ->
            assertFalse(UpdateCheck.receive(ByteArrayInputStream(data + byteArrayOf(0)), offer, target))
            assertFalse(target.exists())
        }
    }

    @Test
    fun aFileOfTheRightSizeWithOneFlippedBitIsRefusedAndRemoved() {
        val data = ByteArray(2048) { (it % 61).toByte() }
        val offer = UpdateOffer("0.0.6", 6, data.size.toLong(), sha(data))
        for (index in listOf(0, 1024, 2047)) {
            val bad = data.copyOf().also { it[index] = (it[index].toInt() xor 1).toByte() }
            withTarget { target ->
                assertFalse(UpdateCheck.receive(ByteArrayInputStream(bad), offer, target), "byte $index")
                assertFalse(target.exists())
            }
        }
    }

    @Test
    fun aStreamThatNeverEndsIsCutAtTheOfferedSize() {
        val offer = UpdateOffer("0.0.6", 6, 10_000, "0".repeat(64))
        val endless = object : InputStream() {
            var given = 0L
            override fun read(): Int { given++; return 7 }
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int { given += length; buffer.fill(7, offset, offset + length); return length }
        }
        withTarget { target ->
            assertFalse(UpdateCheck.receive(endless, offer, target))
            assertFalse(target.exists())
        }
        assertTrue(endless.given < 10_000 + 2 * 8192)
    }

    @Test
    fun aTargetThatCannotBeWrittenIsAFailureNotACrash() {
        val dir = Files.createTempDirectory("armor-watch-nodir").toFile()
        try {
            val offer = UpdateOffer("0.0.6", 6, 4, sha(byteArrayOf(1, 2, 3, 4)))
            assertFalse(UpdateCheck.receive(ByteArrayInputStream(byteArrayOf(1, 2, 3, 4)), offer, File(dir, "missing/folder/file.apk")))
            assertTrue(UpdateCheck.receive(ByteArrayInputStream(byteArrayOf(1, 2, 3, 4)), offer, File(dir, "file.apk")))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun theInstallerOnlyTakesAFileWhoseCertificateIsOneOfTheInstalledOnes() {
        val two = installed.copy(signers = setOf("aa", "bb"))
        val good = two.copy(versionCode = 6)
        assertTrue(UpdateCheck.installable(good.copy(signers = setOf("zz", "bb")), two))
        assertFalse(UpdateCheck.installable(good.copy(signers = setOf("zz")), two))
        assertFalse(UpdateCheck.installable(good.copy(signers = setOf("AA")), two))
        assertFalse(UpdateCheck.installable(good, installed.copy(signers = emptySet())))
        assertFalse(UpdateCheck.installable(good, two, 5))
        assertTrue(UpdateCheck.installable(good, two, 6))
        assertFalse(UpdateCheck.installable(good.copy(versionCode = 7), two, 6))
        assertFalse(UpdateCheck.installable(good.copy(packageName = ""), two))
        assertFalse(UpdateCheck.installable(good.copy(versionCode = Long.MIN_VALUE), two))
    }

    @Test
    fun theStateAnswerNamesEveryStatusAndTheInstalledVersion() {
        for (status in UpdateStatus.entries) {
            val written = JSONObject(UpdateProtocol.encodeState(status, 6, installed))
            assertEquals(status.wire, written.getString("status"))
            assertEquals("update_state", written.getString("type"))
            assertEquals(UpdateProtocol.VERSION, written.getInt("protocolVersion"))
            assertEquals(6, written.getInt("versionCode"))
            assertEquals(5L, written.getLong("installedVersionCode"))
            assertEquals("0.0.5", written.getString("installedVersionName"))
        }
        assertEquals(UpdateStatus.entries.size, UpdateStatus.entries.map { it.wire }.toSet().size)
    }
}
