package com.systemadblocker.database.dao

import androidx.room.*
import com.systemadblocker.database.entities.WhitelistEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WhitelistDao {
    
    @Query("SELECT * FROM whitelist ORDER BY domain")
    fun getAllWhitelist(): Flow<List<WhitelistEntity>>
    
    @Query("SELECT * FROM whitelist WHERE enabled = 1 ORDER BY domain")
    fun getEnabledWhitelist(): Flow<List<WhitelistEntity>>
    
    @Query("SELECT * FROM whitelist WHERE domain = :domain LIMIT 1")
    suspend fun getWhitelistByDomain(domain: String): WhitelistEntity?
    
    @Query("SELECT * FROM whitelist WHERE type = :type ORDER BY domain")
    fun getWhitelistByType(type: String): Flow<List<WhitelistEntity>>
    
    @Query("SELECT COUNT(*) FROM whitelist WHERE enabled = 1")
    suspend fun getEnabledWhitelistCount(): Int
    
    @Query("SELECT domain FROM whitelist WHERE enabled = 1")
    suspend fun getEnabledDomains(): List<String>
    
    @Query("SELECT EXISTS(SELECT 1 FROM whitelist WHERE domain = :domain AND enabled = 1)")
    suspend fun isDomainWhitelisted(domain: String): Boolean
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWhitelist(whitelist: WhitelistEntity): Long
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWhitelistEntries(entries: List<WhitelistEntity>)
    
    @Update
    suspend fun updateWhitelist(whitelist: WhitelistEntity)
    
    @Delete
    suspend fun deleteWhitelist(whitelist: WhitelistEntity)
    
    @Query("DELETE FROM whitelist WHERE domain = :domain")
    suspend fun deleteWhitelistByDomain(domain: String)
    
    @Query("UPDATE whitelist SET enabled = :enabled WHERE domain = :domain")
    suspend fun updateWhitelistEnabled(domain: String, enabled: Boolean)
    
    @Query("DELETE FROM whitelist")
    suspend fun deleteAllWhitelist()
    
    @Query("DELETE FROM whitelist WHERE enabled = 0")
    suspend fun deleteDisabledWhitelist()
    
    @Query("SELECT * FROM whitelist WHERE domain LIKE :query OR reason LIKE :query")
    fun searchWhitelist(query: String): Flow<List<WhitelistEntity>>
}
