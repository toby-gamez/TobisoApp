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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import com.tobiso.tobisoappnative.model.Event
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

@Composable
fun EventDetailContent(event: Event, navController: NavHostController? = null) {
    val scrollState = rememberScrollState()
    val dateFormat = SimpleDateFormat("EEEE, d. MMMM yyyy", Locale("cs", "CZ"))
    val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    val dateTimeFormat = SimpleDateFormat("d. MMMM yyyy 'v' HH:mm", Locale("cs", "CZ"))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hlavní karta s názvem a časem
        Card(
            modifier = Modifier.fillMaxWidth().cozyEntrance(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.Top
                ) {
                    // Barevný indikátor
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .background(
                                color = try {
                                    Color(android.graphics.Color.parseColor(event.getColorSafe()))
                                } catch (e: Exception) {
                                    MaterialTheme.colorScheme.primary
                                },
                                shape = CircleShape
                            )
                            .padding(top = 2.dp)
                    )
                    
                    Spacer(modifier = Modifier.width(12.dp))
                    
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = event.getTitleSafe(),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        // Datum a čas
                        if (event.isEffectivelyAllDay()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.CalendarToday,
                                    contentDescription = "Datum",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Celý den - ${dateFormat.format(event.getStartDateSafe())}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.Schedule,
                                    contentDescription = "Čas",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Od: ${dateTimeFormat.format(event.getStartDateSafe())}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Do: ${dateTimeFormat.format(event.getEndDateSafe())}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        com.tobiso.tobisoappnative.components.EventReminderSection(event = event)

        // Popis události
        if (!event.description.isNullOrBlank()) {
            Card(
                modifier = Modifier.fillMaxWidth().cozyEntrance(),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Description,
                            contentDescription = "Popis",
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Popis",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Text(
                        text = event.description,
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = MaterialTheme.typography.bodyMedium.lineHeight
                    )
                }
            }
        }

        // Místo události
        if (!event.location.isNullOrBlank()) {
            Card(
                modifier = Modifier.fillMaxWidth().cozyEntrance(),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.LocationOn,
                            contentDescription = "Místo",
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Místo",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Text(
                        text = event.location,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        // Opakování události
        if (event.isRecurringSafe() && !event.recurrencePattern.isNullOrBlank()) {
            Card(
                modifier = Modifier.fillMaxWidth().cozyEntrance(),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Repeat,
                            contentDescription = "Opakování",
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Opakování",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Text(
                        text = "Opakuje se ${event.getRecurrencePatternCzech()}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    
                    if (event.recurrenceEndDate != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Do: ${dateFormat.format(event.recurrenceEndDate)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Kdo událost vidí / kdo ji přidal
        eventMetaLine(event)?.let { meta ->
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(meta, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        // Témata (články / kategorie, na které se událost vztahuje)
        if (event.themes.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Témata", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

        // Další informace
        Card(
            modifier = Modifier.fillMaxWidth().cozyEntrance(),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Info,
                        contentDescription = "Další informace",
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Další informace",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Typ události:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (event.isEffectivelyAllDay()) "Celodenní" else "Časově vymezená",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Zdroj:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (event.isLocalSafe()) Icons.Rounded.Smartphone else Icons.Rounded.Cloud,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (event.isLocalSafe()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (event.isLocalSafe()) "Místní událost" else "Vzdálená událost",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = if (event.isLocalSafe()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
