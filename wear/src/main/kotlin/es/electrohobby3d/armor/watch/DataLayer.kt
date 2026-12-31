// =============================================================================
// ARMOR-WATCH - wear/src/main/kotlin/es/electrohobby3d/armor/watch/DataLayer.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.armor.watch

import android.content.Context
import android.os.SystemClock
import armor.watch.PhoneLink
import armor.watch.UpdateProtocol
import armor.watch.WatchProtocol
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.ChannelClient
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import java.util.concurrent.TimeUnit

/** The way to the phone through the Data Layer: the confirmation goes as a message to the phone that is connected, nearest first. Never called on the main thread. */
class DataLayerPhoneLink(context: Context) : PhoneLink {
    private val app = context.applicationContext

    override fun send(path: String, text: String): Boolean = try {
        // The phones that declare the capability of the phone app come first; the connected ones are the fallback (see WatchProtocol.targets).
        val capable = try {
            Tasks.await(Wearable.getCapabilityClient(app).getCapability(WatchProtocol.CAPABILITY_PHONE, CapabilityClient.FILTER_REACHABLE), TIMEOUT_S, TimeUnit.SECONDS).nodes
        } catch (_: Exception) { emptySet() }
        val nodes = WatchProtocol.targets(capable, Tasks.await(Wearable.getNodeClient(app).connectedNodes, TIMEOUT_S, TimeUnit.SECONDS))
        val node = nodes.firstOrNull { it.isNearby } ?: nodes.firstOrNull()
        if (node == null) {
            false
        } else {
            Tasks.await(Wearable.getMessageClient(app).sendMessage(node.id, path, text.toByteArray(Charsets.UTF_8)), TIMEOUT_S, TimeUnit.SECONDS)
            true
        }
    } catch (_: Exception) {
        false   // no phone in reach, a timeout or the service of the Data Layer is not there: the person can press again
    }

    private companion object {
        const val TIMEOUT_S = 3L
    }
}

/** The one runtime of the process. */
object WatchRuntimeHolder {
    @Volatile
    private var instance: WatchRuntime? = null

    private const val SETTINGS = "armor_watch_settings"

    fun get(context: Context): WatchRuntime =
        instance ?: synchronized(this) {
            val settings = context.applicationContext.getSharedPreferences(SETTINGS, Context.MODE_PRIVATE)
            val keep: (String?) -> Unit = { sender -> settings.edit().putString("bound_sender", sender).apply() }
            instance ?: WatchRuntime(DataLayerPhoneLink(context), settings.getBoolean("bind_sender", false), settings.getString("bound_sender", null), keep) {
                SystemClock.elapsedRealtime() / 1000
            }.also { instance = it }
        }

    /** The person's choice, kept on the watch: off (any phone in reach may send) is the default. */
    fun setBindSender(context: Context, on: Boolean) {
        context.applicationContext.getSharedPreferences(SETTINGS, Context.MODE_PRIVATE).edit().putBoolean("bind_sender", on).apply()
        get(context).bindSender = on
    }
}

/** The messages of the phone arrive here, even when the screen is closed: the alerts and the offer of a newer version of this app, with the channel that brings its file. The manifest names those paths and they are checked again here. */
class AlertListenerService : WearableListenerService() {
    override fun onMessageReceived(event: MessageEvent) {
        when (event.path) {
            // an event of the battery service mode also raises a notification (soft, stronger or the strongest, by its severity), even with the screen closed; every other alert raises none
            WatchProtocol.PATH_TO_WATCH -> ServiceNotifier.apply(this, WatchRuntimeHolder.get(this).receive(event.path, String(event.data, Charsets.UTF_8), event.sourceNodeId).action)
            UpdateProtocol.PATH_OFFER -> if (WatchRuntimeHolder.get(this).listensTo(event.sourceNodeId)) AppUpdater.onOffer(this, event.sourceNodeId, String(event.data, Charsets.UTF_8))
        }
    }

    override fun onChannelOpened(channel: ChannelClient.Channel) {
        if (channel.path == UpdateProtocol.PATH_APK && WatchRuntimeHolder.get(this).listensTo(channel.nodeId)) AppUpdater.onChannel(this, channel)
    }
}
