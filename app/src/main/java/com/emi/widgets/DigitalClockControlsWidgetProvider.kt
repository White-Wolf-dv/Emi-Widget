package com.emi.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.media.AudioManager
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DigitalClockControlsWidgetProvider : AppWidgetProvider() {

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
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_BATTERY_LOW,
            Intent.ACTION_BATTERY_OKAY,
            Intent.ACTION_USER_PRESENT,
            AudioManager.RINGER_MODE_CHANGED_ACTION,
            "android.net.wifi.WIFI_STATE_CHANGED",
            "android.bluetooth.adapter.action.STATE_CHANGED",
            ACTION_REFRESH_SYSTEM -> updateAllWidgets(context)
        }
    }

    companion object {
        const val ACTION_REFRESH_SYSTEM = "com.emi.widgets.ACTION_REFRESH_SYSTEM"

        fun updateAllWidgets(context: Context, forceCharging: Boolean? = null) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, DigitalClockControlsWidgetProvider::class.java)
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
            val views = RemoteViews(context.packageName, R.layout.widget_digital_clock_controls)
            val status = SystemStatusHelper.readSystemStatus(context, forceCharging)

            val now = Date()
            val shortDate = SimpleDateFormat("EEE, MMM d", Locale.ENGLISH).format(now)
            val fullDay = SimpleDateFormat("EEEE", Locale.ENGLISH).format(now)
            views.setTextViewText(R.id.tv_digital_date, "$shortDate • $fullDay")

            views.setImageViewBitmap(
                R.id.iv_battery_icon,
                SystemStatusHelper.createBatteryIconBitmap(status.batteryLevel, status.isCharging)
            )
            views.setTextViewText(R.id.tv_battery_percent, "${status.batteryLevel}%")
            views.setTextViewText(R.id.tv_battery_estimate, status.timeEstimateText)
            views.setTextColor(
                R.id.tv_battery_estimate,
                if (status.isCharging) Color.parseColor("#30D158") else Color.parseColor("#94A3B8")
            )

            val activeColor = Color.parseColor("#1677FF")
            val inactiveColor = Color.parseColor("#94A3B8")

            // Wi-Fi
            val wifiActive = status.isWifiEnabled || status.isWifiConnected
            views.setInt(
                R.id.btn_wifi,
                "setBackgroundResource",
                if (wifiActive) R.drawable.toggle_bg_active else R.drawable.toggle_bg_inactive
            )
            views.setTextViewText(
                R.id.tv_wifi_status,
                when {
                    status.isWifiConnected -> "Connected"
                    status.isWifiEnabled -> "On"
                    else -> "Off"
                }
            )
            views.setTextColor(R.id.tv_wifi_status, if (wifiActive) activeColor else inactiveColor)

            // Bluetooth
            views.setInt(
                R.id.btn_bluetooth,
                "setBackgroundResource",
                if (status.isBluetoothOn) R.drawable.toggle_bg_active else R.drawable.toggle_bg_inactive
            )
            views.setTextViewText(R.id.tv_bt_status, if (status.isBluetoothOn) "On" else "Off")
            views.setTextColor(R.id.tv_bt_status, if (status.isBluetoothOn) activeColor else inactiveColor)

            // Silent
            views.setInt(
                R.id.btn_silent,
                "setBackgroundResource",
                if (status.isSilentOn) R.drawable.toggle_bg_active else R.drawable.toggle_bg_inactive
            )
            views.setTextViewText(R.id.tv_silent_status, if (status.isSilentOn) "On" else "Off")
            views.setTextColor(R.id.tv_silent_status, if (status.isSilentOn) activeColor else inactiveColor)

            // Mobile Data
            views.setInt(
                R.id.btn_mobile_data,
                "setBackgroundResource",
                if (status.isMobileDataOn) R.drawable.toggle_bg_active else R.drawable.toggle_bg_inactive
            )
            views.setTextViewText(R.id.tv_mobile_status, if (status.isMobileDataOn) "On" else "Off")
            views.setTextColor(R.id.tv_mobile_status, if (status.isMobileDataOn) activeColor else inactiveColor)

            // Click actions
            views.setOnClickPendingIntent(
                R.id.clock_container,
                SystemStatusHelper.createSettingsPendingIntent(context, 100, "clock")
            )
            views.setOnClickPendingIntent(
                R.id.battery_container,
                SystemStatusHelper.createSettingsPendingIntent(context, 101, "battery")
            )
            views.setOnClickPendingIntent(
                R.id.tile_wifi,
                SystemStatusHelper.createSettingsPendingIntent(context, 102, "wifi")
            )
            views.setOnClickPendingIntent(
                R.id.tile_bluetooth,
                SystemStatusHelper.createQuickTogglePendingIntent(
                    context,
                    103,
                    QuickToggleReceiver.ACTION_TOGGLE_BLUETOOTH
                )
            )
            views.setOnClickPendingIntent(
                R.id.tile_silent,
                SystemStatusHelper.createQuickTogglePendingIntent(
                    context,
                    104,
                    QuickToggleReceiver.ACTION_TOGGLE_SILENT
                )
            )
            views.setOnClickPendingIntent(
                R.id.tile_mobile_data,
                SystemStatusHelper.createSettingsPendingIntent(context, 105, "mobile")
            )

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
