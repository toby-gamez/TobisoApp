package com.tobiso.tobisoappnative.viewmodel.notifications

import com.tobiso.tobisoappnative.base.UiEffect
import com.tobiso.tobisoappnative.base.UiIntent
import com.tobiso.tobisoappnative.base.UiState
import com.tobiso.tobisoappnative.notifications.EventReminder
import com.tobiso.tobisoappnative.notifications.NotificationKind
import com.tobiso.tobisoappnative.notifications.NotificationSettings

data class NotificationSettingsState(
    val settings: NotificationSettings? = null,
    val reminders: List<EventReminder> = emptyList(),
    /** False when the system blocks this app's notifications (permission denied or switched off). */
    val systemAllowed: Boolean = true
) : UiState

sealed interface NotificationSettingsIntent : UiIntent {
    data class SetEnabled(val kind: NotificationKind, val enabled: Boolean) : NotificationSettingsIntent
    data class SetTime(val kind: NotificationKind, val hour: Int, val minute: Int) : NotificationSettingsIntent
    data class SetSchoolDayDigest(val enabled: Boolean) : NotificationSettingsIntent
    data class DeleteReminder(val id: String) : NotificationSettingsIntent
    /** Re-read the system permission, e.g. after returning from system settings. */
    object Refresh : NotificationSettingsIntent
}

sealed interface NotificationSettingsEffect : UiEffect
