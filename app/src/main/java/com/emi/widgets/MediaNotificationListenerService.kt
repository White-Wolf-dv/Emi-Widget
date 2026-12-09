package com.emi.widgets

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService

class MediaNotificationListenerService : NotificationListenerService() {

    private var mediaSessionManager: MediaSessionManager? = null
    private val trackedControllers = mutableListOf<Pair<MediaController, MediaController.Callback>>()

    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            attachToAllControllers(controllers)
            MusicPlayerWidgetProvider.updateAllWidgets(applicationContext)
        }

    override fun onListenerConnected() {
        super.onListenerConnected()
        try {
            val component = ComponentName(this, MediaNotificationListenerService::class.java)
            mediaSessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
            mediaSessionManager?.addOnActiveSessionsChangedListener(sessionsChangedListener, component)
            val controllers = mediaSessionManager?.getActiveSessions(component)
            attachToAllControllers(controllers)
            MusicPlayerWidgetProvider.updateAllWidgets(applicationContext)
        } catch (_: SecurityException) {
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        detachAllControllers()
        try {
            mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsChangedListener)
        } catch (_: Exception) {
        }
    }

    private fun attachToAllControllers(controllers: List<MediaController>?) {
        detachAllControllers()
        controllers?.forEach { controller ->
            val pkg = controller.packageName
            val cb = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) {
                    val preferred = MusicPrefsHelper.getPreferredPackage(applicationContext)
                    if (preferred.isEmpty() || preferred == pkg) {
                        MusicPlayerWidgetProvider.updateAllWidgets(applicationContext)
                    }
                }

                override fun onMetadataChanged(metadata: MediaMetadata?) {
                    val preferred = MusicPrefsHelper.getPreferredPackage(applicationContext)
                    if (preferred.isEmpty() || preferred == pkg) {
                        MusicPlayerWidgetProvider.updateAllWidgets(applicationContext)
                    }
                }
            }
            try {
                controller.registerCallback(cb)
                trackedControllers.add(controller to cb)
            } catch (_: Exception) {
            }
        }
    }

    private fun detachAllControllers() {
        trackedControllers.forEach { (controller, cb) ->
            try {
                controller.unregisterCallback(cb)
            } catch (_: Exception) {
            }
        }
        trackedControllers.clear()
    }
}
