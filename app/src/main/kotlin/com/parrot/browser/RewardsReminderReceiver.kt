package com.parrot.browser

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import java.util.Calendar

class RewardsReminderReceiver : BroadcastReceiver() {

    companion object {
        const val CHANNEL_ID = "parrot_rewards_daily"
        const val NOTIF_ID = 4088
        const val ACTION_DAILY_REMINDER = "com.parrot.browser.REWARDS_DAILY_REMINDER"
        const val EXTRA_OPEN_REWARDS = "extra_open_rewards"

        fun scheduleDaily(context: Context, enabled: Boolean) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, RewardsReminderReceiver::class.java).apply {
                action = ACTION_DAILY_REMINDER
            }
            val pi = PendingIntent.getBroadcast(
                context,
                4088,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.cancel(pi)
            if (!enabled) return

            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 10)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            am.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                cal.timeInMillis,
                AlarmManager.INTERVAL_DAY,
                pi
            )
        }
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL_ID) == null) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Misiones Microsoft Rewards",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Recordatorio diario de nuevas misiones y puntos en Microsoft Rewards"
            }
            nm.createNotificationChannel(ch)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_REWARDS, true)
        }
        val openPi = PendingIntent.getActivity(
            context,
            4089,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_parrot)
            .setContentTitle("Microsoft Rewards · Nuevas misiones diarias")
            .setContentText("Hay tareas y búsquedas disponibles para reclamar puntos hoy.")
            .setContentIntent(openPi)
            .setAutoCancel(true)
            .build()

        runCatching { nm.notify(NOTIF_ID, notif) }
    }
}
