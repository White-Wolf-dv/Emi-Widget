package com.emi.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import android.widget.RemoteViews
import kotlin.math.min

class MusicPlayerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_MEDIA_PLAY_PAUSE -> handleMediaAction(context, isPlayPause = true) { controller ->
                val state = controller.playbackState?.state
                if (state == PlaybackState.STATE_PLAYING) {
                    controller.transportControls.pause()
                } else {
                    controller.transportControls.play()
                }
            }
            ACTION_MEDIA_NEXT -> handleMediaAction(context, isPlayPause = false) { controller ->
                controller.transportControls.skipToNext()
            }
            ACTION_MEDIA_PREV -> handleMediaAction(context, isPlayPause = false) { controller ->
                controller.transportControls.skipToPrevious()
            }
            ACTION_MEDIA_OPEN -> {
                val controller = getTargetController(context)
                if (controller?.sessionActivity != null) {
                    try {
                        controller.sessionActivity?.send()
                    } catch (_: Exception) {
                        openPreferredOrFallback(context)
                    }
                } else {
                    openPreferredOrFallback(context)
                }
            }
        }
    }

    private fun handleMediaAction(
        context: Context,
        isPlayPause: Boolean,
        action: (MediaController) -> Unit
    ) {
        val controller = getTargetController(context)
        if (controller != null) {
            action(controller)
            updateAllWidgets(context)
            return
        }

        val preferredPkg = MusicPrefsHelper.getPreferredPackage(context)
        if (preferredPkg.isNotEmpty() && isNotificationAccessEnabled(context)) {
            if (isPlayPause && sendMediaKeyToPackage(context, preferredPkg, KeyEvent.KEYCODE_MEDIA_PLAY)) {
                Handler(Looper.getMainLooper()).postDelayed({
                    updateAllWidgets(context.applicationContext)
                }, 1200L)
                return
            }
            if (launchPackage(context, preferredPkg)) return
        }

        openPreferredOrFallback(context)
    }

    private fun sendMediaKeyToPackage(context: Context, packageName: String, keyCode: Int): Boolean {
        val pm = context.packageManager
        val probeIntent = Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(packageName)
        val receivers = pm.queryBroadcastReceivers(probeIntent, PackageManager.MATCH_ALL)
        if (receivers.isEmpty()) return false

        val receiverInfo = receivers.first().activityInfo
        val targetComponent = ComponentName(receiverInfo.packageName, receiverInfo.name)
        val now = SystemClock.uptimeMillis()

        return try {
            val downIntent = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
                component = targetComponent
                putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            }
            val upIntent = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
                component = targetComponent
                putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(now, now + 20, KeyEvent.ACTION_UP, keyCode, 0))
            }
            context.sendBroadcast(downIntent)
            context.sendBroadcast(upIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun launchPackage(context: Context, packageName: String): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(launchIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun openPreferredOrFallback(context: Context) {
        if (!isNotificationAccessEnabled(context)) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            return
        }

        val preferredPkg = MusicPrefsHelper.getPreferredPackage(context)
        if (preferredPkg.isNotEmpty() && launchPackage(context, preferredPkg)) {
            return
        }

        val mainIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(mainIntent)
    }

    companion object {
        const val ACTION_MEDIA_PLAY_PAUSE = "com.emi.widgets.ACTION_MEDIA_PLAY_PAUSE"
        const val ACTION_MEDIA_NEXT = "com.emi.widgets.ACTION_MEDIA_NEXT"
        const val ACTION_MEDIA_PREV = "com.emi.widgets.ACTION_MEDIA_PREV"
        const val ACTION_MEDIA_OPEN = "com.emi.widgets.ACTION_MEDIA_OPEN"

        fun isNotificationAccessEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            return enabled.contains(context.packageName)
        }

        fun getTargetController(context: Context): MediaController? {
            if (!isNotificationAccessEnabled(context)) return null
            return try {
                val msm = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
                val component = ComponentName(context, MediaNotificationListenerService::class.java)
                val controllers = msm?.getActiveSessions(component) ?: return null
                val preferredPkg = MusicPrefsHelper.getPreferredPackage(context)

                if (preferredPkg.isNotEmpty()) {
                    controllers.firstOrNull { it.packageName == preferredPkg }
                } else {
                    controllers.firstOrNull {
                        it.playbackState?.state == PlaybackState.STATE_PLAYING
                    } ?: controllers.firstOrNull()
                }
            } catch (_: SecurityException) {
                null
            }
        }

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, MusicPlayerWidgetProvider::class.java)
            )
            for (id in ids) {
                updateWidget(context, manager, id)
            }
        }

        fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_music_player)
            val hasAccess = isNotificationAccessEnabled(context)
            val controller = getTargetController(context)
            val preferredPkg = MusicPrefsHelper.getPreferredPackage(context)
            val preferredLabel = MusicPrefsHelper.getPreferredLabel(context)

            if (!hasAccess) {
                views.setTextViewText(R.id.tv_track_title, "Media Access Needed")
                views.setTextViewText(R.id.tv_track_artist, "Tap here to enable access")
                views.setImageViewResource(R.id.iv_album_art, R.drawable.album_art_placeholder)
                views.setProgressBar(R.id.music_progress, 100, 35, false)
                views.setTextViewText(R.id.tv_time_current, "0:00")
                views.setTextViewText(R.id.tv_time_total, "0:00")
                views.setImageViewResource(R.id.btn_play_pause, R.drawable.ic_play)
            } else if (controller == null) {
                val idleTitle = if (preferredPkg.isNotEmpty()) preferredLabel else "Emi Player"
                val idleSubtitle = if (preferredPkg.isNotEmpty()) {
                    "Tap Play to start $preferredLabel"
                } else {
                    "Play music or pick an app in Emi"
                }
                views.setTextViewText(R.id.tv_track_title, idleTitle)
                views.setTextViewText(R.id.tv_track_artist, idleSubtitle)
                views.setImageViewResource(R.id.iv_album_art, R.drawable.album_art_placeholder)
                views.setProgressBar(R.id.music_progress, 100, 0, false)
                views.setTextViewText(R.id.tv_time_current, "0:00")
                views.setTextViewText(R.id.tv_time_total, "0:00")
                views.setImageViewResource(R.id.btn_play_pause, R.drawable.ic_play)
            } else {
                val metadata = controller.metadata
                val playbackState = controller.playbackState

                val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
                    ?.takeIf { it.isNotBlank() } ?: "Unknown Track"
                val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                    ?.takeIf { it.isNotBlank() }
                    ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                    ?: (if (preferredPkg.isNotEmpty()) preferredLabel else "Unknown Artist")

                val duration = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
                val isPlaying = playbackState?.state == PlaybackState.STATE_PLAYING

                var position = (playbackState?.position ?: 0L).coerceAtLeast(0L)
                if (isPlaying && playbackState != null && playbackState.lastPositionUpdateTime > 0L) {
                    val elapsed = SystemClock.elapsedRealtime() - playbackState.lastPositionUpdateTime
                    val speed = playbackState.playbackSpeed.takeIf { it > 0f } ?: 1f
                    position += (elapsed * speed).toLong()
                    if (duration > 0L) position = position.coerceAtMost(duration)
                }

                views.setTextViewText(R.id.tv_track_title, title)
                views.setTextViewText(R.id.tv_track_artist, artist)
                views.setTextViewText(R.id.tv_time_current, SystemStatusHelper.formatDuration(position))
                views.setTextViewText(R.id.tv_time_total, SystemStatusHelper.formatDuration(duration))

                val progressPct = if (duration > 0L) {
                    ((position * 100L) / duration).toInt().coerceIn(0, 100)
                } else {
                    0
                }
                views.setProgressBar(R.id.music_progress, 100, progressPct, false)
                views.setImageViewResource(
                    R.id.btn_play_pause,
                    if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play
                )

                val rawArt = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                    ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                if (rawArt != null) {
                    views.setImageViewBitmap(R.id.iv_album_art, makeRoundedSquareBitmap(rawArt, 200, 28f))
                } else {
                    views.setImageViewResource(R.id.iv_album_art, R.drawable.album_art_placeholder)
                }
            }

            views.setOnClickPendingIntent(R.id.music_header, buildActionIntent(context, ACTION_MEDIA_OPEN, 300))
            views.setOnClickPendingIntent(R.id.btn_shuffle, buildActionIntent(context, ACTION_MEDIA_OPEN, 301))
            views.setOnClickPendingIntent(R.id.btn_prev, buildActionIntent(context, ACTION_MEDIA_PREV, 302))
            views.setOnClickPendingIntent(R.id.btn_play_pause, buildActionIntent(context, ACTION_MEDIA_PLAY_PAUSE, 303))
            views.setOnClickPendingIntent(R.id.btn_next, buildActionIntent(context, ACTION_MEDIA_NEXT, 304))
            views.setOnClickPendingIntent(R.id.btn_repeat, buildActionIntent(context, ACTION_MEDIA_OPEN, 305))

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun buildActionIntent(context: Context, actionName: String, reqCode: Int): PendingIntent {
            val intent = Intent(context, MusicPlayerWidgetProvider::class.java).apply {
                action = actionName
            }
            return PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun makeRoundedSquareBitmap(source: Bitmap, targetSize: Int, cornerRadius: Float): Bitmap {
            val minEdge = min(source.width, source.height)
            val xOff = (source.width - minEdge) / 2
            val yOff = (source.height - minEdge) / 2
            val cropped = Bitmap.createBitmap(source, xOff, yOff, minEdge, minEdge)
            val scaled = Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true)

            val output = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val rect = Rect(0, 0, targetSize, targetSize)
            val rectF = RectF(rect)

            canvas.drawRoundRect(rectF, cornerRadius, cornerRadius, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(scaled, rect, rect, paint)
            return output
        }
    }
}
