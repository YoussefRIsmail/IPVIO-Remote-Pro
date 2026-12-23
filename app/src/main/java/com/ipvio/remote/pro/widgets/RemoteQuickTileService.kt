// Copyright (c) 2026 En. Youssef Reda — All Rights Reserved. Unauthorized modification or redistribution prohibited.
package com.ipvio.remote.pro.widgets

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.ipvio.remote.pro.MainActivity
import com.ipvio.remote.pro.data.DeviceStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Quick Settings tile to jump straight to the IPVIO Remote Pro screen with live host subtitle.
 */
class RemoteQuickTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        CoroutineScope(Dispatchers.IO).launch {
            val prefs = DeviceStore(applicationContext).prefsFlow.first()
            val last = prefs.savedDevices.firstOrNull { it.id == prefs.lastDeviceId }
                ?: prefs.savedDevices.firstOrNull()
            val tile = qsTile ?: return@launch
            tile.label = "IPVIO Remote"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = last?.host ?: "Tap to connect"
            }
            tile.state = if (last != null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_REMOTE_TAB, true)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                801,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
