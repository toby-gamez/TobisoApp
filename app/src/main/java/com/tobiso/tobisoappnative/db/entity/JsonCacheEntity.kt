package com.tobiso.tobisoappnative.db.entity

import androidx.room.Entity

/**
 * Small server responses kept for offline use as raw JSON (class list, duty schedule, timetable weeks).
 * [ownerKey] is the account the data belongs to ("" for data that is the same for everyone).
 */
@Entity(tableName = "json_cache", primaryKeys = ["ownerKey", "cacheKey"])
data class JsonCacheEntity(
    val ownerKey: String,
    val cacheKey: String,
    val json: String,
    val savedAt: Long
)
