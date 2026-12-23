// =============================================================================
// ARMOR-WATCH - wear/src/main/kotlin/es/electrohobby3d/armor/watch/AppUpdater.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.armor.watch

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import armor.watch.PackageFacts
import armor.watch.UpdateCheck
import armor.watch.UpdateOffer
import armor.watch.UpdateProtocol
import armor.watch.UpdateStatus
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.ChannelClient
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** What happened when the person pressed the button of an update. */
enum class InstallStart {
    /** The system takes it from here and asks the person. */
    ASKED,

    /** The system first needs the person to allow this app to install: its screen was opened. */
    ALLOW_FIRST,

    /** This watch has no screen to allow it. */
    NOT_ALLOWED,

    /** The file is gone or no longer passes the checks, or the installer refused it. */
    FAILED,
}

/**
 * The newer version of this app that the phone handed over: received into the cache, checked, and given to the system installer only when the person presses the button.
 * The phone got it from the machine of the house; the watch trusts neither and checks it itself (size, SHA-256, application identifier, version code, certificate).
 */
object AppUpdater {
    private const val FOLDER = "updates"
    private const val READY = "watch-update.apk"
    private const val PART = "watch-update.part"
    private const val TIMEOUT_S = 10L

    @Volatile
    private var offered: Pair<String, UpdateOffer>? = null   // who offered it, and what: kept in memory only

    private val ready = MutableStateFlow<String?>(null)

    /** The version that is waiting for the person, or null. */
    val readyVersion: StateFlow<String?> = ready.asStateFlow()

    private fun file(context: Context, name: String) = File(File(context.cacheDir, FOLDER).apply { mkdirs() }, name)

    private fun facts(info: PackageInfo?): PackageFacts? {
        if (info == null) return null
        val signing = info.signingInfo ?: return null
        val certificates = if (signing.hasMultipleSigners()) signing.apkContentsSigners else signing.signingCertificateHistory
        val digests = certificates.orEmpty().map { one -> MessageDigest.getInstance("SHA-256").digest(one.toByteArray()).joinToString("") { "%02x".format(it) } }.toSet()
        return PackageFacts(info.packageName, info.longVersionCode, info.versionName.orEmpty(), digests)
    }

    @Suppress("DEPRECATION")
    private fun installed(context: Context): PackageFacts? = facts(context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES))

    @Suppress("DEPRECATION")
    private fun archive(context: Context, apk: File): PackageFacts? = facts(context.packageManager.getPackageArchiveInfo(apk.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES))

    /** Looks at what is in the cache: a file that is no longer newer (it was installed) or does not pass is removed. */
    fun refresh(context: Context) {
        val apk = file(context, READY)
        val here = installed(context)
        val found = if (apk.isFile) archive(context, apk) else null
        if (here != null && UpdateCheck.installable(found, here)) {
            ready.value = found?.versionName
        } else {
            apk.delete()
            ready.value = null
        }
    }

    /** An offer of the phone [node]: the answer goes back to it. Runs on the thread of the listener service. */
    fun onOffer(context: Context, node: String, raw: String) {
        val offer = UpdateProtocol.parseOffer(raw) ?: return
        val here = installed(context) ?: return
        val status = UpdateCheck.answer(offer, here, context.cacheDir.usableSpace)
        offered = if (status == UpdateStatus.SEND) node to offer else null
        reply(context, node, status, offer.versionCode, here)
    }

    /** The channel with the file: only the one that was asked for, from the phone that offered it. Runs on the thread of the listener service. */
    fun onChannel(context: Context, channel: ChannelClient.Channel) {
        val client = Wearable.getChannelClient(context.applicationContext)
        val (node, offer) = offered?.takeIf { it.first == channel.nodeId } ?: run { client.close(channel); return }
        offered = null
        val here = installed(context) ?: run { client.close(channel); return }
        val part = file(context, PART)
        val whole = try {
            Tasks.await(client.getInputStream(channel), TIMEOUT_S, TimeUnit.SECONDS).use { UpdateCheck.receive(it, offer, part) }
        } catch (_: Exception) {
            part.delete()
            false
        }
        val good = whole && UpdateCheck.installable(archive(context, part), here, offer.versionCode) && part.renameTo(file(context, READY))
        if (!good) part.delete()
        client.close(channel)
        refresh(context)
        reply(context, node, if (good) UpdateStatus.READY else UpdateStatus.FAILED, offer.versionCode, here)
    }

    private fun reply(context: Context, node: String, status: UpdateStatus, code: Int, here: PackageFacts) {
        try {
            val message = UpdateProtocol.encodeState(status, code, here).toByteArray(Charsets.UTF_8)
            Tasks.await(Wearable.getMessageClient(context.applicationContext).sendMessage(node, UpdateProtocol.PATH_STATE, message), TIMEOUT_S, TimeUnit.SECONDS)
        } catch (_: Exception) {
            // the phone went out of reach: it will offer again
        }
    }

    /** The person pressed the button. The file is checked once more, and the system installer asks the person itself. Not on the main thread: it copies the file. */
    fun install(context: Context): InstallStart {
        val app = context.applicationContext
        refresh(app)
        val apk = file(app, READY)
        if (ready.value == null) return InstallStart.FAILED
        if (!app.packageManager.canRequestPackageInstalls()) {
            return try {
                app.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                InstallStart.ALLOW_FIRST
            } catch (_: Exception) {
                InstallStart.NOT_ALLOWED
            }
        }
        return try {
            val installer = app.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply { setAppPackageName(app.packageName) }
            val id = installer.createSession(params)
            installer.openSession(id).use { session ->
                session.openWrite("armor-watch.apk", 0, apk.length()).use { output ->
                    apk.inputStream().use { it.copyTo(output) }
                    session.fsync(output)
                }
                val result = PendingIntent.getBroadcast(app, id, Intent(app, UpdateInstallReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
                session.commit(result.intentSender)
            }
            InstallStart.ASKED
        } catch (_: Exception) {
            InstallStart.FAILED
        }
    }
}

/** What the system installer says: when it needs the person, its question is opened. Not exported: only the pending intent of this app reaches it. */
class UpdateInstallReceiver : BroadcastReceiver() {
    @Suppress("DEPRECATION")
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE) != PackageInstaller.STATUS_PENDING_USER_ACTION) return
        val question = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
        context.startActivity(question.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
