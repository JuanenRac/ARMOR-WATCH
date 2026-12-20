// =============================================================================
// ARMOR-WATCH - src/main/kotlin/armor/watch/AppUpdate.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package armor.watch

import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

/** A newer watch app the phone can hand over (docs/watch_update_contract.json). */
data class UpdateOffer(val versionName: String, val versionCode: Int, val size: Long, val sha256: String)

/** What the watch answers about an offer. */
enum class UpdateStatus(val wire: String) {
    SEND("send"),
    NOT_NEWER("not_newer"),
    REFUSED("refused"),
    READY("ready"),
    FAILED("failed"),
}

/** What a package says about itself: the one installed, or a file that arrived. [signers] holds the SHA-256 of its signing certificates. */
data class PackageFacts(val packageName: String, val versionCode: Long, val versionName: String, val signers: Set<String>)

object UpdateProtocol {
    const val VERSION = 1
    const val PATH_OFFER = "/armor/update/offer"
    const val PATH_STATE = "/armor/update/state"
    const val PATH_APK = "/armor/update/apk"
    const val RAW_MAX = 512
    const val SIZE_MAX = 200L * 1024 * 1024

    /** What stays free on the watch besides the file and the copy the installer makes of it. */
    const val SPARE_BYTES = 20L * 1024 * 1024

    private val versionName = Regex("^[0-9A-Za-z][0-9A-Za-z.+-]{0,40}$")
    private val sha256 = Regex("^[0-9a-f]{64}$")

    private fun JSONObject.whole(key: String): Long? = when (val value = opt(key)) {
        is Int -> value.toLong()
        is Long -> value
        else -> null
    }

    /** The offer in [raw], or null when it is not one of the contract. Never throws. */
    fun parseOffer(raw: String): UpdateOffer? {
        if (raw.length > RAW_MAX) return null
        val message = try { JSONObject(raw) } catch (_: JSONException) { return null }
        if (message.opt("type") != "update_offer" || message.whole("protocolVersion") != VERSION.toLong()) return null
        val name = message.opt("versionName") as? String ?: return null
        val code = message.whole("versionCode") ?: return null
        val size = message.whole("size") ?: return null
        val digest = message.opt("sha256") as? String ?: return null
        if (!versionName.matches(name) || code < 1 || code > Int.MAX_VALUE || size !in 1..SIZE_MAX || !sha256.matches(digest)) return null
        return UpdateOffer(name, code.toInt(), size, digest)
    }

    fun encodeState(status: UpdateStatus, offeredCode: Int, installed: PackageFacts): String = JSONObject()
        .put("type", "update_state")
        .put("protocolVersion", VERSION)
        .put("status", status.wire)
        .put("versionCode", offeredCode)
        .put("installedVersionCode", installed.versionCode)
        .put("installedVersionName", installed.versionName)
        .toString()
}

/** The checks of an update, without Android. Nothing is offered to the installer that did not pass them. */
object UpdateCheck {
    /** The answer to an offer: the file is asked for only when it is newer and there is room for it and for the copy the installer makes. */
    fun answer(offer: UpdateOffer, installed: PackageFacts, freeBytes: Long): UpdateStatus = when {
        offer.versionCode <= installed.versionCode -> UpdateStatus.NOT_NEWER
        freeBytes < 2 * offer.size + UpdateProtocol.SPARE_BYTES -> UpdateStatus.REFUSED
        else -> UpdateStatus.SEND
    }

    /** Writes [input] into [target] and keeps it only when it has exactly the size and the SHA-256 of the offer. Never writes more than the offered size. */
    fun receive(input: InputStream, offer: UpdateOffer, target: File): Boolean {
        val digest = MessageDigest.getInstance("SHA-256")
        var received = 0L
        var whole = false
        try {
            target.outputStream().use { output ->
                val buffer = ByteArray(8192)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    received += read
                    if (received > offer.size) break
                    digest.update(buffer, 0, read)
                    output.write(buffer, 0, read)
                }
            }
            whole = received == offer.size && digest.digest().joinToString("") { "%02x".format(it) } == offer.sha256
        } catch (_: IOException) {
            whole = false
        } finally {
            if (!whole) target.delete()
        }
        return whole
    }

    /**
     * Whether a file that arrived may be offered to the installer: the same application, a higher version code (the offered one, when an offer is at hand) and signed with a
     * certificate of the installed app. A file whose certificate cannot be read is not taken.
     */
    fun installable(candidate: PackageFacts?, installed: PackageFacts, offeredCode: Int? = null): Boolean =
        candidate != null &&
            candidate.packageName == installed.packageName &&
            candidate.versionCode > installed.versionCode &&
            (offeredCode == null || candidate.versionCode == offeredCode.toLong()) &&
            candidate.signers.any { it in installed.signers }
}
