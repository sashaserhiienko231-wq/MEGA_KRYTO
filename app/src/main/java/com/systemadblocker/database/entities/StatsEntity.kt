package com.systemadblocker.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "stats")
data class StatsEntity(
    @PrimaryKey
    val id: Long = 1, // Single row for global stats
    val totalAdsBlocked: Long = 0L,
    val totalRequestsBlocked: Long = 0L,
    val domainsBlocked: Int = 0,
    val lastUpdateTime: Long = System.currentTimeMillis(),
    val startTime: Long = System.currentTimeMillis(),
    val uptime: Long = 0L, // Total time ad blocking has been active
    val version: String = "1.0.0"
)
