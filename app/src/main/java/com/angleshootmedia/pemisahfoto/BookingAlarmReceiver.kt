package com.angleshootmedia.pemisahfoto

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat

class BookingAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("event_name") ?: "Jadwal Event AS_Media"
        val client = intent.getStringExtra("client_name") ?: ""
        val location = intent.getStringExtra("location") ?: ""
        val timeText = intent.getStringExtra("time_text") ?: ""
        val notifId = intent.getIntExtra("notif_id", 1001)

        ensureChannel(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_tab", 1)
        }
        val piFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else PendingIntent.FLAG_UPDATE_CURRENT
        val contentPi = PendingIntent.getActivity(context, notifId, openIntent, piFlags)

        val detail = buildString {
            if (timeText.isNotEmpty()) append(timeText)
            if (client.isNotEmpty()) append(" • ").append(client)
            if (location.isNotEmpty()) append(" @ ").append(location)
        }.ifEmpty { "Pengingat jadwal pemotretan." }

        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Pengingat: $title")
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setSound(alarmSound)
            .setVibrate(longArrayOf(0, 350, 200, 350))
            .setAutoCancel(true)
            .setContentIntent(contentPi)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(notifId, notif)
    }

    companion object {
        const val CHANNEL_ID = "as_media_booking_alarms"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (nm.getNotificationChannel(CHANNEL_ID) != null) return
                val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val audioAttr = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Pengingat Jadwal Booking",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notifikasi & alarm pengingat event/booking client AS_Media"
                    enableVibration(true)
                    setSound(sound, audioAttr)
                }
                nm.createNotificationChannel(ch)
            }
        }

        fun schedule(context: Context, item: BookingItem) {
            cancel(context, item.id)
            if (item.alarmMinutes < 0 || item.status == "BATAL" || item.status == "SELESAI") return
            val triggerAt = item.eventTimeMillis - item.alarmMinutes * 60_000L
            if (triggerAt <= System.currentTimeMillis() - 60_000L) return

            ensureChannel(context)
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, BookingAlarmReceiver::class.java).apply {
                putExtra("event_name", item.eventName)
                putExtra("client_name", item.clientName)
                putExtra("location", item.location)
                putExtra("time_text", item.formattedDateTime())
                putExtra("notif_id", item.id.hashCode())
            }
            val piFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else PendingIntent.FLAG_UPDATE_CURRENT
            val pi = PendingIntent.getBroadcast(context, item.id.hashCode(), intent, piFlags)

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, maxOf(triggerAt, System.currentTimeMillis() + 2000L), pi)
                } else {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, maxOf(triggerAt, System.currentTimeMillis() + 2000L), pi)
                }
            } catch (_: SecurityException) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, maxOf(triggerAt, System.currentTimeMillis() + 2000L), pi)
            }
        }

        fun cancel(context: Context, id: String) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, BookingAlarmReceiver::class.java)
            val piFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else PendingIntent.FLAG_UPDATE_CURRENT
            val pi = PendingIntent.getBroadcast(context, id.hashCode(), intent, piFlags)
            am.cancel(pi)
        }
    }
}
