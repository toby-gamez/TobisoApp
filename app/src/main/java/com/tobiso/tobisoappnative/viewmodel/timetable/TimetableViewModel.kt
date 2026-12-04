package com.tobiso.tobisoappnative.viewmodel.timetable

import android.app.Application
import android.content.Context
import androidx.lifecycle.viewModelScope
import com.tobiso.tobisoappnative.base.BaseViewModel
import com.tobiso.tobisoappnative.model.ClassMembershipStatus
import com.tobiso.tobisoappnative.model.TimetableGroups
import com.tobiso.tobisoappnative.model.TimetableWeekData
import com.tobiso.tobisoappnative.model.TimetableWeekKind
import com.tobiso.tobisoappnative.repository.ClassesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Stores the student's group choice per Bakaláři class (the web keeps it in localStorage the same way). */
interface TimetableGroupStore {
    fun load(bakalariCode: String): Set<String>?
    fun save(bakalariCode: String, groups: Set<String>)
    /** True while a choice for the student's own class still has to be sent to the account (failed offline). */
    fun isPending(bakalariCode: String): Boolean = false
    fun setPending(bakalariCode: String, pending: Boolean) {}
}

class PrefsTimetableGroupStore(context: Context) : TimetableGroupStore {
    private val prefs = context.getSharedPreferences("timetable_groups", Context.MODE_PRIVATE)
    override fun load(bakalariCode: String): Set<String>? =
        prefs.getString(bakalariCode, null)?.split(',')?.filter { it.isNotEmpty() }?.toSet()
    override fun save(bakalariCode: String, groups: Set<String>) {
        prefs.edit().putString(bakalariCode, groups.joinToString(",")).apply()
    }
    override fun isPending(bakalariCode: String) = prefs.getBoolean("pending:$bakalariCode", false)
    override fun setPending(bakalariCode: String, pending: Boolean) {
        prefs.edit().putBoolean("pending:$bakalariCode", pending).apply()
    }
}

/** The calendar's "Rozvrh" view: a class's week from Bakaláři, cached offline by the repository. */
@HiltViewModel
class TimetableViewModel(
    private val repo: ClassesRepository,
    private val groupStore: TimetableGroupStore
) : BaseViewModel<TimetableState, TimetableIntent, TimetableEffect>(TimetableState()) {

    @Inject
    constructor(application: Application, repo: ClassesRepository) : this(repo, PrefsTimetableGroupStore(application))

    private var myClassGroups: List<String> = emptyList()
    private var myClassId: Int? = null
    /** Timetable groups saved on the student's membership ("1,D2"; "" = none chosen; null = never chosen). */
    private var accountGroups: String? = null
    private var loadJob: Job? = null

    override fun onIntent(intent: TimetableIntent) {
        when (intent) {
            TimetableIntent.Open -> open()
            is TimetableIntent.SelectClass -> selectClass(intent.classId)
            is TimetableIntent.SelectWeek -> selectWeek(intent.week)
            is TimetableIntent.PickGroup -> pickGroup(intent.family, intent.code)
            is TimetableIntent.SelectLesson -> setState { copy(selected = if (selected == intent.lesson) null else intent.lesson) }
            TimetableIntent.Retry -> if (currentState.classes == null) open() else load()
        }
    }

    private fun open() {
        if (currentState.classes != null || currentState.loading) return
        viewModelScope.launch {
            setState { copy(loading = true, error = null) }
            val mine = repo.getMyClass().getOrNull()
            if (mine?.membershipStatus == ClassMembershipStatus.Approved) {
                myClassId = mine.classId
                myClassGroups = mine.groups.map { it.name }
            }
            if (mine != null) {
                if (myClassId == null) myClassId = mine.classId
                accountGroups = mine.timetableGroups
            }
            val classes = repo.getClasses().getOrElse {
                setState { copy(loading = false, error = it.message ?: "Třídy se nepodařilo načíst.") }
                return@launch
            }.filter { !it.bakalariClass.isNullOrBlank() }
            // Prefer the student's own class, otherwise the first one.
            val id = classes.firstOrNull { it.id == myClassId }?.id ?: classes.firstOrNull()?.id ?: 0
            setState { copy(classes = classes, classId = id, loading = false) }
            load()
        }
    }

    private fun selectClass(id: Int) {
        if (id == currentState.classId) return
        setState { copy(classId = id) }
        load()
    }

    private fun selectWeek(week: TimetableWeekKind) {
        if (week == currentState.week) return
        setState { copy(week = week) }
        load()
    }

    private val isOwnClass: Boolean get() = myClassId != null && currentState.classId == myClassId

    private fun pickGroup(family: TimetableGroups.Family, code: String) {
        val mine = TimetableGroups.pick(currentState.myGroups, family, code)
        setState { copy(myGroups = mine, selected = null) }
        val bakalari = bakalariCode() ?: return
        groupStore.save(bakalari, mine)
        // Own class: saved on the membership like the web, so it follows the student to every device.
        if (isOwnClass) syncGroups(bakalari, mine)
    }

    private fun syncGroups(bakalari: String, groups: Set<String>) {
        groupStore.setPending(bakalari, true)
        viewModelScope.launch {
            repo.setTimetableGroups(groups.sorted()).onSuccess {
                accountGroups = it.timetableGroups
                groupStore.setPending(bakalari, false)
            }
        }
    }

    private fun bakalariCode(): String? =
        currentState.let { s -> s.classes?.firstOrNull { it.id == s.classId }?.bakalariClass }

    private fun load() {
        val s = currentState
        if (s.classId == 0) {
            setState { copy(data = null, savedAt = null, selected = null) }
            return
        }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            setState { copy(loading = true, error = null, selected = null) }
            repo.getTimetable(s.classId, s.week)
                .onSuccess { t -> applyData(t.data, t.savedAt) }
                .onFailure { e ->
                    setState { copy(loading = false, data = null, savedAt = null, error = e.message ?: "Rozvrh se nepodařilo načíst.") }
                }
        }
    }

    private fun applyData(data: TimetableWeekData, savedAt: Long?) {
        val families = TimetableGroups.families(data)
        val bakalari = bakalariCode()
        // Own class: the choice saved on the account (unless a newer local one is still waiting to be sent).
        // Another class: the choice saved on this device. Nothing saved: a guess from the Tobiso groups.
        val pending = bakalari != null && isOwnClass && groupStore.isPending(bakalari)
        val fromAccount = if (isOwnClass && !pending) TimetableGroups.parseCodes(accountGroups) else null
        val mine = fromAccount
            ?: bakalari?.let { groupStore.load(it) }
            ?: if (isOwnClass) TimetableGroups.guess(families, myClassGroups) else emptySet()
        setState { copy(loading = false, data = data, savedAt = savedAt, families = families, myGroups = mine) }
        if (pending && savedAt == null) syncGroups(bakalari!!, mine)
    }
}
