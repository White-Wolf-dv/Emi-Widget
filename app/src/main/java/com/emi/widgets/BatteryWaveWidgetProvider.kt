package com.emi.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.widget.RemoteViews

class BatteryWaveWidgetProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        SystemStatusHelper.scheduleBatteryWorker(context)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        SystemStatusHelper.scheduleBatteryWorker(context)
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Intent.ACTION_POWER_CONNECTED -> updateAllWidgets(context, forceCharging = true)
            Intent.ACTION_POWER_DISCONNECTED -> updateAllWidgets(context, forceCharging = false)
            Intent.ACTION_BATTERY_LOW,
            Intent.ACTION_BATTERY_OKAY,
            Intent.ACTION_USER_PRESENT,
            AudioManager.RINGER_MODE_CHANGED_ACTION,
            "android.net.wifi.WIFI_STATE_CHANGED",
            "android.bluetooth.adapter.action.STATE_CHANGED",
            DigitalClockControlsWidgetProvider.ACTION_REFRESH_SYSTEM -> updateAllWidgets(context)
        }
    }

    companion object {
        fun updateAllWidgets(context: Context, forceCharging: Boolean? = null) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, BatteryWaveWidgetProvider::class.java)
            )
            for (id in ids) {
                updateWidget(context, manager, id, forceCharging)
            }
        }

        fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            forceCharging: Boolean? = null
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_battery_wave)
            val status = SystemStatusHelper.readSystemStatus(context, forceCharging)
            val history = SystemStatusHelper.getBatteryHistory(
                context,
                status.batteryLevel,
                status.isCharging
            )

            views.setImageViewBitmap(
                R.id.iv_wave_battery_icon,
                SystemStatusHelper.createBatteryIconBitmap(status.batteryLevel, status.isCharging)
            )
            views.setTextViewText(R.id.tv_wave_battery_percent, "${status.batteryLevel}%")
            views.setImageViewBitmap(
                R.id.iv_battery_wave,
                SystemStatusHelper.createBatteryWaveBitmap(
                    history,
                    status.isCharging,
                    status.batteryLevel
                )
            )

            val wifiActive = status.isWifiEnabled || status.isWifiConnected
            views.setInt(
                R.id.btn_wave_wifi,
                "setBackgroundResource",
                if (wifiActive) R.drawable.toggle_bg_active else R.drawable.toggle_bg_inactive
            )
            views.setInt(
                R.id.btn_wave_bluetooth,
                "setBackgroundResource",
                if (status.isBluetoothOn) R.drawable.toggle_bg_active else R.drawable.toggle_bg_inactive
            )
            views.setInt(
                R.id.btn_wave_silent,
                "setBackgroundResource",
                if (status.isSilentOn) R.drawable.toggle_bg_active else R.drawable.toggle_bg_inactive
            )
            views.setInt(
                R.id.btn_wave_mobile,
                "setBackgroundResource",
                if (status.isMobileDataOn) R.drawable.toggle_bg_active else R.drawable.toggle_bg_inactive
            )

            views.setOnClickPendingIntent(
                R.id.wave_top_section,
                SystemStatusHelper.createSettingsPendingIntent(context, 201, "battery")
            )
            views.setOnClickPendingIntent(
                R.id.btn_wave_wifi,
                SystemStatusHelper.createSettingsPendingIntent(context, 202, "wifi")
            )
            views.setOnClickPendingIntent(
                R.id.btn_wave_bluetooth,
                SystemStatusHelper.createQuickTogglePendingIntent(
                    context,
                    203,
                    QuickToggleReceiver.ACTION_TOGGLE_BLUETOOTH
                )
            )
            views.setOnClickPendingIntent(
                R.id.btn_wave_silent,
                SystemStatusHelper.createQuickTogglePendingIntent(
                    context,
                    204,
                    QuickToggleReceiver.ACTION_TOGGLE_SILENT
                )
            )
            views.setOnClickPendingIntent(
                R.id.btn_wave_mobile,
                SystemStatusHelper.createSettingsPendingIntent(context, 205, "mobile")
            )

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
