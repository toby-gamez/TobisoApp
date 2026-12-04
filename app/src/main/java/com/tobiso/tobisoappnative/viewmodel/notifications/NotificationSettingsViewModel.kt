package com.tobiso.tobisoappnative.viewmodel.notifications

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.viewModelScope
import com.tobiso.tobisoappnative.NotificationScheduler
import com.tobiso.tobisoappnative.base.BaseViewModel
import com.tobiso.tobisoappnative.notifications.EventReminderManager
import com.tobiso.tobisoappnative.notifications.NotificationPrefs
import com.tobiso.tobisoappnative.notifications.NotificationSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import javax.inject.Inject

@HiltViewModel
class NotificationSettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context
) : BaseViewModel<NotificationSettingsState, NotificationSettingsIntent, NotificationSettingsEffect>(NotificationSettingsState()) {

    init {
        EventReminderManager.initialize(context)
        EventReminderManager.reminders
            .onEach { list -> setState { copy(reminders = list) } }
            .launchIn(viewModelScope)
        refresh()
    }

    override fun onIntent(intent: NotificationSettingsIntent) {
        when (intent) {
            is NotificationSettingsIntent.SetEnabled -> update { s ->
                s.copy(items = s.items + (intent.kind to s[intent.kind].copy(enabled = intent.enabled)))
            }
            is NotificationSettingsIntent.SetTime -> update { s ->
                s.copy(items = s.items + (intent.kind to s[intent.kind].copy(hour = intent.hour, minute = intent.minute)))
            }
            is NotificationSettingsIntent.SetSchoolDayDigest -> update(reschedule = false) { it.copy(schoolDayDigest = intent.enabled) }
            is NotificationSettingsIntent.DeleteReminder -> EventReminderManager.remove(context, intent.id)
            NotificationSettingsIntent.Refresh -> refresh()
        }
    }

    private fun refresh() {
        setState {
            copy(
                settings = NotificationPrefs.load(context),
                systemAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
            )
        }
    }

    private fun update(reschedule: Boolean = true, change: (NotificationSettings) -> NotificationSettings) {
        val current = currentState.settings ?: NotificationPrefs.load(context)
        val next = change(current)
        if (next == current) return
        NotificationPrefs.save(context, next)
        setState { copy(settings = next) }
        if (reschedule) NotificationScheduler.reschedule(context)
    }
}
