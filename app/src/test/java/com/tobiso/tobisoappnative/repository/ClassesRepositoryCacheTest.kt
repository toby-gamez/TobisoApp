package com.tobiso.tobisoappnative.repository

import com.tobiso.tobisoappnative.model.ApiService
import com.tobiso.tobisoappnative.model.AuthSession
import com.tobiso.tobisoappnative.model.AuthUser
import com.tobiso.tobisoappnative.model.DutyWeek
import com.tobiso.tobisoappnative.model.OfflineDataManager
import com.tobiso.tobisoappnative.model.TimetableWeekData
import com.tobiso.tobisoappnative.model.TimetableWeekKind
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class ClassesRepositoryCacheTest {

    private val api = mockk<ApiService>()
    private val offline = mockk<OfflineDataManager>(relaxed = true)
    private val repo = ClassesRepositoryImpl(api, offline)
    private val weeks = listOf(DutyWeek(1, "2026-12-07", swapped = true))
    private val owner get() = AuthSession.ownerKey

    @Before
    fun setUp() = AuthSession.signIn("jwt", AuthUser("Jana"))

    @After
    fun tearDown() = AuthSession.signOut()

    @Test
    fun `duty weeks are saved when online`() = runBlocking {
        coEvery { api.getDutyWeeks() } returns Response.success(weeks)
        assertEquals(weeks, repo.getDutyWeeks().getOrThrow())
        coVerify { offline.putJson(owner, "duty/weeks", weeks, any()) }
    }

    @Test
    fun `duty weeks come from the cache when offline`() = runBlocking {
        coEvery { api.getDutyWeeks() } throws IOException("offline")
        coEvery { offline.getJson<List<DutyWeek>>(owner, "duty/weeks", any()) } returns OfflineDataManager.Cached(weeks, 5L)
        assertTrue(repo.getDutyWeeks().getOrThrow().single().swapped)
    }

    @Test
    fun `a server error is not hidden by the cache`() = runBlocking {
        coEvery { api.getDutyWeeks() } throws HttpException(Response.error<Any>(500, "".toResponseBody()))
        assertTrue(repo.getDutyWeeks().isFailure)
        coVerify(exactly = 0) { offline.getJson<Any>(any(), any(), any()) }
    }

    @Test
    fun `timetable offline returns the saved week with its time`() = runBlocking {
        val data = TimetableWeekData("3B")
        coEvery { api.getTimetable(7, "next") } throws IOException("offline")
        coEvery { offline.getJson<TimetableWeekData>(owner, "timetable/7/next", any()) } returns OfflineDataManager.Cached(data, 1234L)
        val t = repo.getTimetable(7, TimetableWeekKind.Next).getOrThrow()
        assertEquals("3B", t.data.classCode)
        assertEquals(1234L, t.savedAt)
    }

    @Test
    fun `timetable online is saved and has no saved time`() = runBlocking {
        val data = TimetableWeekData("3B")
        coEvery { api.getTimetable(7, "actual") } returns data
        val t = repo.getTimetable(7, TimetableWeekKind.Actual).getOrThrow()
        assertNull(t.savedAt)
        coVerify { offline.putJson(owner, "timetable/7/actual", data, any()) }
    }

    @Test
    fun `unlinked class gives a readable message`() = runBlocking {
        coEvery { api.getTimetable(7, "actual") } throws HttpException(Response.error<Any>(404, "".toResponseBody()))
        assertEquals("Tahle třída nemá propojený rozvrh.", repo.getTimetable(7, TimetableWeekKind.Actual).exceptionOrNull()?.message)
    }
}
