package com.emi.widgets

import android.Manifest
import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat

class QuickToggleReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_TOGGLE_BLUETOOTH = "com.emi.widgets.ACTION_TOGGLE_BLUETOOTH"
        const val ACTION_TOGGLE_SILENT = "com.emi.widgets.ACTION_TOGGLE_SILENT"
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_TOGGLE_BLUETOOTH -> handleBluetoothToggle(context)
            ACTION_TOGGLE_SILENT -> handleSilentToggle(context)
        }
    }

    @Suppress("DEPRECATION")
    private fun handleBluetoothToggle(context: Context) {
        val appCtx = context.applicationContext

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val granted = ContextCompat.checkSelfPermission(
                appCtx,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                Toast.makeText(
                    appCtx,
                    "لطفاً ابتدا در برنامه Emi مجوز بلوتوث را فعال کنید.",
                    Toast.LENGTH_LONG
                ).show()
                val mainIntent = Intent(appCtx, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    putExtra(MainActivity.EXTRA_REQUEST_BT_PERMISSION, true)
                }
                appCtx.startActivity(mainIntent)
                return
            }
        }

        val btManager = appCtx.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter
        if (adapter == null) {
            Toast.makeText(appCtx, "بلوتوث روی این دستگاه در دسترس نیست.", Toast.LENGTH_SHORT).show()
            return
        }

        val wasEnabled = try {
            adapter.isEnabled
        } catch (_: SecurityException) {
            false
        }

        val pendingResult = goAsync()
        Thread {
            var toggledDirectly = false
            try {
                toggledDirectly = if (wasEnabled) adapter.disable() else adapter.enable()
            } catch (_: SecurityException) {
                toggledDirectly = false
            }

            if (!toggledDirectly) {
                val cmd = if (wasEnabled) "cmd bluetooth_manager disable" else "cmd bluetooth_manager enable"
                toggledDirectly = tryRunRootCommand(cmd)
            }

            val mainHandler = Handler(Looper.getMainLooper())
            if (toggledDirectly) {
                mainHandler.postDelayed({ refreshSystemWidgets(appCtx) }, 500L)
                mainHandler.postDelayed({
                    refreshSystemWidgets(appCtx)
                    pendingResult.finish()
                }, 1400L)
            } else {
                mainHandler.post {
                    if (!wasEnabled) {
                        val enableIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        try {
                            appCtx.startActivity(enableIntent)
                        } catch (_: Exception) {
                            openSettings(appCtx, Settings.ACTION_BLUETOOTH_SETTINGS)
                        }
                    } else {
                        Toast.makeText(
                            appCtx,
                            "سیستم‌عامل خاموش کردن مستقیم بلوتوث را محدود کرده است.",
                            Toast.LENGTH_SHORT
                        ).show()
                        openSettings(appCtx, Settings.ACTION_BLUETOOTH_SETTINGS)
                    }
                    refreshSystemWidgets(appCtx)
                    pendingResult.finish()
                }
            }
        }.start()
    }

    private fun handleSilentToggle(context: Context) {
        val appCtx = context.applicationContext
        val audioManager = appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val notificationManager =
            appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

        val hasDndPolicyAccess = notificationManager?.isNotificationPolicyAccessGranted == true
        if (!hasDndPolicyAccess) {
            Toast.makeText(
                appCtx,
                "برای بی‌صدا کردن گوشی، دسترسی Do Not Disturb را برای Emi فعال کنید.",
                Toast.LENGTH_LONG
            ).show()
            openSettings(appCtx, Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            return
        }

        try {
            val currentMode = audioManager.ringerMode
            if (currentMode == AudioManager.RINGER_MODE_NORMAL) {
                audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
            } else {
                audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
            }
            refreshSystemWidgets(appCtx)
        } catch (_: SecurityException) {
            openSettings(appCtx, Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        }
    }

    private fun tryRunRootCommand(command: String): Boolean {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("su", "-c", command))
            val exitCode = process.waitFor()
            exitCode == 0
        } catch (_: Exception) {
            false
        }
    }

    private fun openSettings(context: Context, action: String) {
        val intent = Intent(action).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun refreshSystemWidgets(context: Context) {
        DigitalClockControlsWidgetProvider.updateAllWidgets(context)
        BatteryWaveWidgetProvider.updateAllWidgets(context)
    }
}
