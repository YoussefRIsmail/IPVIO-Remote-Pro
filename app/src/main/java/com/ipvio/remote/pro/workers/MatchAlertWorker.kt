// Copyright (c) 2026 En. Youssef Reda — All Rights Reserved. Unauthorized modification or redistribution prohibited.
package com.ipvio.remote.pro.workers

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ipvio.remote.pro.data.ApiResult
import com.ipvio.remote.pro.data.AppLanguage
import com.ipvio.remote.pro.data.DeviceStore
import com.ipvio.remote.pro.data.IpvioApi
import com.ipvio.remote.pro.notifications.IpvioNotificationHelper
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Periodically checks pinned matches on the user's local IPVIO TV when connected to Wi-Fi,
 * firing a Match Kickoff alert without requiring a permanent foreground service.
 */
class MatchAlertWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val store = DeviceStore(applicationContext)
        val prefs = store.prefsFlow.first()
        if (!prefs.smartAlertsNotif) return Result.success()

        val device = prefs.savedDevices.firstOrNull { it.id == prefs.lastDeviceId }
            ?: prefs.savedDevices.firstOrNull()
            ?: return Result.success()

        if (device.host.isBlank() || device.code.isBlank()) return Result.success()

        val api = IpvioApi(applicationContext)
        api.configure(device.host, device.port, device.code)

        return when (val res = api.getSports("mine")) {
            is ApiResult.Success -> {
                val isAr = prefs.appLanguage == AppLanguage.AR
                val prefsFile = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val notified = prefsFile.getStringSet(KEY_NOTIFIED, emptySet())?.toMutableSet() ?: mutableSetOf()
                var changed = false

                for (game in res.data.second) {
                    if (game.state == 1 && game.key.isNotBlank() && game.key !in notified) {
                        IpvioNotificationHelper.notifyMatchKickoff(applicationContext, game, device, isAr)
                        notified.add(game.key)
                        changed = true
                    }
                }
                if (changed) {
                    prefsFile.edit().putStringSet(KEY_NOTIFIED, notified.take(60).toSet()).apply()
                }
                Result.success()
            }
            else -> Result.success()
        }
    }

    companion object {
        private const val WORK_NAME = "ipvio_match_kickoff_monitor"
        private const val PREFS_NAME = "ipvio_match_alerts"
        private const val KEY_NOTIFIED = "notified_live_keys"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED)
                .build()
            val req = PeriodicWorkRequestBuilder<MatchAlertWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
        }
    }
}
