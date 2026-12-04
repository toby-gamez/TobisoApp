package com.tobiso.tobisoappnative
import timber.log.Timber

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
import com.tobiso.tobisoappnative.di.injectedApiService
import com.tobiso.tobisoappnative.model.Event
import com.tobiso.tobisoappnative.model.EventType
import com.tobiso.tobisoappnative.model.LocalEventManager
import com.tobiso.tobisoappnative.notifications.DigestDay
import com.tobiso.tobisoappnative.notifications.NotificationKind
import com.tobiso.tobisoappnative.notifications.NotificationPrefs
import com.tobiso.tobisoappnative.notifications.buildEventDigest
// Converted to CoroutineWorker: no runBlocking needed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class EventNotificationWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
    // for logging human readable times
    private val logDateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

    override suspend fun doWork(): Result {
        return try {
            val notificationType = inputData.getString("notification_type") ?: "today_events"

            when (notificationType) {
                "tomorrow_events" -> handleTomorrowEventsNotification()
                "today_events" -> handleTodayEventsNotification()
            }

            Result.success()
        } catch (e: Exception) {
            Timber.e(e, "Error in notification worker")
            Result.failure()
        }
    }

    private suspend fun handleTomorrowEventsNotification() {
        if (!NotificationPrefs.isEnabled(context, NotificationKind.TOMORROW_EVENTS)) return
        try {
            val tomorrow = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, 1) }
            val events = getEventsForDate(tomorrow.time)
            Timber.d("Tomorrow digest: ${events.size} events")
            val digest = buildEventDigest(events, DigestDay.TOMORROW, NotificationPrefs.load(context).schoolDayDigest) ?: return
            showEventNotification(
                notificationId = 3000,
                channelId = "tobiso_events_tomorrow",
                channelName = "Přehled zítřka",
                title = digest.title,
                content = digest.content,
                isCritical = false
            )
        } catch (e: Exception) {
            Timber.e(e, "Error loading tomorrow events")
        }
    }

    private suspend fun handleTodayEventsNotification() {
        if (!NotificationPrefs.isEnabled(context, NotificationKind.TODAY_EVENTS)) return
        try {
            val events = getEventsForDate(Calendar.getInstance().time)
            Timber.d("Today digest: ${events.size} events")
            val digest = buildEventDigest(events, DigestDay.TODAY, NotificationPrefs.load(context).schoolDayDigest) ?: return
            showEventNotification(
                notificationId = 3001,
                channelId = "tobiso_events_today",
                channelName = "Přehled dne",
                title = digest.title,
                content = digest.content,
                isCritical = false
            )
        } catch (e: Exception) {
            Timber.e(e, "Error loading today events")
        }
    }

    private suspend fun getEventsForDate(date: Date): List<Event> {
        val calendar = Calendar.getInstance().apply { time = date }
        
        // Začátek dne
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val startDate = dateFormat.format(calendar.time)
        
        // Konec dne
        calendar.set(Calendar.HOUR_OF_DAY, 23)
        calendar.set(Calendar.MINUTE, 59)
        calendar.set(Calendar.SECOND, 59)
        val endDate = dateFormat.format(calendar.time)
        
        try {
            Timber.d("Requesting events range: $startDate - $endDate")
            val allEventsArray = withContext(Dispatchers.IO) {
                val api = applicationContext.injectedApiService()
                // Signed-in students also get reminders for their class / group / personal events.
                if (com.tobiso.tobisoappnative.model.AuthSession.isSignedIn) {
                    runCatching { api.getMyEvents(startDate, endDate) }
                        .getOrElse { api.getEventsInRange(startDate, endDate) }
                } else {
                    api.getEventsInRange(startDate, endDate)
                }
            }
            val allEvents = allEventsArray.toList()

            Timber.d("API returned ${allEvents.size} events (raw)")

            // Filtruj události, které se skutečně překrývají s daným dnem
            val filtered = allEvents.filter { event ->
                val hasStart = event.startDate != null
                val overlaps = hasStart && doesEventOverlapDay(event, date)
                Timber.d(
                "Event check id=${event.id} title=${event.getTitleSafe()} start=${event.startDate?.let { logDateFormat.format(it) }} end=${event.endDate?.let { logDateFormat.format(it) }} isAllDay=${event.isAllDaySafe()} overlaps=$overlaps"
                )
                overlaps
            }

            Timber.d("Filtered to ${filtered.size} events for date ${logDateFormat.format(date)}")
            return filtered
        } catch (e: Exception) {
            Timber.e(e, "Error fetching events for date $date")
            Timber.w("API failed, trying fallback logic...")

            // FALLBACK: Zkus použít lokální data nebo základní víkendovou logiku
            return getFallbackEventsForDate(date)
        }
    }

    private fun doesEventOverlapDay(event: Event, targetDate: Date): Boolean {
        val eventStart = event.getStartDateSafe()
        val eventEnd = event.getEndDateSafe()
        
        val targetCal = Calendar.getInstance().apply { time = targetDate }
        val targetDayStart = Calendar.getInstance().apply {
            set(targetCal.get(Calendar.YEAR), targetCal.get(Calendar.MONTH), targetCal.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.time
        
        val targetDayEnd = Calendar.getInstance().apply {
            set(targetCal.get(Calendar.YEAR), targetCal.get(Calendar.MONTH), targetCal.get(Calendar.DAY_OF_MONTH), 23, 59, 59)
            set(Calendar.MILLISECOND, 999)
        }.time
        
        // Speciální ošetření pro jednodenní události: porovnej rok/měsíc/den místo reference equality
        val eventCal = Calendar.getInstance().apply { time = eventStart }
        val eventDayStart = Calendar.getInstance().apply {
            set(eventCal.get(Calendar.YEAR), eventCal.get(Calendar.MONTH), eventCal.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.time
        if (eventDayStart.time == targetDayStart.time && eventStart.time == eventEnd.time) {
            return true
        }
        
        // Standardní logika pro rozpětí událostí
        return (eventStart.before(targetDayEnd) || eventStart == targetDayEnd) &&
               (eventEnd.after(targetDayStart) || eventEnd == targetDayStart)
    }

    private fun showEventNotification(
        notificationId: Int,
        channelId: String,
        channelName: String,
        title: String,
        content: String,
        isCritical: Boolean
    ) {
        createNotificationChannel(channelId, channelName, isCritical)
        
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            // Přesměruj na kalendář
            putExtra("navigate_to", "calendar")
        }
        val pendingIntent = PendingIntent.getActivity(context, notificationId, intent, PendingIntent.FLAG_IMMUTABLE)
        
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setPriority(if (isCritical) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
        
        // Kontrola oprávnění pro notifikace
        val hasPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        
        if (hasPermission) {
            try {
                with(NotificationManagerCompat.from(context)) {
                    notify(notificationId, builder.build())
                }
            } catch (_: SecurityException) {
                // Oprávnění nebylo uděleno, notifikace nebude zobrazena
            }
        }
    }

    /**
     * Fallback logika když API není dostupné (background worker problém)
     */
    private suspend fun getFallbackEventsForDate(date: Date): List<Event> {
        Timber.d("Using fallback logic for date: $date")
        
        try {
            // 1. Zkus nejdřív lokální události (místně uložené)
            val localEvents = withContext(Dispatchers.IO) {
                LocalEventManager.expandRecurringEvents(
                    context,
                    date,
                    Date(date.time + 24 * 60 * 60 * 1000) // +1 den
                )
            }
            
            // Filtruj události pro konkrétní den
            val relevantLocalEvents = localEvents.filter { event ->
                doesEventOverlapDay(event, date)
            }
            
            Timber.d("Found ${relevantLocalEvents.size} local events")
            
            if (relevantLocalEvents.isNotEmpty()) {
                return relevantLocalEvents
            }
            
            // 2. Pokud nejsou lokální události, použij základní víkendovou logiku
            val calendar = Calendar.getInstance().apply { time = date }
            val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
            
            Timber.d("No local events, checking day of week: $dayOfWeek")
            
            // Pokud je víkend, vytvoř umělou událost "víkend"
            if (dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY) {
                val dayName = if (dayOfWeek == Calendar.SATURDAY) "Sobota" else "Neděle"
                Timber.d("Creating artificial weekend event for $dayName")
                
                // Vytvoř umělou událost pro víkend
                val weekendEvent = Event(
                    id = -999999, // Speciální ID pro fallback události
                    title = "Víkend - $dayName",
                    description = "Automaticky vytvořeno - není připojení k serveru",
                    startDate = date,
                    endDate = date,
                    isAllDay = true,
                    location = null,
                    color = "#33d17a",
                    isRecurring = false,
                    recurrencePattern = null,
                    recurrenceEndDate = null,
                    isLocal = true,
                    type = EventType.DayOff.name
                )
                
                return listOf(weekendEvent)
            }
            
            Timber.d("Weekday and no local events - assuming school day")
            return emptyList() // Všední den bez událostí = škola
            
        } catch (e: Exception) {
            Timber.e(e, "Error in fallback logic")
            
            // Poslední záchrana: základní víkendová logika bez lokálních dat
            val calendar = Calendar.getInstance().apply { time = date }
            val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
            
            if (dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY) {
                Timber.w("Emergency fallback: assuming weekend is free day")
                return listOf(Event(
                    id = -999998,
                    title = "Víkend",
                    description = "Nouzové řešení - chyba při načítání dat",
                    startDate = date,
                    endDate = date,
                    isAllDay = true,
                    location = null,
                    color = "#ff6b6b",
                    isRecurring = false,
                    recurrencePattern = null,
                    recurrenceEndDate = null,
                    isLocal = true,
                    type = EventType.DayOff.name
                ))
            }
            
            return emptyList()
        }
    }

    private fun createNotificationChannel(channelId: String, channelName: String, isCritical: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val descriptionText = when (channelId) {
                "tobiso_events_today" -> "Ranní přehled dne: volno, testy, úkoly nebo škola"
                "tobiso_events_tomorrow" -> "Večerní přehled zítřka: volno, testy, úkoly nebo škola"
                else -> "Notifikace o školním kalendáři"
            }
            val importance = if (isCritical) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_DEFAULT
            val channel = NotificationChannel(channelId, channelName, importance).apply {
                description = descriptionText
            }
            val notificationManager: NotificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }
}