// Copyright (c) 2026 En. Youssef Reda — All Rights Reserved. Unauthorized modification or redistribution prohibited.
package com.ipvio.remote.pro.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.ipvio.remote.pro.MainActivity
import com.ipvio.remote.pro.R
import com.ipvio.remote.pro.notifications.RemoteActionReceiver

/**
 * Compact home-screen remote widget: Mute | Play/Pause | CH- | CH+.
 * Uses lightweight RemoteViews so R8 build size and memory footprint stay minimal.
 */
class RemoteWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (widgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_remote_compact)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_OPEN_REMOTE_TAB, true)
            }
            val openPi = PendingIntent.getActivity(
                context,
                700,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_title, openPi)

            views.setOnClickPendingIntent(R.id.widget_btn_mute, actionPi(context, 701, RemoteActionReceiver.ACTION_MUTE))
            views.setOnClickPendingIntent(R.id.widget_btn_play, actionPi(context, 702, RemoteActionReceiver.ACTION_PLAY_PAUSE))
            views.setOnClickPendingIntent(R.id.widget_btn_ch_down, actionPi(context, 703, RemoteActionReceiver.ACTION_CH_DOWN))
            views.setOnClickPendingIntent(R.id.widget_btn_ch_up, actionPi(context, 704, RemoteActionReceiver.ACTION_CH_UP))

            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    private fun actionPi(context: Context, requestCode: Int, action: String): PendingIntent {
        val intent = Intent(context, RemoteActionReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
