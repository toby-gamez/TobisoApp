package com.tobiso.tobisoappnative.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.tobiso.tobisoappnative.MainActivity
import com.tobiso.tobisoappnative.R
import com.tobiso.tobisoappnative.model.EventType

/** Shows one [EventReminder] and forgets it. */
class EventReminderWorker(
    private val context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val id = inputData.getString(KEY_ID) ?: return Result.success()
        val reminder = EventReminderManager.get(context, id) ?: return Result.success()

        val now = System.currentTimeMillis()
        val type = EventType.parse(reminder.eventType)
        val title = "${typeEmoji(type)} ${reminder.eventTitle}"
        val content = buildString {
            append(describeEventTime(reminder.eventStart, reminder.eventAllDay, now))
            type?.takeIf { it != EventType.Other }?.let { append(" · ").append(it.label) }
        }

        createChannel()
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("navigate_to", "event")
            putExtra("event_id", reminder.eventId)
        }
        val notificationId = NOTIFICATION_ID_BASE + (reminder.id.hashCode() and 0xFFFF)
        val pendingIntent = PendingIntent.getActivity(
            context, notificationId, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(content)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (allowed) {
            try {
                NotificationManagerCompat.from(context).notify(notificationId, notification)
            } catch (_: SecurityException) {}
        }
        EventReminderManager.markDelivered(context, id)
        return Result.success()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Připomínky událostí", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Připomínky, které si nastavíš u událostí v kalendáři"
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    companion object {
        const val KEY_ID = "reminder_id"
        private const val CHANNEL_ID = "tobiso_event_reminders"
        private const val NOTIFICATION_ID_BASE = 40000
    }
}
