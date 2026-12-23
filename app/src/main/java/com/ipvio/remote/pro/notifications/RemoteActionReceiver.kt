package com.ipvio.remote.pro.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ipvio.remote.pro.data.DeviceStore
import com.ipvio.remote.pro.data.IpvioApi
import com.ipvio.remote.pro.data.RemoteKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object RemoteNotificationBus {
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    fun emit(event: String) {
        _events.tryEmit(event)
    }
}

class RemoteActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val act = intent?.action ?: return
        if (act == ACTION_CANCEL_SLEEP) {
            SleepTimerReceiver.cancel(context)
            IpvioNotificationHelper.cancelSleepTimerNotification(context)
            RemoteNotificationBus.emit(ACTION_CANCEL_SLEEP)
            return
        }
        if (act == ACTION_STOP_NOTIF) {
            IpvioNotificationHelper.cancelQuickRemoteNotification(context)
            RemoteNotificationBus.emit(ACTION_STOP_NOTIF)
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                var host = intent.getStringExtra(EXTRA_HOST).orEmpty()
                var port = intent.getIntExtra(EXTRA_PORT, 8765)
                var code = intent.getStringExtra(EXTRA_CODE).orEmpty()

                if (host.isBlank() || code.isBlank()) {
                    val prefs = DeviceStore(context.applicationContext).prefsFlow.first()
                    val last = prefs.savedDevices.firstOrNull { it.id == prefs.lastDeviceId }
                        ?: prefs.savedDevices.firstOrNull()
                    if (last != null) {
                        host = last.host
                        port = last.port
                        code = last.code
                    }
                }

                if (host.isNotBlank() && code.isNotBlank()) {
                    val api = IpvioApi(context.applicationContext)
                    api.configure(host, port, code)
                    val value = intent.getStringExtra(EXTRA_VALUE).orEmpty()
                    val active = intent.getBooleanExtra(EXTRA_ACTIVE, false)

                    when (act) {
                        ACTION_SKIP -> api.control("skip", value.ifBlank { "10" })
                        ACTION_PLAY_PAUSE -> {
                            if (active) api.control("pause", "")
                            else api.sendKey(RemoteKey.PLAY_PAUSE)
                        }
                        ACTION_MUTE -> api.sendKey(RemoteKey.MUTE)
                        ACTION_CH_UP -> api.sendKey(RemoteKey.CH_UP)
                        ACTION_CH_DOWN -> api.sendKey(RemoteKey.CH_DOWN)
                        ACTION_VOL -> api.control("vol", value.ifBlank { "1" })
                        ACTION_STOP -> api.control("stop", "")
                        ACTION_WATCH_SPORT -> {
                            if (value.isNotBlank()) api.watchSport(value)
                        }
                    }
                    RemoteNotificationBus.emit(ACTION_REFRESH_STATE)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_SKIP = "com.ipvio.remote.pro.ACTION_SKIP"
        const val ACTION_PLAY_PAUSE = "com.ipvio.remote.pro.ACTION_PLAY_PAUSE"
        const val ACTION_MUTE = "com.ipvio.remote.pro.ACTION_MUTE"
        const val ACTION_CH_UP = "com.ipvio.remote.pro.ACTION_CH_UP"
        const val ACTION_CH_DOWN = "com.ipvio.remote.pro.ACTION_CH_DOWN"
        const val ACTION_VOL = "com.ipvio.remote.pro.ACTION_VOL"
        const val ACTION_STOP = "com.ipvio.remote.pro.ACTION_STOP"
        const val ACTION_WATCH_SPORT = "com.ipvio.remote.pro.ACTION_WATCH_SPORT"
        const val ACTION_CANCEL_SLEEP = "com.ipvio.remote.pro.ACTION_CANCEL_SLEEP"
        const val ACTION_STOP_NOTIF = "com.ipvio.remote.pro.ACTION_STOP_NOTIF"
        const val ACTION_REFRESH_STATE = "com.ipvio.remote.pro.ACTION_REFRESH_STATE"

        const val EXTRA_HOST = "extra_host"
        const val EXTRA_PORT = "extra_port"
        const val EXTRA_CODE = "extra_code"
        const val EXTRA_VALUE = "extra_value"
        const val EXTRA_ACTIVE = "extra_active"
    }
}
