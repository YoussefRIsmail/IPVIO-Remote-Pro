package com.ipvio.remote.pro.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ipvio.remote.pro.MainActivity
import com.ipvio.remote.pro.R
import com.ipvio.remote.pro.data.PlaybackState
import com.ipvio.remote.pro.data.SavedDevice
import com.ipvio.remote.pro.data.SportGame
import com.ipvio.remote.pro.ui.components.formatSeconds

object IpvioNotificationHelper {

    const val CHANNEL_QUICK_REMOTE = "ipvio_quick_remote"
    const val CHANNEL_SLEEP_TIMER = "ipvio_sleep_timer"
    const val CHANNEL_ALERTS = "ipvio_smart_alerts"

    const val ID_QUICK_REMOTE = 4101
    const val ID_SLEEP_TIMER = 4102
    const val ID_ALERT_BASE = 4200

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val quickChannel = NotificationChannel(
            CHANNEL_QUICK_REMOTE,
            "الريموت السريع وحالة البث (Quick Remote)",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "تحكم سريع بالتلفزيون من شاشة القفل وستارة الإشعارات بدون صوت مزعج"
            setShowBadge(false)
        }

        val sleepChannel = NotificationChannel(
            CHANNEL_SLEEP_TIMER,
            "مؤقت النوم (Sleep Timer)",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "العد التنازلي لمؤقت إيقاف التلفزيون مع زر الإلغاء السريع"
            setShowBadge(false)
        }

        val alertsChannel = NotificationChannel(
            CHANNEL_ALERTS,
            "تنبيهات المباريات والاتصال (Smart Alerts)",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "إشعار عند انطلاق المباريات المثبّتة أو انتهاء المؤقت أو تغيّر كود التلفزيون"
        }

        nm.createNotificationChannels(listOf(quickChannel, sleepChannel, alertsChannel))
    }

    fun canPost(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    private fun openAppPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            100,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun actionPendingIntent(
        context: Context,
        requestCode: Int,
        action: String,
        device: SavedDevice,
        extraValue: String = "",
        playbackActive: Boolean = false
    ): PendingIntent {
        val intent = Intent(context, RemoteActionReceiver::class.java).apply {
            this.action = action
            putExtra(RemoteActionReceiver.EXTRA_HOST, device.host)
            putExtra(RemoteActionReceiver.EXTRA_PORT, device.port)
            putExtra(RemoteActionReceiver.EXTRA_CODE, device.code)
            putExtra(RemoteActionReceiver.EXTRA_VALUE, extraValue)
            putExtra(RemoteActionReceiver.EXTRA_ACTIVE, playbackActive)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Silent ongoing Quick Remote notification with context-aware VOD (-10s / Pause / +30s) or Live (Mute / Pause / CH+) buttons. */
    fun updateQuickRemoteNotification(
        context: Context,
        device: SavedDevice,
        playback: PlaybackState,
        latencyMs: Long,
        isAr: Boolean
    ) {
        if (!canPost(context)) return
        ensureChannels(context)

        val title = when {
            playback.active && playback.title.isNotBlank() -> {
                (if (playback.playing) "▶ " else "⏸ ") + playback.title
            }
            else -> "${device.name} • " + (if (isAr) "متصل وجاهز" else "Connected")
        }

        val subtitle = when {
            playback.active && playback.live -> {
                if (isAr) "بث مباشر LIVE • ${device.host} (${latencyMs}ms)"
                else "LIVE Broadcast • ${device.host} (${latencyMs}ms)"
            }
            playback.active && playback.durSec > 0 -> {
                "${formatSeconds(playback.posSec)} / ${formatSeconds(playback.durSec)} • ${device.host}"
            }
            else -> "${device.host}:${device.port} • ${latencyMs}ms"
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_QUICK_REMOTE)
            .setSmallIcon(R.drawable.ic_notif_remote)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(openAppPendingIntent(context))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)

        if (playback.active && !playback.live) {
            // Movie / Series VOD mode: -10s | Play/Pause | +30s
            builder.addAction(
                0,
                if (isAr) "⏪ -10ث" else "⏪ -10s",
                actionPendingIntent(context, 201, RemoteActionReceiver.ACTION_SKIP, device, "-10", true)
            )
            builder.addAction(
                0,
                if (playback.playing) (if (isAr) "⏸ إيقاف" else "⏸ Pause") else (if (isAr) "▶ تشغيل" else "▶ Play"),
                actionPendingIntent(context, 202, RemoteActionReceiver.ACTION_PLAY_PAUSE, device, "", true)
            )
            builder.addAction(
                0,
                if (isAr) "⏩ +30ث" else "⏩ +30s",
                actionPendingIntent(context, 203, RemoteActionReceiver.ACTION_SKIP, device, "30", true)
            )
            if (playback.durSec > 0) {
                builder.setProgress(
                    playback.durSec.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                    playback.posSec.coerceAtMost(playback.durSec).toInt(),
                    false
                )
            }
        } else {
            // Live TV / Idle mode: CH- | CH+ | Mute
            builder.addAction(
                0,
                if (isAr) "قناة -" else "CH -",
                actionPendingIntent(context, 207, RemoteActionReceiver.ACTION_CH_DOWN, device, "", playback.active)
            )
            builder.addAction(
                0,
                if (isAr) "قناة +" else "CH +",
                actionPendingIntent(context, 206, RemoteActionReceiver.ACTION_CH_UP, device, "", playback.active)
            )
            builder.addAction(
                0,
                if (isAr) "🔇 كتم" else "🔇 Mute",
                actionPendingIntent(context, 204, RemoteActionReceiver.ACTION_MUTE, device, "", playback.active)
            )
        }
        builder.addAction(
            0,
            if (isAr) "✕ إخفاء" else "✕ Dismiss",
            actionPendingIntent(context, 208, RemoteActionReceiver.ACTION_STOP_NOTIF, device, "", playback.active)
        )

        runCatching {
            NotificationManagerCompat.from(context).notify(ID_QUICK_REMOTE, builder.build())
        }
    }

    fun cancelQuickRemoteNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(ID_QUICK_REMOTE)
        }
    }

    fun updateSleepTimerNotification(
        context: Context,
        device: SavedDevice?,
        minutesLeft: Int,
        totalMinutes: Int,
        isAr: Boolean
    ) {
        if (minutesLeft <= 0) {
            cancelSleepTimerNotification(context)
            return
        }
        if (!canPost(context)) return
        ensureChannels(context)

        val cancelIntent = Intent(context, RemoteActionReceiver::class.java).apply {
            action = RemoteActionReceiver.ACTION_CANCEL_SLEEP
        }
        val cancelPi = PendingIntent.getBroadcast(
            context,
            301,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isAr) "🌙 مؤقت النوم نشط" else "🌙 Sleep Timer Active"
        val body = if (isAr)
            "سيتم إيقاف البث على ${device?.name ?: "التلفزيون"} بعد $minutesLeft دقيقة"
        else
            "TV playback will stop in $minutesLeft min"

        val total = totalMinutes.coerceAtLeast(minutesLeft).coerceAtLeast(1)
        val elapsed = (total - minutesLeft).coerceAtLeast(0)

        val notif = NotificationCompat.Builder(context, CHANNEL_SLEEP_TIMER)
            .setSmallIcon(R.drawable.ic_notif_remote)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(openAppPendingIntent(context))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setProgress(total, elapsed, false)
            .addAction(0, if (isAr) "إلغاء المؤقت" else "Cancel Timer", cancelPi)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(ID_SLEEP_TIMER, notif)
        }
    }

    fun cancelSleepTimerNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(ID_SLEEP_TIMER)
        }
    }

    fun notifySleepTimerFinished(context: Context, isAr: Boolean) {
        cancelSleepTimerNotification(context)
        if (!canPost(context)) return
        ensureChannels(context)

        val notif = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_notif_remote)
            .setContentTitle(if (isAr) "🌙 انتهى مؤقت النوم" else "🌙 Sleep Timer Finished")
            .setContentText(
                if (isAr) "تم إرسال أمر إيقاف البث إلى تلفزيون IPVIO تلقائياً"
                else "Playback on IPVIO TV was stopped automatically"
            )
            .setContentIntent(openAppPendingIntent(context))
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(ID_ALERT_BASE + 1, notif)
        }
    }

    fun notifyMatchKickoff(
        context: Context,
        game: SportGame,
        device: SavedDevice,
        isAr: Boolean
    ) {
        if (!canPost(context)) return
        ensureChannels(context)

        val matchLabel = if (game.home.isNotBlank() && game.away.isNotBlank()) {
            "${game.home} vs ${game.away}"
        } else game.title

        val watchPi = actionPendingIntent(
            context = context,
            requestCode = 400 + (game.key.hashCode() and 0x7FF),
            action = RemoteActionReceiver.ACTION_WATCH_SPORT,
            device = device,
            extraValue = game.key
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_notif_remote)
            .setContentTitle(if (isAr) "⚽ بدأت المباراة الآن!" else "⚽ Match is LIVE Now!")
            .setContentText(
                buildString {
                    append(matchLabel)
                    if (game.league.isNotBlank()) append(" • ").append(game.league)
                }
            )
            .setContentIntent(openAppPendingIntent(context))
            .setAutoCancel(true)
            .addAction(0, if (isAr) "📺 شاهد على التلفزيون" else "📺 Watch on TV", watchPi)
            .build()

        runCatching {
            NotificationManagerCompat.from(context)
                .notify(ID_ALERT_BASE + 10 + (game.key.hashCode() and 0x3FF), notif)
        }
    }

    fun notifyPinRotated(context: Context, host: String, isAr: Boolean) {
        if (!canPost(context)) return
        ensureChannels(context)

        val notif = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_notif_remote)
            .setContentTitle(if (isAr) "🔑 تغيّر كود الاقتران على التلفزيون" else "🔑 TV Pairing PIN Changed")
            .setContentText(
                if (isAr) "اضغط لإدخال الكود الجديد أو مسح رمز QR للتلفزيون ($host)"
                else "Tap to enter the new PIN or scan QR for $host"
            )
            .setContentIntent(openAppPendingIntent(context))
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(ID_ALERT_BASE + 2, notif)
        }
    }

    fun sendTestNotification(context: Context, device: SavedDevice?, isAr: Boolean): Boolean {
        if (!canPost(context)) return false
        ensureChannels(context)

        val builder = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_notif_remote)
            .setContentTitle(if (isAr) "✓ إشعارات IPVIO Remote Pro مفعّلة!" else "✓ IPVIO Remote Pro Notifications Active!")
            .setContentText(
                if (isAr)
                    "ستصلك تنبيهات المباريات المثبّتة ومؤقت النوم وشريط التحكم السريع من شاشة القفل."
                else
                    "Quick lock-screen controls, sleep timer, and pinned match alerts are ready."
            )
            .setContentIntent(openAppPendingIntent(context))
            .setAutoCancel(true)

        if (device != null) {
            builder.addAction(
                0,
                if (isAr) "🔇 كتم التلفزيون" else "🔇 Mute TV",
                actionPendingIntent(context, 501, RemoteActionReceiver.ACTION_MUTE, device)
            )
        }

        return runCatching {
            NotificationManagerCompat.from(context).notify(ID_ALERT_BASE + 99, builder.build())
            true
        }.getOrDefault(false)
    }
}
