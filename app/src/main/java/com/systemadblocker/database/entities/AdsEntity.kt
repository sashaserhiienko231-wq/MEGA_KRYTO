package com.systemadblocker.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "ads")
data class AdsEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val domain: String,
    val blocked: Boolean = true,
    val timestamp: Long = System.currentTimeMillis(),
    val source: String, // Which blocklist this came from
    val category: String? = null, // Ad category (optional)
    val requestsBlocked: Long = 0
)
