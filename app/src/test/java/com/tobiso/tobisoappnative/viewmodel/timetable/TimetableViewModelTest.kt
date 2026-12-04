package com.tobiso.tobisoappnative.viewmodel.timetable

import com.tobiso.tobisoappnative.model.ClassGroup
import com.tobiso.tobisoappnative.model.MyClass
import com.tobiso.tobisoappnative.model.SchoolClass
import com.tobiso.tobisoappnative.model.TimetableDay
import com.tobiso.tobisoappnative.model.TimetableLesson
import com.tobiso.tobisoappnative.model.TimetableWeekData
import com.tobiso.tobisoappnative.model.TimetableWeekKind
import com.tobiso.tobisoappnative.repository.ClassesRepository
import com.tobiso.tobisoappnative.repository.Timetable
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class TimetableViewModelTest {

    private class MemoryStore : TimetableGroupStore {
        val saved = mutableMapOf<String, Set<String>>()
        val pending = mutableSetOf<String>()
        override fun load(bakalariCode: String) = saved[bakalariCode]
        override fun save(bakalariCode: String, groups: Set<String>) { saved[bakalariCode] = groups }
        override fun isPending(bakalariCode: String) = bakalariCode in pending
        override fun setPending(bakalariCode: String, pending: Boolean) {
            if (pending) this.pending += bakalariCode else this.pending -= bakalariCode
        }
    }

    private val repo = mockk<ClassesRepository>()
    private val store = MemoryStore()

    private val week = TimetableWeekData(
        "3B", days = listOf(
            TimetableDay(
                "2026-12-07T00:00:00", lessons = listOf(
                    TimetableLesson("2026-12-07T08:00:00", subjectAbbrev = "ANJ", group = "1"),
                    TimetableLesson("2026-12-07T08:00:00", subjectAbbrev = "NEJ", group = "2")
                )
            )
        )
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        coEvery { repo.getClasses() } returns Result.success(
            listOf(SchoolClass(1, "1.A"), SchoolClass(2, "2.B", bakalariClass = "2B"), SchoolClass(3, "3.B", bakalariClass = "3B"))
        )
        coEvery { repo.getTimetable(any(), any()) } returns Result.success(Timetable(week))
    }

    @After
    fun tearDown() = Dispatchers.setMain(Dispatchers.Default)

    @Test
    fun `opens on the student's own linked class and guesses their group`() = runTest {
        coEvery { repo.getMyClass() } returns Result.success(MyClass(3, "3.B", "Approved", groups = listOf(ClassGroup(9, "Skupina 2"))))
        val vm = TimetableViewModel(repo, store)
        vm.onIntent(TimetableIntent.Open)

        val s = vm.uiState.value
        assertEquals(listOf(2, 3), s.classes!!.map { it.id })   // only classes linked to Bakaláři
        assertEquals(3, s.classId)
        assertEquals(setOf("2"), s.myGroups)
        coVerify { repo.getTimetable(3, TimetableWeekKind.Actual) }
    }

    @Test
    fun `a saved group choice wins and picking saves it`() = runTest {
        coEvery { repo.getMyClass() } returns Result.success(null)
        store.saved["2B"] = setOf("1")
        val vm = TimetableViewModel(repo, store)
        vm.onIntent(TimetableIntent.Open)
        assertEquals(2, vm.uiState.value.classId)
        assertEquals(setOf("1"), vm.uiState.value.myGroups)

        vm.onIntent(TimetableIntent.PickGroup(vm.uiState.value.families.single(), "2"))
        assertEquals(setOf("2"), store.saved["2B"])
    }

    @Test
    fun `switching week reloads and an error is shown`() = runTest {
        coEvery { repo.getMyClass() } returns Result.success(null)
        coEvery { repo.getTimetable(any(), TimetableWeekKind.Next) } returns Result.failure(Exception("Rozvrh se nepodařilo načíst z Bakalářů."))
        val vm = TimetableViewModel(repo, store)
        vm.onIntent(TimetableIntent.Open)
        vm.onIntent(TimetableIntent.SelectWeek(TimetableWeekKind.Next))
        assertEquals("Rozvrh se nepodařilo načíst z Bakalářů.", vm.uiState.value.error)
        assertNull(vm.uiState.value.data)
    }

    @Test
    fun `own class uses the groups saved on the account and saves picks there`() = runTest {
        val mine = MyClass(3, "3.B", "Approved", groups = listOf(ClassGroup(9, "Skupina 2")), timetableGroups = "1")
        coEvery { repo.getMyClass() } returns Result.success(mine)
        coEvery { repo.setTimetableGroups(listOf("2")) } returns Result.success(mine.copy(timetableGroups = "2"))
        store.saved["3B"] = setOf("2")   // an older choice on this device loses to the account
        val vm = TimetableViewModel(repo, store)
        vm.onIntent(TimetableIntent.Open)
        assertEquals(setOf("1"), vm.uiState.value.myGroups)

        vm.onIntent(TimetableIntent.PickGroup(vm.uiState.value.families.single(), "2"))
        coVerify { repo.setTimetableGroups(listOf("2")) }
        assertEquals(emptySet<String>(), store.pending)
    }

    @Test
    fun `an unsent choice stays local and is sent with the next online load`() = runTest {
        val mine = MyClass(3, "3.B", "Approved", timetableGroups = "1")
        coEvery { repo.getMyClass() } returns Result.success(mine)
        coEvery { repo.setTimetableGroups(any()) } returns Result.failure(Exception("offline"))
        val vm = TimetableViewModel(repo, store)
        vm.onIntent(TimetableIntent.Open)
        vm.onIntent(TimetableIntent.PickGroup(vm.uiState.value.families.single(), "2"))
        assertEquals(setOf("3B"), store.pending)

        coEvery { repo.setTimetableGroups(listOf("2")) } returns Result.success(mine.copy(timetableGroups = "2"))
        val again = TimetableViewModel(repo, store)
        again.onIntent(TimetableIntent.Open)
        assertEquals(setOf("2"), again.uiState.value.myGroups)
        coVerify { repo.setTimetableGroups(listOf("2")) }
        assertEquals(emptySet<String>(), store.pending)
    }

    @Test
    fun `permanent timetable is requested with its own week kind`() = runTest {
        coEvery { repo.getMyClass() } returns Result.success(null)
        val vm = TimetableViewModel(repo, store)
        vm.onIntent(TimetableIntent.Open)
        vm.onIntent(TimetableIntent.SelectWeek(TimetableWeekKind.Permanent))
        coVerify { repo.getTimetable(2, TimetableWeekKind.Permanent) }
    }
}
