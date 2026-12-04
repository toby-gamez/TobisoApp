package com.tobiso.tobisoappnative.screens

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tobiso.tobisoappnative.components.GroupedList
import com.tobiso.tobisoappnative.components.GroupedListDivider
import com.tobiso.tobisoappnative.components.GroupedListRow
import com.tobiso.tobisoappnative.components.IconButton
import com.tobiso.tobisoappnative.components.SectionLabel
import com.tobiso.tobisoappnative.components.TextButton
import com.tobiso.tobisoappnative.navigation.EventDetailRoute
import com.tobiso.tobisoappnative.notifications.NotificationKind
import com.tobiso.tobisoappnative.viewmodel.notifications.NotificationSettingsIntent
import com.tobiso.tobisoappnative.viewmodel.notifications.NotificationSettingsViewModel
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationSettingsScreen(
    navController: NavController,
    viewModel: NotificationSettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var editingTime by remember { mutableStateOf<NotificationKind?>(null) }
    val reminderFormat = remember { SimpleDateFormat("EEEE d. M. 'v' H:mm", Locale.forLanguageTag("cs")) }

    LifecycleResumeEffect(Unit) {
        viewModel.onIntent(NotificationSettingsIntent.Refresh)
        onPauseOrDispose { }
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Oznámení", style = com.tobiso.tobisoappnative.ui.theme.SecondaryTopBarTitle) },
            navigationIcon = {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Zpět")
                }
            }
        )
        val settings = state.settings ?: return@Column
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            if (!state.systemAllowed) {
                item {
                    GroupedList(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        GroupedListRow(
                            title = "Oznámení jsou v systému vypnutá",
                            subtitle = "Nic z níže uvedeného ti nepřijde. Klepni a povol je.",
                            leading = { Icon(Icons.Rounded.NotificationsOff, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                } else {
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${context.packageName}"))
                                }
                                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        )
                    }
                }
            }

            item { SectionLabel("Kalendář") }
            item {
                GroupedList(Modifier.padding(horizontal = 16.dp)) {
                    KindRows(NotificationKind.TODAY_EVENTS, settings[NotificationKind.TODAY_EVENTS], viewModel::onIntent) { editingTime = it }
                    GroupedListDivider()
                    KindRows(NotificationKind.TOMORROW_EVENTS, settings[NotificationKind.TOMORROW_EVENTS], viewModel::onIntent) { editingTime = it }
                    GroupedListDivider()
                    GroupedListRow(
                        title = "Hlásit i běžné školní dny",
                        subtitle = "„Dnes jdeš do školy“, i když v kalendáři nic není",
                        trailing = {
                            Switch(
                                checked = settings.schoolDayDigest,
                                onCheckedChange = { viewModel.onIntent(NotificationSettingsIntent.SetSchoolDayDigest(it)) }
                            )
                        },
                        onClick = { viewModel.onIntent(NotificationSettingsIntent.SetSchoolDayDigest(!settings.schoolDayDigest)) }
                    )
                }
            }

            item { SectionLabel("Učení a zvířátko") }
            item {
                GroupedList(Modifier.padding(horizontal = 16.dp)) {
                    KindRows(NotificationKind.STUDY, settings[NotificationKind.STUDY], viewModel::onIntent) { editingTime = it }
                    GroupedListDivider()
                    KindRows(NotificationKind.STUDY_CRITICAL, settings[NotificationKind.STUDY_CRITICAL], viewModel::onIntent) { editingTime = it }
                    GroupedListDivider()
                    KindRows(NotificationKind.PET, settings[NotificationKind.PET], viewModel::onIntent) { editingTime = it }
                }
            }

            item { SectionLabel("Nadcházející připomínky") }
            if (state.reminders.isEmpty()) {
                item {
                    Text(
                        "Zatím žádné. Připomínku si nastavíš v detailu události v kalendáři.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            } else {
                item {
                    GroupedList(Modifier.padding(horizontal = 16.dp)) {
                        state.reminders.forEachIndexed { i, r ->
                            if (i > 0) GroupedListDivider()
                            GroupedListRow(
                                title = r.eventTitle,
                                subtitle = reminderFormat.format(r.triggerAt).replaceFirstChar { it.uppercase() },
                                trailing = {
                                    IconButton(onClick = { viewModel.onIntent(NotificationSettingsIntent.DeleteReminder(r.id)) }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Smazat připomínku")
                                    }
                                },
                                onClick = { navController.navigate(EventDetailRoute(r.eventId)) }
                            )
                        }
                    }
                }
            }
        }
    }

    editingTime?.let { kind ->
        val current = state.settings?.get(kind) ?: return@let
        val timeState = rememberTimePickerState(initialHour = current.hour, initialMinute = current.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { editingTime = null },
            title = { Text(kind.title) },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.onIntent(NotificationSettingsIntent.SetTime(kind, timeState.hour, timeState.minute))
                    editingTime = null
                }) { Text("Uložit") }
            },
            dismissButton = { TextButton(onClick = { editingTime = null }) { Text("Zrušit") } }
        )
    }
}

/** One notification: an on/off row, plus a time row while it is on and has a time of day. */
@Composable
private fun KindRows(
    kind: NotificationKind,
    setting: com.tobiso.tobisoappnative.notifications.NotificationSetting,
    onIntent: (NotificationSettingsIntent) -> Unit,
    onEditTime: (NotificationKind) -> Unit
) {
    GroupedListRow(
        title = kind.title,
        subtitle = kind.description,
        trailing = {
            Switch(checked = setting.enabled, onCheckedChange = { onIntent(NotificationSettingsIntent.SetEnabled(kind, it)) })
        },
        onClick = { onIntent(NotificationSettingsIntent.SetEnabled(kind, !setting.enabled)) }
    )
    if (kind.hasTime && setting.enabled) {
        GroupedListRow(
            title = "Čas",
            trailing = {
                Text(
                    "%d:%02d".format(setting.hour, setting.minute),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            },
            onClick = { onEditTime(kind) },
            modifier = Modifier.padding(start = 16.dp)
        )
    }
}
