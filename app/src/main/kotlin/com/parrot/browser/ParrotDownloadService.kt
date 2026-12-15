package com.parrot.browser

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.util.concurrent.atomic.AtomicInteger

class ParrotDownloadService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    companion object {
        const val CHANNEL_PROGRESS_ID = "parrot_downloads_progress"
        const val CHANNEL_DONE_ID = "parrot_downloads_done"
        const val PROGRESS_NOTIF_ID = 4088
        private const val ACTION_BEGIN = "com.parrot.browser.DL_BEGIN"
        private const val ACTION_UPDATE = "com.parrot.browser.DL_UPDATE"
        private const val ACTION_END = "com.parrot.browser.DL_END"
        private const val EXTRA_TITLE = "dl_title"
        private const val EXTRA_DETAIL = "dl_detail"
        private const val EXTRA_PCT = "dl_pct"

        // Application-lifetime scope so downloads NEVER cancel when Activity/ViewModel pauses or exits
        val downloadScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private val activeTasks = AtomicInteger(0)
        private val doneNotifSeq = AtomicInteger(5100)
        @Volatile
        private var lastUpdateMs: Long = 0L
        @Volatile
        private var instance: ParrotDownloadService? = null

        fun beginTask(context: Context, title: String, detail: String = "Conectando...", pct: Int = 0) {
            val appCtx = context.applicationContext
            activeTasks.incrementAndGet()
            lastUpdateMs = 0L
            val running = instance
            if (running != null) {
                running.updateForegroundNotification(title, detail, pct)
                return
            }
            val intent = Intent(appCtx, ParrotDownloadService::class.java).apply {
                action = ACTION_BEGIN
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_DETAIL, detail)
                putExtra(EXTRA_PCT, pct)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    appCtx.startForegroundService(intent)
                } else {
                    appCtx.startService(intent)
                }
            }
        }

        fun updateProgress(context: Context, title: String, detail: String, pct: Int) {
            val now = System.currentTimeMillis()
            if (now - lastUpdateMs < 420L && pct in 1..99) return
            lastUpdateMs = now
            val running = instance
            if (running != null) {
                running.updateForegroundNotification(title, detail, pct)
                return
            }
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, ParrotDownloadService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_DETAIL, detail)
                putExtra(EXTRA_PCT, pct)
            }
            runCatching { appCtx.startService(intent) }
        }

        fun endTask(context: Context) {
            val left = activeTasks.decrementAndGet().coerceAtLeast(0)
            if (left > 0) return
            activeTasks.set(0)
            val appCtx = context.applicationContext
            val running = instance
            if (running != null) {
                running.stopGracefully()
            } else {
                runCatching {
                    appCtx.stopService(Intent(appCtx, ParrotDownloadService::class.java))
                }
            }
        }

        fun notifyCompleted(context: Context, title: String, subtitle: String, tapIntent: Intent? = null) {
            val appCtx = context.applicationContext
            ensureChannels(appCtx)
            val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val targetIntent = tapIntent ?: Intent(appCtx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
            }
            val id = doneNotifSeq.incrementAndGet()
            val pi = PendingIntent.getActivity(
                appCtx,
                id,
                targetIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(appCtx, CHANNEL_DONE_ID)
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(appCtx)
            }
            val notif = builder
                .setSmallIcon(R.drawable.ic_launcher_parrot)
                .setContentTitle(title)
                .setContentText(subtitle)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            runCatching { nm.notify(id, notif) }
        }

        private fun ensureChannels(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_PROGRESS_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_PROGRESS_ID,
                    "Descargas en segundo plano",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Mantiene activas las descargas y actualizaciones de Parrot en segundo plano"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(ch)
            }
            if (nm.getNotificationChannel(CHANNEL_DONE_ID) == null) {
                val chDone = NotificationChannel(
                    CHANNEL_DONE_ID,
                    "Descargas completadas",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Avisa cuando un archivo o actualización está listo para abrir o instalar"
                }
                nm.createNotificationChannel(chDone)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        ensureChannels(this)
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Parrot::DownloadWakeLock").apply {
                setReferenceCounted(false)
                acquire(30 * 60 * 1000L)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_BEGIN
        if (action == ACTION_END || activeTasks.get() <= 0) {
            stopGracefully()
            return START_NOT_STICKY
        }
        val title = intent?.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Descargando..." }
        val detail = intent?.getStringExtra(EXTRA_DETAIL).orEmpty().ifBlank { "En segundo plano" }
        val pct = intent?.getIntExtra(EXTRA_PCT, 0) ?: 0
        startAsForeground(title, detail, pct)
        return START_NOT_STICKY
    }

    private fun startAsForeground(title: String, detail: String, pct: Int) {
        val notif = buildProgressNotification(title, detail, pct)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(PROGRESS_NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(PROGRESS_NOTIF_ID, notif)
        }
    }

    fun updateForegroundNotification(title: String, detail: String, pct: Int) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { nm.notify(PROGRESS_NOTIF_ID, buildProgressNotification(title, detail, pct)) }
    }

    private fun buildProgressNotification(title: String, detail: String, pct: Int): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val pi = PendingIntent.getActivity(
            this,
            PROGRESS_NOTIF_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val count = activeTasks.get().coerceAtLeast(1)
        val displayTitle = if (count > 1) "$title (+${count - 1} más)" else title
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_PROGRESS_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setSmallIcon(R.drawable.ic_launcher_parrot)
            .setContentTitle(displayTitle)
            .setContentText(detail)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, pct.coerceIn(0, 100), pct <= 0)
            .setContentIntent(pi)
            .build()
    }

    fun stopGracefully() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
        stopSelf()
    }

    override fun onDestroy() {
        instance = null
        runCatching {
            wakeLock?.let { if (it.isHeld) it.release() }
        }
        wakeLock = null
        super.onDestroy()
    }
}
