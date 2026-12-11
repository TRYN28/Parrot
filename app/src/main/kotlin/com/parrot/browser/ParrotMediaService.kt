package com.parrot.browser

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper

class ParrotMediaService : Service() {

    private var mediaSession: MediaSession? = null
    private val tickerHandler = Handler(Looper.getMainLooper())
    private var fullTitle: String = "Reproducción en segundo plano"
    private var currentPlaying: Boolean = true
    private var currentMuted: Boolean = false
    private var currentRepeat: Boolean = false
    private var scrollOffset: Int = 0

    private val tickerRunnable = object : Runnable {
        override fun run() {
            if (currentPlaying && fullTitle.length > 20) {
                val padded = "$fullTitle   •   "
                scrollOffset = (scrollOffset + 1) % padded.length
                val doubled = padded + padded
                val windowText = doubled.substring(scrollOffset, (scrollOffset + 24).coerceAtMost(doubled.length))
                pushNotificationUpdate(windowText)
                tickerHandler.postDelayed(this, 380L)
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "parrot_media_channel"
        const val NOTIF_ID = 4041
        const val ACTION_START = "com.parrot.browser.MEDIA_START"
        const val ACTION_STOP = "com.parrot.browser.MEDIA_STOP"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_PLAYING = "extra_playing"
        const val EXTRA_MUTED = "extra_muted"
        const val EXTRA_REPEAT = "extra_repeat"

        @Volatile
        var instance: ParrotMediaService? = null

        fun start(context: Context, title: String) {
            update(context, title, isPlaying = true, isMuted = false, isRepeat = false)
        }

        fun update(
            context: Context,
            title: String,
            isPlaying: Boolean,
            isMuted: Boolean,
            isRepeat: Boolean
        ) {
            val running = instance
            if (running != null) {
                running.applyState(title, isPlaying, isMuted, isRepeat)
                return
            }
            val intent = Intent(context, ParrotMediaService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_PLAYING, isPlaying)
                putExtra(EXTRA_MUTED, isMuted)
                putExtra(EXTRA_REPEAT, isRepeat)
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
        tickerHandler.removeCallbacks(tickerRunnable)
        if (instance === this) instance = null
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                tickerHandler.removeCallbacks(tickerRunnable)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                val title = intent?.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() }
                    ?: "Reproducción en segundo plano"
                val isPlaying = intent?.getBooleanExtra(EXTRA_PLAYING, true) ?: true
                val isMuted = intent?.getBooleanExtra(EXTRA_MUTED, false) ?: false
                val isRepeat = intent?.getBooleanExtra(EXTRA_REPEAT, false) ?: false
                ensureChannel()
                fullTitle = title
                currentPlaying = isPlaying
                currentMuted = isMuted
                currentRepeat = isRepeat
                scrollOffset = 0
                updateMediaSessionState(title, isPlaying)
                startForeground(NOTIF_ID, buildMediaNotification(title, isPlaying, isMuted, isRepeat))
                restartTickerIfNeeded()
            }
        }
        return START_STICKY
    }

    private fun applyState(
        title: String,
        isPlaying: Boolean,
        isMuted: Boolean,
        isRepeat: Boolean
    ) {
        tickerHandler.post {
            val clean = title.takeIf { it.isNotBlank() } ?: fullTitle
            val titleChanged = clean != fullTitle
            fullTitle = clean
            currentPlaying = isPlaying
            currentMuted = isMuted
            currentRepeat = isRepeat
            if (titleChanged) scrollOffset = 0
            pushNotificationUpdate(fullTitle)
            restartTickerIfNeeded()
        }
    }

    private fun restartTickerIfNeeded() {
        tickerHandler.removeCallbacks(tickerRunnable)
        if (currentPlaying && fullTitle.length > 20) {
            tickerHandler.postDelayed(tickerRunnable, 650L)
        }
    }

    private fun pushNotificationUpdate(displayTitle: String) {
        ensureChannel()
        updateMediaSessionState(displayTitle, currentPlaying)
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildMediaNotification(displayTitle, currentPlaying, currentMuted, currentRepeat))
    }

    private fun updateMediaSessionState(title: String, isPlaying: Boolean) {
        val session = mediaSession ?: return
        session.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, "Parrot")
                .build()
        )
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

        val statusLine = buildString {
            append(if (isPlaying) "Reproduciendo" else "En pausa")
            append(" · ")
            append(if (isMuted) "Silenciado" else "Sonido")
            append(" · ")
            append(if (isRepeat) "Repetición" else "Auto")
        }

        val mediaStyle = Notification.MediaStyle()
            .setMediaSession(mediaSession?.sessionToken)
            .setShowActionsInCompactView(0, 1, 2)

        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_parrot)
            .setContentTitle(title)
            .setContentText(statusLine)
            .setContentIntent(openPending)
            .setStyle(mediaStyle)
            .addAction(prevAction)
            .addAction(playPauseAction)
            .addAction(nextAction)
            .addAction(repeatAction)
            .addAction(muteAction)
            .setOnlyAlertOnce(true)
            .setOngoing(isPlaying)
            .build()
    }
}
