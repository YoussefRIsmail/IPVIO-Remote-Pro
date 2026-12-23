// Copyright (c) 2026 En. Youssef Reda — All Rights Reserved. Unauthorized modification or redistribution prohibited.
package com.ipvio.remote.pro.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ipvio.remote.pro.data.AppLanguage
import com.ipvio.remote.pro.data.DeviceStore
import com.ipvio.remote.pro.data.IpvioApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Play-Store-safe Sleep Timer alarm receiver using [AlarmManager.setAndAllowWhileIdle].
 * Never requires `USE_EXACT_ALARM` or `SCHEDULE_EXACT_ALARM`.
 */
class SleepTimerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val store = DeviceStore(context.applicationContext)
                val prefs = store.prefsFlow.first()
                store.setSleepTargetEpochMs(0L)

                val target = prefs.savedDevices.firstOrNull { it.id == prefs.lastDeviceId }
                    ?: prefs.savedDevices.firstOrNull()
                if (target != null && target.code.isNotBlank()) {
                    val api = IpvioApi(context.applicationContext)
                    api.configure(target.host, target.port, target.code)
                    api.control("stop", "")
                }

                val isAr = prefs.appLanguage == AppLanguage.AR
                if (prefs.smartAlertsNotif) {
                    IpvioNotificationHelper.notifySleepTimerFinished(context.applicationContext, isAr)
                } else {
                    IpvioNotificationHelper.cancelSleepTimerNotification(context.applicationContext)
                }
                RemoteNotificationBus.emit(RemoteActionReceiver.ACTION_CANCEL_SLEEP)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val REQUEST_CODE = 9101

        fun schedule(context: Context, targetEpochMs: Long) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = buildPendingIntent(context)
            runCatching {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, targetEpochMs, pi)
            }
        }

        fun cancel(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = buildPendingIntent(context)
            runCatching {
                am.cancel(pi)
            }
        }

        private fun buildPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, SleepTimerReceiver::class.java)
            return PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
