package com.tobiso.tobisoappnative

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.tobiso.tobisoappnative.notifications.NotificationKind
import com.tobiso.tobisoappnative.notifications.NotificationPrefs
import java.util.Calendar
import java.util.concurrent.TimeUnit

object NotificationScheduler {

    private fun uniqueName(kind: NotificationKind) = when (kind) {
        NotificationKind.STUDY -> "notification_17"
        NotificationKind.STUDY_CRITICAL -> "notification_20"
        NotificationKind.TOMORROW_EVENTS -> "events_tomorrow"
        NotificationKind.TODAY_EVENTS -> "events_today"
        NotificationKind.PET -> "pet_reminder"
    }

    /** At app start: enqueue what is enabled and missing, keep what already runs. */
    fun scheduleAll(context: Context) = apply(context, ExistingPeriodicWorkPolicy.KEEP)

    /** After the user changed settings: replace the periodic work so new times take effect. */
    fun reschedule(context: Context) = apply(context, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE)

    private fun apply(context: Context, policy: ExistingPeriodicWorkPolicy) {
        val settings = NotificationPrefs.load(context)
        val wm = WorkManager.getInstance(context)
        for (kind in NotificationKind.entries) {
            val s = settings[kind]
            if (!s.enabled) {
                wm.cancelUniqueWork(uniqueName(kind))
                continue
            }
            when (kind) {
                NotificationKind.STUDY -> schedulePeriodicNotification(context, s.hour, s.minute, isCritical = false, uniqueName(kind), policy)
                NotificationKind.STUDY_CRITICAL -> schedulePeriodicNotification(context, s.hour, s.minute, isCritical = true, uniqueName(kind), policy)
                NotificationKind.TOMORROW_EVENTS -> schedulePeriodicEventNotification(context, s.hour, s.minute, "tomorrow_events", uniqueName(kind), policy)
                NotificationKind.TODAY_EVENTS -> schedulePeriodicEventNotification(context, s.hour, s.minute, "today_events", uniqueName(kind), policy)
                // The pet has no time of day; toggling it on or off never needs a replace.
                NotificationKind.PET -> schedulePetReminder(context, uniqueName(kind))
            }
        }
    }

    private fun schedulePetReminder(context: Context, uniqueName: String) {
        val request = PeriodicWorkRequestBuilder<PetReminderWorker>(4, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            uniqueName, ExistingPeriodicWorkPolicy.KEEP, request
        )
    }

    private fun schedulePeriodicNotification(
        context: Context, hour: Int, minute: Int, isCritical: Boolean, uniqueName: String, policy: ExistingPeriodicWorkPolicy
    ) {
        val initialDelay = calculateInitialDelay(hour, minute)
        val data = Data.Builder()
            .putInt("hour", hour)
            .putBoolean("critical", isCritical)
            .build()
        val request = PeriodicWorkRequestBuilder<NotificationWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .setInputData(data)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(uniqueName, policy, request)
    }

    private fun schedulePeriodicEventNotification(
        context: Context, hour: Int, minute: Int, notificationType: String, uniqueName: String, policy: ExistingPeriodicWorkPolicy
    ) {
        val initialDelay = calculateInitialDelay(hour, minute)
        val data = Data.Builder()
            .putInt("hour", hour)
            .putInt("minute", minute)
            .putString("notification_type", notificationType)
            .build()
        val request = PeriodicWorkRequestBuilder<EventNotificationWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .setInputData(data)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(uniqueName, policy, request)
    }

    private fun calculateInitialDelay(hour: Int, minute: Int): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (target.before(now)) {
            target.add(Calendar.DAY_OF_MONTH, 1)
        }
        return target.timeInMillis - now.timeInMillis
    }
}
