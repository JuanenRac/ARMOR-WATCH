// =============================================================================
// ARMOR-WATCH - wear/src/main/kotlin/es/electrohobby3d/armor/watch/ServiceNotifier.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.armor.watch

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import armor.watch.NoticeStrength
import armor.watch.ServiceNotice

/**
 * The notification of an event of the battery service mode: one channel per strength, each with its own vibration (soft for every event, stronger for the questions that wait for an answer,
 * the strongest for a cut in the chain). The watch only warns: the notification has no button and the app offers no way to answer from it. Nothing is written to storage.
 */
object ServiceNotifier {
    private fun channelId(strength: NoticeStrength) = "service_" + strength.name.lowercase()

    private fun nameOf(strength: NoticeStrength) = when (strength) {
        NoticeStrength.SOFT -> R.string.service_channel_soft
        NoticeStrength.STRONG -> R.string.service_channel_strong
        NoticeStrength.STRONGEST -> R.string.service_channel_strongest
    }

    /** The channels are made once: vibration is a property of the channel on Wear OS, and a notification of the channel buzzes with its pattern and makes no sound. */
    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        for (strength in NoticeStrength.entries) {
            val channel = NotificationChannel(
                channelId(strength), context.getString(nameOf(strength)),
                if (strength == NoticeStrength.SOFT) NotificationManager.IMPORTANCE_DEFAULT else NotificationManager.IMPORTANCE_HIGH,
            )
            channel.enableVibration(true)
            channel.vibrationPattern = ServiceNotice.PATTERNS.getValue(strength)
            channel.setSound(null, null)
            manager.createNotificationChannel(channel)
        }
    }

    fun raise(context: Context, alert: armor.watch.Alert, strength: NoticeStrength) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        ensureChannels(context)
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = Notification.Builder(context, channelId(strength))
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(alert.title)
            .setContentText(alert.text)
            .setStyle(Notification.BigTextStyle().bigText(alert.text))
            .setCategory(if (strength == NoticeStrength.SOFT) Notification.CATEGORY_STATUS else Notification.CATEGORY_ALARM)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setTimeoutAfter(alert.ttlSeconds * 1000L)
            .build()
        try { manager.notify(ServiceNotice.notificationId(alert.alertId), notification) } catch (_: SecurityException) { /* the person did not allow notifications: the alert is still on the screen */ }
    }

    fun take(context: Context, alertId: String) {
        context.getSystemService(NotificationManager::class.java)?.cancel(ServiceNotice.notificationId(alertId))
    }

    fun takeAll(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancelAll()
    }

    /** What to do with the notification after a message of the phone has been taken. */
    fun apply(context: Context, action: ServiceNotice.Action) {
        when (action) {
            is ServiceNotice.Action.Raise -> raise(context, action.alert, action.strength)
            is ServiceNotice.Action.Take -> take(context, action.alertId)
            ServiceNotice.Action.TakeAll -> takeAll(context)
            ServiceNotice.Action.None -> Unit
        }
    }
}
