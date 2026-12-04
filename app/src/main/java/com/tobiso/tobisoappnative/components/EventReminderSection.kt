package com.tobiso.tobisoappnative.components

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tobiso.tobisoappnative.model.Event
import com.tobiso.tobisoappnative.notifications.EventReminderManager
import com.tobiso.tobisoappnative.notifications.reminderPresets
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

private val reminderFormat get() = SimpleDateFormat("EEEE d. M. 'v' H:mm", Locale.forLanguageTag("cs"))

/** "Připomenout" card in the event detail: quick presets, a custom time and the reminders already set. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EventReminderSection(event: Event, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { EventReminderManager.initialize(context) }
    val all by EventReminderManager.reminders.collectAsStateWithLifecycle()
    val mine = all.filter { it.eventId == event.id }
    val now = remember { System.currentTimeMillis() }
    val eventStart = event.getStartDateSafe().time
    val presets = remember(event.id, eventStart) { reminderPresets(eventStart, event.isAllDaySafe(), now) }

    var showDatePicker by remember { mutableStateOf(false) }
    var pickedDateUtc by remember { mutableStateOf<Long?>(null) }

    fun add(triggerAt: Long) {
        if (EventReminderManager.add(context, event, triggerAt) == null) {
            Toast.makeText(context, "Tenhle čas už je pryč nebo je připomínka nastavená", Toast.LENGTH_SHORT).show()
        }
    }

    if (eventStart < now && mine.isEmpty()) return

    Card(
        modifier = modifier.fillMaxWidth().cozyEntrance(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.NotificationsActive, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Připomenout", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                presets.forEach { preset ->
                    val existing = mine.firstOrNull { it.triggerAt == preset.triggerAt }
                    FilterChip(
                        selected = existing != null,
                        onClick = {
                            if (existing != null) EventReminderManager.remove(context, existing.id) else add(preset.triggerAt)
                        },
                        label = { Text(preset.label) }
                    )
                }
                AssistChip(
                    onClick = { showDatePicker = true },
                    label = { Text("Vlastní čas") },
                    leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)) }
                )
            }

            val custom = mine.filter { r -> presets.none { it.triggerAt == r.triggerAt } }
            if (custom.isNotEmpty()) {
                custom.forEach { r ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            reminderFormat.format(r.triggerAt).replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { EventReminderManager.remove(context, r.id) }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Smazat připomínku")
                        }
                    }
                }
            }
            if (mine.isEmpty()) {
                Text(
                    "Pošleme ti oznámení v čase, který si vybereš.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showDatePicker) {
        // The picker works in UTC midnight; preselect the day before the event (or today).
        val initial = maxOf(now, eventStart - 24 * 3600_000L)
        val initialUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            val local = Calendar.getInstance().apply { timeInMillis = initial }
            clear()
            set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
        val dateState = rememberDatePickerState(initialSelectedDateMillis = initialUtc)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickedDateUtc = dateState.selectedDateMillis
                    showDatePicker = false
                }) { Text("Dál") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Zrušit") } }
        ) { DatePicker(state = dateState) }
    }

    pickedDateUtc?.let { utc ->
        val timeState = rememberTimePickerState(initialHour = 18, initialMinute = 0, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickedDateUtc = null },
            title = { Text("V kolik?") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    val day = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utc }
                    val trigger = Calendar.getInstance().apply {
                        clear()
                        set(day.get(Calendar.YEAR), day.get(Calendar.MONTH), day.get(Calendar.DAY_OF_MONTH), timeState.hour, timeState.minute)
                    }.timeInMillis
                    add(trigger)
                    pickedDateUtc = null
                }) { Text("Nastavit") }
            },
            dismissButton = { TextButton(onClick = { pickedDateUtc = null }) { Text("Zrušit") } }
        )
    }
}
