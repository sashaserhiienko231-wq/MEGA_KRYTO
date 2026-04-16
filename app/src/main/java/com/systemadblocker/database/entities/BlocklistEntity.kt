package com.systemadblocker.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "blocklists")
data class BlocklistEntity(
    @PrimaryKey
    val name: String,
    val url: String,
    val enabled: Boolean = true,
    val lastUpdated: Long = 0L,
    val size: Long = 0L,
    val entriesCount: Int = 0,
    val category: String = "general", // general, youtube, social, tracking, etc.
    val description: String? = null,
    val checksum: String? = null,
    val format: String = "hosts" // hosts, domains, etc.
)
