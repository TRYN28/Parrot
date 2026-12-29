package com.parrot.browser

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.widget.RemoteViews
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class ParrotMediaService : Service() {

    private var mediaSession: MediaSession? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var fullTitle: String = "Reproducción en segundo plano"
    private var currentSubtitle: String = "Parrot Browser"
    private var currentPlaying: Boolean = true
    private var currentMuted: Boolean = false
    private var currentRepeat: Boolean = false
    private var currentArtworkUrl: String = ""
    private var currentArtworkBitmap: Bitmap? = null
    private val imageExecutor = Executors.newSingleThreadExecutor()

    companion object {
        const val CHANNEL_ID = "parrot_media_channel"
        const val NOTIF_ID = 4041
        const val ACTION_START = "com.parrot.browser.MEDIA_START"
        const val ACTION_STOP = "com.parrot.browser.MEDIA_STOP"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_SUBTITLE = "extra_subtitle"
        const val EXTRA_PLAYING = "extra_playing"
        const val EXTRA_MUTED = "extra_muted"
        const val EXTRA_REPEAT = "extra_repeat"
        const val EXTRA_ARTWORK_URL = "extra_artwork_url"

        @Volatile
        var instance: ParrotMediaService? = null

        fun start(context: Context, title: String, artworkUrl: String = "", subtitle: String = "Parrot Browser") {
            update(context, title, isPlaying = true, isMuted = false, isRepeat = false, artworkUrl = artworkUrl, subtitle = subtitle)
        }

        fun update(
            context: Context,
            title: String,
            isPlaying: Boolean,
            isMuted: Boolean,
            isRepeat: Boolean,
            artworkUrl: String = "",
            subtitle: String = ""
        ) {
            val running = instance
            if (running != null) {
                running.applyState(title, subtitle, isPlaying, isMuted, isRepeat, artworkUrl)
                return
            }
            val intent = Intent(context, ParrotMediaService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_SUBTITLE, subtitle)
                putExtra(EXTRA_PLAYING, isPlaying)
                putExtra(EXTRA_MUTED, isMuted)
                putExtra(EXTRA_REPEAT, isRepeat)
                putExtra(EXTRA_ARTWORK_URL, artworkUrl)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, ParrotMediaService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.stopService(intent) }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        mediaSession = MediaSession(this, "ParrotMediaSession").apply {
            isActive = true
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    sendBroadcast(Intent(MainActivity.ACTION_PIP_TOGGLE).setPackage(packageName))
                }
                override fun onPause() {
                    sendBroadcast(Intent(MainActivity.ACTION_PIP_TOGGLE).setPackage(packageName))
                }
                override fun onSkipToNext() {
                    sendBroadcast(Intent(MainActivity.ACTION_MEDIA_NEXT).setPackage(packageName))
                }
                override fun onSkipToPrevious() {
                    sendBroadcast(Intent(MainActivity.ACTION_MEDIA_PREV).setPackage(packageName))
                }
            })
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        imageExecutor.shutdownNow()
        if (instance === this) instance = null
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                mainHandler.removeCallbacksAndMessages(null)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                val title = intent?.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() }
                    ?: "Reproducción en segundo plano"
                val subtitle = intent?.getStringExtra(EXTRA_SUBTITLE)?.takeIf { it.isNotBlank() }
                    ?: "Parrot Browser"
                val isPlaying = intent?.getBooleanExtra(EXTRA_PLAYING, true) ?: true
                val isMuted = intent?.getBooleanExtra(EXTRA_MUTED, false) ?: false
                val isRepeat = intent?.getBooleanExtra(EXTRA_REPEAT, false) ?: false
                val artworkUrl = intent?.getStringExtra(EXTRA_ARTWORK_URL).orEmpty()
                ensureChannel()
                fullTitle = title
                currentSubtitle = subtitle
                currentPlaying = isPlaying
                currentMuted = isMuted
                currentRepeat = isRepeat
                if (artworkUrl != currentArtworkUrl) {
                    loadArtworkIfNeeded(artworkUrl)
                }
                updateMediaSessionState(title, subtitle, isPlaying)
                startForeground(NOTIF_ID, buildMediaNotification(title, subtitle, isPlaying, isMuted, isRepeat))
            }
        }
        return START_STICKY
    }

    private fun applyState(
        title: String,
        subtitle: String,
        isPlaying: Boolean,
        isMuted: Boolean,
        isRepeat: Boolean,
        artworkUrl: String
    ) {
        mainHandler.post {
            val clean = title.takeIf { it.isNotBlank() } ?: fullTitle
            val cleanSub = subtitle.takeIf { it.isNotBlank() } ?: currentSubtitle
            val artChanged = artworkUrl != currentArtworkUrl
            if (clean == fullTitle && cleanSub == currentSubtitle && isPlaying == currentPlaying && isMuted == currentMuted && isRepeat == currentRepeat && !artChanged) {
                return@post
            }
            fullTitle = clean
            currentSubtitle = cleanSub
            currentPlaying = isPlaying
            currentMuted = isMuted
            currentRepeat = isRepeat
            if (artChanged) {
                loadArtworkIfNeeded(artworkUrl)
            }
            pushNotificationUpdate(fullTitle)
        }
    }

    private fun loadArtworkIfNeeded(url: String) {
        currentArtworkUrl = url
        if (url.isBlank()) {
            currentArtworkBitmap = null
            return
        }
        imageExecutor.execute {
            val bmp = runCatching {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5000
                    instanceFollowRedirects = true
                }
                conn.inputStream.use { BitmapFactory.decodeStream(it) }
            }.getOrNull() ?: return@execute
            mainHandler.post {
                if (currentArtworkUrl == url) {
                    currentArtworkBitmap = bmp
                    pushNotificationUpdate(fullTitle)
                }
            }
        }
    }

    private fun pushNotificationUpdate(displayTitle: String) {
        ensureChannel()
        updateMediaSessionState(displayTitle, currentSubtitle, currentPlaying)
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildMediaNotification(displayTitle, currentSubtitle, currentPlaying, currentMuted, currentRepeat))
    }

    private fun updateMediaSessionState(title: String, subtitle: String, isPlaying: Boolean) {
        val session = mediaSession ?: return
        val metaBuilder = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, subtitle.ifBlank { "Parrot Browser" })
        currentArtworkBitmap?.let { bmp ->
            metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ART, bmp)
            metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, bmp)
        }
        session.setMetadata(metaBuilder.build())
        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or
                        PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or
                        PlaybackState.ACTION_SKIP_TO_PREVIOUS
                )
                .setState(
                    if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    PlaybackState.PLAYBACK_POSITION_UNKNOWN,
                    1.0f
                )
                .build()
        )
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Reproductor en segundo plano",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Controles multimedia de Parrot en segundo plano"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    private fun broadcastActionPending(action: String, reqCode: Int): PendingIntent {
        val intent = Intent(action).setPackage(packageName)
        return PendingIntent.getBroadcast(
            this,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildMediaNotification(
        title: String,
        subtitle: String,
        isPlaying: Boolean,
        isMuted: Boolean,
        isRepeat: Boolean
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_notif_prev),
            "Anterior",
            broadcastActionPending(MainActivity.ACTION_MEDIA_PREV, 11)
        ).build()

        val playPauseAction = Notification.Action.Builder(
            Icon.createWithResource(
                this,
                if (isPlaying) R.drawable.ic_pip_pause else R.drawable.ic_pip_play
            ),
            if (isPlaying) "Pausar" else "Reproducir",
            broadcastActionPending(MainActivity.ACTION_PIP_TOGGLE, 12)
        ).build()

        val nextAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_notif_next),
            "Siguiente",
            broadcastActionPending(MainActivity.ACTION_MEDIA_NEXT, 13)
        ).build()

        val repeatAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_notif_repeat),
            if (isRepeat) "Repetir: Sí" else "Auto",
            broadcastActionPending(MainActivity.ACTION_MEDIA_REPEAT, 14)
        ).build()

        val muteAction = Notification.Action.Builder(
            Icon.createWithResource(
                this,
                if (isMuted) R.drawable.ic_notif_mute else R.drawable.ic_notif_sound
            ),
            if (isMuted) "Silenciado" else "Sonido",
            broadcastActionPending(MainActivity.ACTION_MEDIA_MUTE, 15)
        ).build()

        val subText = subtitle.ifBlank {
            if (isPlaying) "Reproduciendo en Parrot" else "En pausa · Parrot"
        }

        val mediaStyle = Notification.MediaStyle()
            .setMediaSession(mediaSession?.sessionToken)
            .setShowActionsInCompactView(0, 1, 2)

        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_parrot)
            .setContentTitle(title)
            .setContentText(subText)
            .setContentIntent(openPending)
            .setStyle(mediaStyle)
            .addAction(prevAction)
            .addAction(playPauseAction)
            .addAction(nextAction)
            .addAction(repeatAction)
            .addAction(muteAction)
            .setOnlyAlertOnce(true)
            .setOngoing(isPlaying)
        currentArtworkBitmap?.let { builder.setLargeIcon(it) }
        return builder.build()
    }
}
