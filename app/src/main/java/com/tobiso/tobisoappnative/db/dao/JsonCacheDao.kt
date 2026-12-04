package com.tobiso.tobisoappnative.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.tobiso.tobisoappnative.db.entity.JsonCacheEntity

@Dao
interface JsonCacheDao {
    @Query("SELECT * FROM json_cache WHERE ownerKey = :ownerKey AND cacheKey = :cacheKey LIMIT 1")
    suspend fun get(ownerKey: String, cacheKey: String): JsonCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entry: JsonCacheEntity)

    @Query("DELETE FROM json_cache WHERE ownerKey = :ownerKey AND cacheKey = :cacheKey")
    suspend fun delete(ownerKey: String, cacheKey: String)

    /** How many cached entries of [ownerKey] start with [prefix] (e.g. the saved timetable weeks). */
    @Query("SELECT COUNT(*) FROM json_cache WHERE ownerKey = :ownerKey AND cacheKey LIKE :prefix || '%'")
    suspend fun countWithPrefix(ownerKey: String, prefix: String): Int

    @Query("DELETE FROM json_cache WHERE ownerKey = :ownerKey")
    suspend fun deleteOwnedBy(ownerKey: String)
}
