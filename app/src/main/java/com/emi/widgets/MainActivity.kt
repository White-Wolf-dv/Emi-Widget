package com.emi.widgets

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat

class MainActivity : Activity() {

    companion object {
        const val EXTRA_REQUEST_BT_PERMISSION = "request_bt_permission"
        private const val REQ_CODE_BLUETOOTH = 1001
    }

    private lateinit var tvSelectedMusicApp: TextView
    private lateinit var tvMediaAccessStatus: TextView
    private lateinit var tvBluetoothStatus: TextView
    private lateinit var tvSilentAccessStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvSelectedMusicApp = findViewById(R.id.tv_selected_music_app)
        tvMediaAccessStatus = findViewById(R.id.tv_media_access_status)
        tvBluetoothStatus = findViewById(R.id.tv_bluetooth_status)
        tvSilentAccessStatus = findViewById(R.id.tv_silent_access_status)

        findViewById<Button>(R.id.btn_add_digital).setOnClickListener {
            pinWidget(DigitalClockControlsWidgetProvider::class.java)
        }
        findViewById<Button>(R.id.btn_add_music).setOnClickListener {
            pinWidget(MusicPlayerWidgetProvider::class.java)
        }
        findViewById<Button>(R.id.btn_add_analog).setOnClickListener {
            pinWidget(AnalogCalendarWidgetProvider::class.java)
        }
        findViewById<Button>(R.id.btn_add_wave).setOnClickListener {
            pinWidget(BatteryWaveWidgetProvider::class.java)
        }

        findViewById<Button>(R.id.btn_pick_music_app).setOnClickListener {
            showMusicAppPicker(showAllApps = false)
        }

        findViewById<Button>(R.id.btn_grant_bt_permission).setOnClickListener {
            requestBluetoothPermission()
        }

        findViewById<Button>(R.id.btn_grant_silent_access).setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        }

        findViewById<Button>(R.id.btn_grant_media_access).setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        findViewById<Button>(R.id.btn_refresh_all).setOnClickListener {
            AnalogCalendarWidgetProvider.updateAllWidgets(this)
            DigitalClockControlsWidgetProvider.updateAllWidgets(this)
            BatteryWaveWidgetProvider.updateAllWidgets(this)
            MusicPlayerWidgetProvider.updateAllWidgets(this)
            Toast.makeText(this, "همه ویجت‌های Emi به‌روزرسانی شدند.", Toast.LENGTH_SHORT).show()
        }

        SystemStatusHelper.scheduleBatteryWorker(this)

        if (intent?.getBooleanExtra(EXTRA_REQUEST_BT_PERMISSION, false) == true) {
            requestBluetoothPermission()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStatusLabels()
        DigitalClockControlsWidgetProvider.updateAllWidgets(this)
        BatteryWaveWidgetProvider.updateAllWidgets(this)
        MusicPlayerWidgetProvider.updateAllWidgets(this)
    }

    private fun refreshStatusLabels() {
        val currentMusicLabel = MusicPrefsHelper.getPreferredLabel(this)
        tvSelectedMusicApp.text = "اپ انتخاب‌شده: $currentMusicLabel"

        val mediaGranted = MusicPlayerWidgetProvider.isNotificationAccessEnabled(this)
        if (mediaGranted) {
            tvMediaAccessStatus.text = "دسترسی موزیک‌پلیر: فعال"
            tvMediaAccessStatus.setTextColor(Color.parseColor("#30D158"))
        } else {
            tvMediaAccessStatus.text = "دسترسی موزیک‌پلیر: غیرفعال"
            tvMediaAccessStatus.setTextColor(Color.parseColor("#94A3B8"))
        }

        val btGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        if (btGranted) {
            tvBluetoothStatus.text = "مجوز تغییر مستقیم بلوتوث: فعال"
            tvBluetoothStatus.setTextColor(Color.parseColor("#30D158"))
        } else {
            tvBluetoothStatus.text = "مجوز تغییر مستقیم بلوتوث: نیاز به تایید"
            tvBluetoothStatus.setTextColor(Color.parseColor("#94A3B8"))
        }

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val dndGranted = nm?.isNotificationPolicyAccessGranted == true
        if (dndGranted) {
            tvSilentAccessStatus.text = "مجوز بی‌صدا کردن گوشی: فعال"
            tvSilentAccessStatus.setTextColor(Color.parseColor("#30D158"))
        } else {
            tvSilentAccessStatus.text = "مجوز بی‌صدا کردن گوشی: نیاز به تایید"
            tvSilentAccessStatus.setTextColor(Color.parseColor("#94A3B8"))
        }
    }

    private fun showMusicAppPicker(showAllApps: Boolean) {
        val apps = if (showAllApps) {
            MusicPrefsHelper.getAllLaunchableApps(this)
        } else {
            MusicPrefsHelper.getDetectedMusicApps(this)
        }

        val options = ArrayList<MusicAppOption>()
        options.add(MusicAppOption("", MusicPrefsHelper.AUTO_LABEL))
        options.addAll(apps)

        val currentPkg = MusicPrefsHelper.getPreferredPackage(this)
        val labels = options.map { it.label }.toTypedArray()
        val checkedIndex = options.indexOfFirst { it.packageName == currentPkg }.coerceAtLeast(0)

        val builder = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(if (showAllApps) "انتخاب از همه برنامه‌ها" else "انتخاب اپلیکیشن موزیک")
            .setSingleChoiceItems(labels, checkedIndex) { dialog, which ->
                val chosen = options[which]
                MusicPrefsHelper.setPreferredApp(this, chosen.packageName, chosen.label)
                refreshStatusLabels()
                MusicPlayerWidgetProvider.updateAllWidgets(this)
                Toast.makeText(this, "پخش‌کننده تنظیم شد: ${chosen.label}", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            }
            .setNegativeButton("بستن", null)

        if (!showAllApps) {
            builder.setNeutralButton("نمایش همه برنامه‌ها") { dialog, _ ->
                dialog.dismiss()
                showMusicAppPicker(showAllApps = true)
            }
        }

        builder.show()
    }

    private fun requestBluetoothPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                Toast.makeText(this, "مجوز بلوتوث از قبل فعال است.", Toast.LENGTH_SHORT).show()
            } else {
                requestPermissions(
                    arrayOf(Manifest.permission.BLUETOOTH_CONNECT),
                    REQ_CODE_BLUETOOTH
                )
            }
        } else {
            Toast.makeText(this, "در این نسخه اندروید مجوز بلوتوث به‌صورت خودکار فعال است.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_CODE_BLUETOOTH) {
            refreshStatusLabels()
            DigitalClockControlsWidgetProvider.updateAllWidgets(this)
            BatteryWaveWidgetProvider.updateAllWidgets(this)
        }
    }

    private fun pinWidget(providerClass: Class<*>) {
        val appWidgetManager = AppWidgetManager.getInstance(this)
        val provider = ComponentName(this, providerClass)

        if (appWidgetManager.isRequestPinAppWidgetSupported) {
            appWidgetManager.requestPinAppWidget(provider, null, null)
        } else {
            Toast.makeText(
                this,
                "لطفاً ویجت را از صفحه اصلی گوشی (بخش Widgets) اضافه کنید.",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}
