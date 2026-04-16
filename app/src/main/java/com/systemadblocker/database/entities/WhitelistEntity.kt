package com.systemadblocker.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "whitelist")
data class WhitelistEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val domain: String,
    val enabled: Boolean = true,
    val timestamp: Long = System.currentTimeMillis(),
    val reason: String? = null, // User-provided reason for whitelisting
    val type: String = "domain" // domain, ip, wildcard
)
