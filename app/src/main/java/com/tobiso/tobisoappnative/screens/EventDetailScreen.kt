package com.tobiso.tobisoappnative.screens

import com.tobiso.tobisoappnative.components.cozyEntrance

import com.tobiso.tobisoappnative.components.IconButton

import com.tobiso.tobisoappnative.components.TextButton
import com.tobiso.tobisoappnative.components.Card
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import timber.log.Timber

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import com.tobiso.tobisoappnative.model.Event
import com.tobiso.tobisoappnative.model.EventScope
import com.tobiso.tobisoappnative.components.EventReminderSection
import com.tobiso.tobisoappnative.viewmodel.CalendarViewModel
import com.tobiso.tobisoappnative.viewmodel.CalendarIntent
import com.tobiso.tobisoappnative.viewmodel.CalendarEffect
import com.tobiso.tobisoappnative.components.AddEditEventDialog
import com.tobiso.tobisoappnative.components.StudentEventDialog
import com.tobiso.tobisoappnative.navigation.CategoryListRoute
import com.tobiso.tobisoappnative.navigation.PostDetailRoute
import java.text.SimpleDateFormat
import java.util.*
import com.tobiso.tobisoappnative.components.MultiplierIndicator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventDetailScreen(
    eventId: Int,
    navController: NavHostController,
    viewModel: CalendarViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val event = state.detailEvent
    val isLoading = state.detailEventLoading
    val context = androidx.compose.ui.platform.LocalContext.current
    val user by com.tobiso.tobisoappnative.model.AuthSession.user.collectAsStateWithLifecycle()
    val myUserId = if (user != null) com.tobiso.tobisoappnative.model.AuthSession.userId else null
    var error by remember { mutableStateOf<String?>(null) }
    var hasLoadingStarted by remember { mutableStateOf(false) }

    // Stavy pro editaci a mazání
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }

    LaunchedEffect(eventId) {
        viewModel.onIntent(CalendarIntent.LoadEventDetail(eventId))
        viewModel.onIntent(CalendarIntent.RefreshMyClass)
    }

    LaunchedEffect(isLoading) {
        if (isLoading) hasLoadingStarted = true
    }

    // Zpracování one-shot efektů z CalendarViewModel
    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is CalendarEffect.EventDeleted -> {
                    isDeleting = false
                    if (effect.success && effect.eventId == eventId) {
                        navController.popBackStack()
                    }
                }
                is CalendarEffect.EventUpdated -> {
                    if (effect.success) {
                        showEditDialog = false
                        // state.detailEvent is already updated by the ViewModel
                    }
                }
                is CalendarEffect.EventAdded -> { /* not triggered from here */ }
                is CalendarEffect.Message -> android.widget.Toast.makeText(context, effect.text, android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    // Show error only after a real load attempt has completed without finding an event
    if (hasLoadingStarted && !isLoading && event == null && error == null) {
        error = "Nepodařilo se načíst detail události"
    }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        TopAppBar(
            title = { Text("Detail události", style = com.tobiso.tobisoappnative.ui.theme.SecondaryTopBarTitle) },
            navigationIcon = {
                IconButton(onClick = { 
                    // Jednoduchá navigace zpět na předchozí obrazovku
                    navController.popBackStack()
                }) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Zpět")
                }
            },
            actions = {
                // Zobrazení aktivního multiplikátoru
                MultiplierIndicator()
                
                // Tlačítka pro editaci a mazání pouze u místních eventů
                event?.let { currentEvent ->
                    if (currentEvent.isLocalSafe() || (myUserId != null && currentEvent.createdByUserId == myUserId)) {
                        // Tlačítko pro editaci
                        IconButton(
                            onClick = { showEditDialog = true }
                        ) {
                            Icon(
                                    Icons.Rounded.Edit,
                                    contentDescription = "Upravit událost",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            
                            // Tlačítko pro mazání
                            IconButton(
                                onClick = { 
                                    Timber.d("Delete button clicked, showing dialog")
                                    showDeleteDialog = true 
                                }
                            ) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Smazat událost",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            )

        Box(modifier = Modifier.fillMaxSize()) {
            when {
                isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                error != null -> {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Text(
                            text = error ?: "",
                            modifier = Modifier.padding(16.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
                event != null -> {
                    EventDetailContent(event = event, navController = navController)
                }
            }
        }
    }
    
    // Dialog pro editaci události
    event?.let { currentEvent ->
        if (!currentEvent.isLocalSafe() && myUserId != null && currentEvent.createdByUserId == myUserId) {
            StudentEventDialog(
                isVisible = showEditDialog,
                myClass = state.myClass,
                onDismiss = { showEditDialog = false },
                onSave = { request -> viewModel.onIntent(CalendarIntent.SaveStudentEvent(request, currentEvent.id)) },
                initialEvent = currentEvent
            )
        } else if (currentEvent.isLocalSafe()) {
            AddEditEventDialog(
                isVisible = showEditDialog,
                onDismiss = { showEditDialog = false },
                onSave = { updatedEvent ->
                    viewModel.onIntent(CalendarIntent.UpdateLocalEvent(updatedEvent))
                },
                initialEvent = currentEvent
            )
        }
    }
    
    // Dialog pro potvrzení smazání
    if (showDeleteDialog) {
        Timber.d("Showing delete dialog")
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Smazat událost") },
            text = { Text("Opravdu chcete smazat tuto událost? Tato akce je nevratná.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        isDeleting = true
                        viewModel.onIntent(
                            if (event?.isLocalSafe() == false) CalendarIntent.DeleteStudentEvent(eventId)
                            else CalendarIntent.DeleteLocalEvent(eventId)
                        )
                    },
                    enabled = !isDeleting
                ) {
                    if (isDeleting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Smazat")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteDialog = false },
                    enabled = !isDeleting
                ) {
                    Text("Zrušit")
                }
            }
        )
    }
}

private fun Event.isEffectivelyAllDay(): Boolean {
    if (isAllDaySafe()) return true
    val cal = Calendar.getInstance()
    cal.time = getStartDateSafe()
    val startHour = cal.get(Calendar.HOUR_OF_DAY)
    val startMin = cal.get(Calendar.MINUTE)
    cal.time = getEndDateSafe()
    val endHour = cal.get(Calendar.HOUR_OF_DAY)
    val endMin = cal.get(Calendar.MINUTE)
    return startHour == 0 && startMin == 0 && endHour == 23 && endMin == 59
}


private val czech: Locale = Locale.forLanguageTag("cs-CZ")

private fun isSameDay(a: Date, b: Date): Boolean {
    val ca = Calendar.getInstance().apply { time = a }
    val cb = Calendar.getInstance().apply { time = b }
    return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) && ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
}

/**
 * The two lines of the "when" block in the event header: the date (or date range) and the time.
 * Same-day timed events read "Pondělí 7. prosince 2026" / "8:00 – 9:30" instead of repeating the date.
 */
internal fun formatEventWhen(start: Date, end: Date, allDay: Boolean): Pair<String, String> {
    val day = SimpleDateFormat("EEEE d. MMMM yyyy", czech)
    val dayNoYear = SimpleDateFormat("d. MMMM", czech)
    val dayWithYear = SimpleDateFormat("d. MMMM yyyy", czech)
    val clock = SimpleDateFormat("H:mm", czech)
    val sameYear = Calendar.getInstance().apply { time = start }.get(Calendar.YEAR) ==
        Calendar.getInstance().apply { time = end }.get(Calendar.YEAR)

    fun range(): String =
        "${(if (sameYear) dayNoYear else dayWithYear).format(start)} – ${dayWithYear.format(end)}"

    return when {
        allDay && isSameDay(start, end) -> day.format(start).replaceFirstChar { it.uppercase() } to "Celý den"
        allDay -> range() to "Celodenní"
        isSameDay(start, end) -> day.format(start).replaceFirstChar { it.uppercase() } to
            if (start == end) clock.format(start) else "${clock.format(start)} – ${clock.format(end)}"
        else -> range() to "od ${clock.format(start)} do ${clock.format(end)}"
    }
}

private fun Event.scopeText(): String? = when (eventScope) {
    EventScope.Global -> "Všichni"
    EventScope.Class -> className ?: "Třída"
    EventScope.Group -> listOfNotNull(className, groupName).joinToString(" · ").ifBlank { "Skupina" }
    EventScope.Personal -> "Jen ty"
    null -> null
}

@Composable
fun EventDetailContent(event: Event, navController: NavHostController? = null) {
    val fallback = MaterialTheme.colorScheme.primary
    val accent = remember(event.getColorSafe(), fallback) {
        runCatching { Color(android.graphics.Color.parseColor(event.getColorSafe())) }.getOrDefault(fallback)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        EventHeaderCard(event, accent)
        if (event.themes.isNotEmpty()) EventThemesCard(event, navController)
        EventReminderSection(event = event)
        EventDetailsCard(event)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EventHeaderCard(event: Event, accent: Color) {
    val surface = MaterialTheme.colorScheme.surfaceContainer
    Card(
        modifier = Modifier.fillMaxWidth().cozyEntrance(),
        colors = CardDefaults.cardColors(containerColor = lerp(surface, accent, 0.14f))
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val scope = event.scopeText()
            if (event.eventType != null || event.isInBakalari || event.isLocalSafe() || scope != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    event.eventType?.let { EventTag(it.label, dotColor = accent) }
                    if (event.isInBakalari) EventTag("V Bakalářích")
                    scope?.let { EventTag(it, icon = Icons.Rounded.Groups) }
                    if (event.isLocalSafe()) EventTag("Jen v telefonu", icon = Icons.Rounded.Smartphone)
                }
            }

            Text(
                text = event.getTitleSafe(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            val allDay = event.isEffectivelyAllDay()
            val (dateLine, timeLine) = formatEventWhen(event.getStartDateSafe(), event.getEndDateSafe(), allDay)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconTile(if (allDay) Icons.Rounded.CalendarToday else Icons.Rounded.Schedule, accent)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(dateLine, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        timeLine,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            event.description?.takeIf { it.isNotBlank() }?.let {
                Text(it.trim(), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun EventTag(text: String, dotColor: Color? = null, icon: ImageVector? = null) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (dotColor != null) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(dotColor))
                Spacer(Modifier.width(6.dp))
            }
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun IconTile(icon: ImageVector, accent: Color) {
    Box(
        Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun SectionTitle(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

private class DetailRow(val icon: ImageVector, val label: String, val value: String, val extra: String? = null)

@Composable
private fun EventDetailsCard(event: Event) {
    val rows = buildList {
        event.location?.takeIf { it.isNotBlank() }?.let { add(DetailRow(Icons.Rounded.LocationOn, "Místo", it.trim())) }
        if (event.isRecurringSafe() && !event.recurrencePattern.isNullOrBlank()) {
            add(
                DetailRow(
                    Icons.Rounded.Repeat, "Opakování", "Opakuje se ${event.getRecurrencePatternCzech()}",
                    event.recurrenceEndDate?.let { "do ${SimpleDateFormat("d. MMMM yyyy", czech).format(it)}" }
                )
            )
        }
        event.createdByName?.takeIf { it.isNotBlank() }?.let { add(DetailRow(Icons.Rounded.Person, "Přidal(a)", it)) }
        add(
            if (event.isLocalSafe()) DetailRow(Icons.Rounded.Smartphone, "Zdroj", "Místní událost", "uložená jen v tomto telefonu")
            else DetailRow(Icons.Rounded.Cloud, "Zdroj", "Sdílený kalendář")
        )
    }

    Card(modifier = Modifier.fillMaxWidth().cozyEntrance()) {
        Column(Modifier.padding(20.dp)) {
            SectionTitle(Icons.Rounded.Info, "Podrobnosti")
            Spacer(Modifier.height(8.dp))
            rows.forEachIndexed { i, row ->
                if (i > 0) HorizontalDivider(Modifier.padding(start = 32.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.Top) {
                    Icon(
                        row.icon, contentDescription = null,
                        modifier = Modifier.size(20.dp).padding(top = 1.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(row.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(2.dp))
                        Text(row.value, style = MaterialTheme.typography.bodyLarge)
                        row.extra?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EventThemesCard(event: Event, navController: NavHostController?) {
    Card(modifier = Modifier.fillMaxWidth().cozyEntrance()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle(Icons.Rounded.MenuBook, "Témata")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                event.themes.forEach { theme ->
                    AssistChip(
                        onClick = {
                            when {
                                theme.postId != null -> navController?.navigate(PostDetailRoute(postId = theme.postId))
                                theme.categoryId != null -> navController?.navigate(CategoryListRoute(categoryName = theme.name))
                            }
                        },
                        label = { Text(theme.name.ifBlank { "Téma" }) },
                        leadingIcon = {
                            Icon(
                                if (theme.postId != null) Icons.Rounded.Article else Icons.Rounded.Folder,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }
            }
        }
    }
}
