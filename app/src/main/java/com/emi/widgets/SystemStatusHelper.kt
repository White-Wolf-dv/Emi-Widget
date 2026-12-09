package com.emi.widgets

import android.app.PendingIntent
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.min

data class SystemStatus(
    val batteryLevel: Int,
    val isCharging: Boolean,
    val timeEstimateText: String,
    val isWifiEnabled: Boolean,
    val isWifiConnected: Boolean,
    val isBluetoothOn: Boolean,
    val isSilentOn: Boolean,
    val isMobileDataOn: Boolean
)

object SystemStatusHelper {

    private const val PREFS_NAME = "emi_battery_prefs"
    private const val KEY_HISTORY = "battery_history"
    private const val KEY_LAST_CHARGING = "battery_last_charging"
    private const val KEY_ANCHOR_LEVEL = "battery_anchor_level"
    private const val WORK_NAME = "emi_battery_sampler"

    fun scheduleBatteryWorker(context: Context) {
        val request = PeriodicWorkRequestBuilder<BatterySampleWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun readSystemStatus(context: Context, forceChargingOverride: Boolean? = null): SystemStatus {
        val appCtx = context.applicationContext

        // Battery info
        val batteryIntent = appCtx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 78) ?: 78
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (scale > 0) (level * 100 / scale).coerceIn(0, 100) else 78
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0

        val detectedCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL ||
            plugged > 0
        val isCharging = forceChargingOverride ?: detectedCharging

        val estimateText = computeBatteryEstimate(
            appCtx,
            pct,
            isCharging,
            status == BatteryManager.BATTERY_STATUS_FULL
        )

        // Wi-Fi
        val wifiManager = appCtx.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val isWifiEnabled = try {
            wifiManager?.isWifiEnabled == true
        } catch (_: Exception) {
            false
        }

        val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = if (activeNetwork != null) cm.getNetworkCapabilities(activeNetwork) else null
        val isWifiConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

        // Bluetooth
        val btManager = appCtx.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val isBluetoothOn = try {
            btManager?.adapter?.isEnabled == true
        } catch (_: Exception) {
            false
        }

        // Silent / Mute mode
        val audioManager = appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val ringerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        val isSilentOn = ringerMode == AudioManager.RINGER_MODE_SILENT ||
            ringerMode == AudioManager.RINGER_MODE_VIBRATE

        // Mobile data
        val mobileDataSetting = Settings.Global.getInt(appCtx.contentResolver, "mobile_data", -1)
        val isMobileDataOn = if (mobileDataSetting != -1) {
            mobileDataSetting == 1
        } else {
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        }

        recordBatteryPoint(appCtx, pct, isCharging)

        return SystemStatus(
            batteryLevel = pct,
            isCharging = isCharging,
            timeEstimateText = estimateText,
            isWifiEnabled = isWifiEnabled,
            isWifiConnected = isWifiConnected,
            isBluetoothOn = isBluetoothOn,
            isSilentOn = isSilentOn,
            isMobileDataOn = isMobileDataOn
        )
    }

    private fun computeBatteryEstimate(
        context: Context,
        pct: Int,
        isCharging: Boolean,
        isFull: Boolean
    ): String {
        if (isFull) return "Fully charged"

        if (isCharging) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
                val remainingMs = try {
                    bm?.computeChargeTimeRemaining() ?: -1L
                } catch (_: Exception) {
                    -1L
                }
                if (remainingMs > 0L) {
                    val totalMin = (remainingMs / 60000L).toInt().coerceAtLeast(1)
                    val h = totalMin / 60
                    val m = totalMin % 60
                    return if (h > 0) "${h}h ${m}m to full" else "${m}m to full"
                }
            }
            return "Charging"
        }

        val estMinutes = (pct * 4.8f).toInt().coerceAtLeast(5)
        val h = estMinutes / 60
        val m = estMinutes % 60
        return if (h > 0) "${h}h ${m}m left" else "${m}m left"
    }

    fun recordBatteryPoint(context: Context, level: Int, isCharging: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val clampedLevel = level.coerceIn(0, 100)
        val hasPrevState = prefs.contains(KEY_LAST_CHARGING)
        val prevCharging = prefs.getBoolean(KEY_LAST_CHARGING, isCharging)

        val raw = prefs.getString(KEY_HISTORY, "") ?: ""
        val list = raw.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .toMutableList()

        if (!hasPrevState || prevCharging != isCharging) {
            list.clear()
            list.add(clampedLevel)
            prefs.edit()
                .putBoolean(KEY_LAST_CHARGING, isCharging)
                .putInt(KEY_ANCHOR_LEVEL, clampedLevel)
                .putString(KEY_HISTORY, list.joinToString(","))
                .apply()
            return
        }

        if (list.isEmpty() || list.last() != clampedLevel) {
            list.add(clampedLevel)
        }
        val trimmed = if (list.size > 16) list.takeLast(16) else list
        prefs.edit().putString(KEY_HISTORY, trimmed.joinToString(",")).apply()
    }

    fun getBatteryHistory(context: Context, currentLevel: Int, isCharging: Boolean): List<Int> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_HISTORY, "") ?: ""
        val saved = raw.split(",").mapNotNull { it.trim().toIntOrNull() }
        val base = currentLevel.coerceIn(5, 100)

        if (isCharging) {
            if (saved.size >= 5 && saved.last() > saved.first()) {
                return saved
            }
            val startLevel = (saved.firstOrNull() ?: (base - 22)).coerceAtMost(base - 14).coerceAtLeast(6)
            val span = (base - startLevel).coerceAtLeast(14)
            val fractions = listOf(0.0f, 0.18f, 0.14f, 0.44f, 0.40f, 0.76f, 1.0f)
            return fractions.mapIndexed { idx, frac ->
                if (idx == fractions.lastIndex) {
                    base
                } else {
                    (startLevel + span * frac).toInt().coerceIn(5, 100)
                }
            }
        } else {
            if (saved.size >= 5 && saved.first() > saved.last()) {
                return saved
            }
            val startLevel = (saved.firstOrNull() ?: (base + 22)).coerceAtLeast(base + 14).coerceAtMost(100)
            val span = (startLevel - base).coerceAtLeast(14)
            val fractions = listOf(0.0f, 0.16f, 0.12f, 0.46f, 0.42f, 0.78f, 1.0f)
            return fractions.mapIndexed { idx, frac ->
                if (idx == fractions.lastIndex) {
                    base
                } else {
                    (startLevel - span * frac).toInt().coerceIn(4, 100)
                }
            }
        }
    }

    fun createBatteryIconBitmap(level: Int, isCharging: Boolean): Bitmap {
        val width = 128
        val height = 66
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val borderColor = if (isCharging) Color.parseColor("#6EE7B7") else Color.parseColor("#CBD5E1")
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 4.5f
        }

        val bodyRect = RectF(4f, 6f, width - 16f, height - 6f)
        canvas.drawRoundRect(bodyRect, 14f, 14f, strokePaint)

        val nubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.FILL
        }
        val nubRect = RectF(width - 12f, height * 0.34f, width - 3f, height * 0.66f)
        canvas.drawRoundRect(nubRect, 4f, 4f, nubPaint)

        val fillColor = when {
            isCharging -> Color.parseColor("#30D158")
            level <= 20 -> Color.parseColor("#FF453A")
            level <= 35 -> Color.parseColor("#FFD60A")
            else -> Color.parseColor("#30D158")
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fillColor
            style = Paint.Style.FILL
        }
        val innerLeft = bodyRect.left + 8f
        val innerTop = bodyRect.top + 8f
        val innerBottom = bodyRect.bottom - 8f
        val maxFillWidth = (bodyRect.right - 8f) - innerLeft
        val fillWidth = max(12f, maxFillWidth * (level.coerceIn(0, 100) / 100f))

        val fillRect = RectF(innerLeft, innerTop, innerLeft + fillWidth, innerBottom)
        canvas.drawRoundRect(fillRect, 8f, 8f, fillPaint)

        if (isCharging) {
            val cx = (bodyRect.left + bodyRect.right) / 2f
            val cy = height / 2f
            val boltPath = Path().apply {
                moveTo(cx + 4f, cy - 19f)
                lineTo(cx - 12f, cy + 2f)
                lineTo(cx - 1f, cy + 2f)
                lineTo(cx - 5f, cy + 19f)
                lineTo(cx + 12f, cy - 2f)
                lineTo(cx + 1f, cy - 2f)
                close()
            }

            val boltOutlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0B1320")
                style = Paint.Style.STROKE
                strokeWidth = 4.5f
                strokeJoin = Paint.Join.ROUND
            }
            canvas.drawPath(boltPath, boltOutlinePaint)

            val boltFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FFFFFF")
                style = Paint.Style.FILL
            }
            canvas.drawPath(boltPath, boltFillPaint)
        }

        return bmp
    }

    fun createBatteryWaveBitmap(points: List<Int>, isCharging: Boolean, currentLevel: Int): Bitmap {
        val width = 460
        val height = 160
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val safePoints = if (points.size >= 2) points else listOf(20, 45, 50, 78)
        val count = safePoints.size

        val coords = ArrayList<Pair<Float, Float>>(count)
        val topPad = 18f
        val bottomY = height.toFloat()
        val minYFloor = bottomY - 12f
        val usableH = minYFloor - topPad

        for (i in 0 until count) {
            val x = (width.toFloat() * i) / (count - 1).toFloat()
            val normalized = safePoints[i].coerceIn(0, 100) / 100f
            val y = minYFloor - (usableH * normalized)
            coords.add(x to y)
        }

        val strokePath = Path()
        val fillPath = Path()

        strokePath.moveTo(coords[0].first, coords[0].second)
        fillPath.moveTo(0f, bottomY)
        fillPath.lineTo(coords[0].first, coords[0].second)

        for (i in 0 until count - 1) {
            val (x1, y1) = coords[i]
            val (x2, y2) = coords[i + 1]
            val cx = (x1 + x2) / 2f
            strokePath.cubicTo(cx, y1, cx, y2, x2, y2)
            fillPath.cubicTo(cx, y1, cx, y2, x2, y2)
        }

        fillPath.lineTo(width.toFloat(), bottomY)
        fillPath.close()

        val (topColor, midColor, lineColor) = when {
            isCharging -> Triple(
                Color.parseColor("#D930D158"),
                Color.parseColor("#8C1B7A3B"),
                Color.parseColor("#4ADE80")
            )
            currentLevel <= 20 -> Triple(
                Color.parseColor("#CCEF4444"),
                Color.parseColor("#7A991B1B"),
                Color.parseColor("#F87171")
            )
            currentLevel <= 35 -> Triple(
                Color.parseColor("#CCF59E0B"),
                Color.parseColor("#7A92400E"),
                Color.parseColor("#FBBF24")
            )
            else -> Triple(
                Color.parseColor("#C430D158"),
                Color.parseColor("#801B7A3B"),
                Color.parseColor("#34D366")
            )
        }

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                0f, topPad, 0f, bottomY,
                intArrayOf(topColor, midColor, Color.parseColor("#140E4D28")),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(fillPath, fillPaint)

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4.5f
            color = lineColor
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(strokePath, linePaint)

        val textLegibilityVeil = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                0f, 0f, width * 0.48f, 0f,
                intArrayOf(
                    Color.parseColor("#990F1724"),
                    Color.parseColor("#4D0F1724"),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.6f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width * 0.48f, bottomY, textLegibilityVeil)

        return bmp
    }

    fun createQuickTogglePendingIntent(
        context: Context,
        requestCode: Int,
        actionName: String
    ): PendingIntent {
        val intent = Intent(context, QuickToggleReceiver::class.java).apply {
            action = actionName
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun createSettingsPendingIntent(context: Context, requestCode: Int, target: String): PendingIntent {
        val intent = when (target) {
            "wifi", "mobile" -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                } else {
                    Intent(
                        if (target == "wifi") Settings.ACTION_WIFI_SETTINGS
                        else Settings.ACTION_DATA_ROAMING_SETTINGS
                    )
                }
            }
            "battery" -> Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
            "clock" -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
            else -> Intent(Settings.ACTION_SETTINGS)
        }.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }

        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun formatDuration(ms: Long): String {
        if (ms <= 0L) return "0:00"
        val totalSeconds = ms / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}
