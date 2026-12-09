package com.emi.widgets

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.session.MediaSessionManager

data class MusicAppOption(
    val packageName: String,
    val label: String
)

object MusicPrefsHelper {
    private const val PREFS_NAME = "emi_music_prefs"
    private const val KEY_PACKAGE = "preferred_music_package"
    private const val KEY_LABEL = "preferred_music_label"
    const val AUTO_LABEL = "خودکار (آخرین اپ فعال)"

    fun getPreferredPackage(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_PACKAGE, "") ?: ""
    }

    fun getPreferredLabel(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pkg = prefs.getString(KEY_PACKAGE, "") ?: ""
        if (pkg.isEmpty()) return AUTO_LABEL
        return prefs.getString(KEY_LABEL, pkg) ?: pkg
    }

    fun setPreferredApp(context: Context, packageName: String, label: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_PACKAGE, packageName)
            .putString(KEY_LABEL, if (packageName.isEmpty()) AUTO_LABEL else label)
            .apply()
    }

    fun getDetectedMusicApps(context: Context): List<MusicAppOption> {
        val pm = context.packageManager
        val discoveredPackages = LinkedHashSet<String>()

        if (MusicPlayerWidgetProvider.isNotificationAccessEnabled(context)) {
            try {
                val msm = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
                val comp = ComponentName(context, MediaNotificationListenerService::class.java)
                msm?.getActiveSessions(comp)?.forEach { controller ->
                    if (controller.packageName.isNotBlank()) {
                        discoveredPackages.add(controller.packageName)
                    }
                }
            } catch (_: SecurityException) {
            }
        }

        val musicCategoryIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC)
        pm.queryIntentActivities(musicCategoryIntent, PackageManager.MATCH_ALL).forEach {
            discoveredPackages.add(it.activityInfo.packageName)
        }

        val browserServiceIntent = Intent("android.media.browse.MediaBrowserService")
        pm.queryIntentServices(browserServiceIntent, PackageManager.MATCH_ALL).forEach {
            discoveredPackages.add(it.serviceInfo.packageName)
        }

        val mediaButtonIntent = Intent(Intent.ACTION_MEDIA_BUTTON)
        pm.queryBroadcastReceivers(mediaButtonIntent, PackageManager.MATCH_ALL).forEach {
            discoveredPackages.add(it.activityInfo.packageName)
        }

        discoveredPackages.remove(context.packageName)

        return discoveredPackages.mapNotNull { pkg ->
            try {
                val appInfo = pm.getApplicationInfo(pkg, 0)
                val label = pm.getApplicationLabel(appInfo).toString().trim()
                if (label.isNotEmpty()) MusicAppOption(pkg, label) else null
            } catch (_: Exception) {
                null
            }
        }.sortedBy { it.label.lowercase() }
    }

    fun getAllLaunchableApps(context: Context): List<MusicAppOption> {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val seen = HashSet<String>()
        val result = ArrayList<MusicAppOption>()

        pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL).forEach { info ->
            val pkg = info.activityInfo.packageName
            if (pkg != context.packageName && seen.add(pkg)) {
                val label = info.loadLabel(pm).toString().trim().ifEmpty { pkg }
                result.add(MusicAppOption(pkg, label))
            }
        }
        return result.sortedBy { it.label.lowercase() }
    }
}
