package com.tobiso.tobisoappnative.viewmodel.timetable

import com.tobiso.tobisoappnative.base.UiEffect
import com.tobiso.tobisoappnative.base.UiIntent
import com.tobiso.tobisoappnative.base.UiState
import com.tobiso.tobisoappnative.model.SchoolClass
import com.tobiso.tobisoappnative.model.TimetableGroups
import com.tobiso.tobisoappnative.model.TimetableLesson
import com.tobiso.tobisoappnative.model.TimetableWeekData
import com.tobiso.tobisoappnative.model.TimetableWeekKind

data class TimetableState(
    /** Classes linked to Bakaláři; null until first loaded. */
    val classes: List<SchoolClass>? = null,
    val classId: Int = 0,
    val week: TimetableWeekKind = TimetableWeekKind.Actual,
    val data: TimetableWeekData? = null,
    /** Set when [data] comes from the offline cache: when it was saved. */
    val savedAt: Long? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val families: List<TimetableGroups.Family> = emptyList(),
    val myGroups: Set<String> = emptySet(),
    val selected: TimetableLesson? = null
) : UiState

sealed interface TimetableIntent : UiIntent {
    /** The "Rozvrh" view opened; loads classes and the week once. */
    object Open : TimetableIntent
    data class SelectClass(val classId: Int) : TimetableIntent
    data class SelectWeek(val week: TimetableWeekKind) : TimetableIntent
    data class PickGroup(val family: TimetableGroups.Family, val code: String) : TimetableIntent
    data class SelectLesson(val lesson: TimetableLesson?) : TimetableIntent
    object Retry : TimetableIntent
}

sealed interface TimetableEffect : UiEffect
