package com.tobiso.tobisoappnative.repository

import com.tobiso.tobisoappnative.model.ApiService
import com.tobiso.tobisoappnative.model.DutyOverview
import com.tobiso.tobisoappnative.model.DutyWeek
import com.tobiso.tobisoappnative.model.MyDutyPerson
import com.tobiso.tobisoappnative.model.SetMyDutyPersonRequest
import com.tobiso.tobisoappnative.model.JoinClassRequest
import com.tobiso.tobisoappnative.model.MyClass
import com.tobiso.tobisoappnative.model.SchoolClass
import com.tobiso.tobisoappnative.model.UpdateMyGroupsRequest
import com.tobiso.tobisoappnative.model.AuthSession
import com.tobiso.tobisoappnative.model.OfflineDataManager
import com.tobiso.tobisoappnative.model.TimetableWeekData
import com.tobiso.tobisoappnative.model.TimetableWeekKind
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.nullable
import retrofit2.HttpException
import java.io.IOException

/** User-facing failure of a classes/calendar call; [message] is Czech and safe to show. */
class ApiFailure(message: String, val code: Int? = null) : Exception(message)

fun mapApiError(e: Throwable): ApiFailure = when (e) {
    is ApiFailure -> e
    is HttpException -> when (e.code()) {
        401 -> ApiFailure("Přihlášení vypršelo. Přihlas se prosím znovu.", 401)
        403 -> ApiFailure("K tomu nemáš oprávnění.", 403)
        404 -> ApiFailure("Položka nebyla nalezena.", 404)
        429 -> ApiFailure("Příliš mnoho požadavků. Zkus to prosím později.", 429)
        else -> ApiFailure("Server vrátil chybu (${e.code()}).", e.code())
    }
    is IOException -> ApiFailure("Nepodařilo se spojit se serverem. Zkontroluj připojení.")
    else -> ApiFailure("Něco se pokazilo. Zkus to prosím znovu.")
}

interface ClassesRepository {
    suspend fun getClasses(): Result<List<SchoolClass>>
    /** Success(null) = the student has no membership (HTTP 204). */
    suspend fun getMyClass(): Result<MyClass?>
    suspend fun join(classId: Int, groupIds: List<Int>): Result<MyClass>
    suspend fun updateGroups(groupIds: List<Int>): Result<MyClass>
    /** Saves the timetable group codes on the student's own membership (follows them to every device). */
    suspend fun setTimetableGroups(codes: List<String>): Result<MyClass>
    suspend fun leave(): Result<Unit>
    /** Success(null) = no approved class (HTTP 204). */
    suspend fun getDutyOverview(): Result<DutyOverview?>
    suspend fun getDutyWeeks(): Result<List<DutyWeek>>
    suspend fun getMyDutyPerson(): Result<MyDutyPerson?>
    suspend fun setMyDutyPerson(personId: Int?): Result<MyDutyPerson>
    /** One week of the class's Bakaláři timetable; offline the last saved copy (with [Timetable.savedAt]). */
    suspend fun getTimetable(classId: Int, week: TimetableWeekKind): Result<Timetable>
}

/** A timetable week; [savedAt] is set when it comes from the offline cache instead of the server. */
data class Timetable(val data: TimetableWeekData, val savedAt: Long? = null)

/**
 * Classes, duty and timetable. Reads are saved to the offline cache (per account) and served from it when
 * the server can't be reached, so the calendar keeps showing duty and timetable without internet.
 */
class ClassesRepositoryImpl(
    private val api: ApiService,
    private val offline: OfflineDataManager? = null
) : ClassesRepository {

    private suspend fun <T> call(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: Exception) {
        Result.failure(mapApiError(e))
    }

    /** Like [call], but saves the result under [key] and falls back to it on a network failure. */
    private suspend fun <T> cached(key: String, serializer: KSerializer<T>, block: suspend () -> T): Result<T> {
        val owner = AuthSession.ownerKey
        return try {
            val value = block()
            offline?.putJson(owner, key, value, serializer)
            Result.success(value)
        } catch (e: Exception) {
            val saved = if (e is IOException) offline?.getJson(owner, key, serializer) else null
            if (saved != null) Result.success(saved.value) else Result.failure(mapApiError(e))
        }
    }

    override suspend fun getClasses() = cached("classes", ListSerializer(SchoolClass.serializer())) { api.getClasses() }

    override suspend fun getMyClass() = cached("classes/mine", MyClass.serializer().nullable) {
        val r = api.getMyClass()
        if (!r.isSuccessful) throw HttpException(r)
        r.body() // null on 204
    }

    private suspend fun saveMine(mine: MyClass?) =
        offline?.putJson(AuthSession.ownerKey, "classes/mine", mine, MyClass.serializer().nullable)

    override suspend fun join(classId: Int, groupIds: List<Int>) =
        call { api.joinClass(JoinClassRequest(classId, groupIds.ifEmpty { null })) }.onSuccess { saveMine(it) }

    override suspend fun updateGroups(groupIds: List<Int>) =
        call { api.updateMyGroups(UpdateMyGroupsRequest(groupIds)) }.onSuccess { saveMine(it) }

    override suspend fun setTimetableGroups(codes: List<String>) =
        call { api.updateTimetableGroups(com.tobiso.tobisoappnative.model.UpdateTimetableGroupsRequest(codes)) }
            .onSuccess { saveMine(it) }

    override suspend fun leave() = call {
        val r = api.leaveClass()
        if (!r.isSuccessful) throw HttpException(r)
    }.onSuccess {
        saveMine(null)
        offline?.removeJson(AuthSession.ownerKey, "duty/overview")
        offline?.removeJson(AuthSession.ownerKey, "duty/weeks")
    }

    override suspend fun getDutyOverview() = cached("duty/overview", DutyOverview.serializer().nullable) {
        val r = api.getDutyOverview()
        if (!r.isSuccessful) throw HttpException(r)
        r.body()
    }

    override suspend fun getDutyWeeks() = cached("duty/weeks", ListSerializer(DutyWeek.serializer())) {
        val r = api.getDutyWeeks()
        if (!r.isSuccessful) throw HttpException(r)
        r.body().orEmpty()
    }

    override suspend fun getMyDutyPerson() = cached("duty/me", MyDutyPerson.serializer().nullable) {
        val r = api.getMyDutyPerson()
        if (!r.isSuccessful) throw HttpException(r)
        r.body()
    }

    override suspend fun setMyDutyPerson(personId: Int?) = call { api.setMyDutyPerson(SetMyDutyPersonRequest(personId)) }
        .onSuccess { offline?.putJson(AuthSession.ownerKey, "duty/me", it, MyDutyPerson.serializer()) }

    override suspend fun getTimetable(classId: Int, week: TimetableWeekKind): Result<Timetable> {
        val owner = AuthSession.ownerKey
        val key = "timetable/$classId/${week.apiValue}"
        return try {
            val data = api.getTimetable(classId, week.apiValue)
            offline?.putJson(owner, key, data, TimetableWeekData.serializer())
            Result.success(Timetable(data))
        } catch (e: Exception) {
            val saved = if (e is IOException) offline?.getJson(owner, key, TimetableWeekData.serializer()) else null
            when {
                saved != null -> Result.success(Timetable(saved.value, saved.savedAt))
                e is HttpException && e.code() == 404 -> Result.failure(ApiFailure("Tahle třída nemá propojený rozvrh.", 404))
                e is HttpException && e.code() == 502 -> Result.failure(ApiFailure("Rozvrh se nepodařilo načíst z Bakalářů.", 502))
                else -> Result.failure(mapApiError(e))
            }
        }
    }
}
