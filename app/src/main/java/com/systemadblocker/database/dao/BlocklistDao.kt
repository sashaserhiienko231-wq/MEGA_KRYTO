package com.systemadblocker.database.dao

import androidx.room.*
import com.systemadblocker.database.entities.BlocklistEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BlocklistDao {
    
    @Query("SELECT * FROM blocklists ORDER BY name")
    fun getAllBlocklists(): Flow<List<BlocklistEntity>>
    
    @Query("SELECT * FROM blocklists WHERE enabled = 1 ORDER BY name")
    fun getEnabledBlocklists(): Flow<List<BlocklistEntity>>
    
    @Query("SELECT * FROM blocklists WHERE name = :name LIMIT 1")
    suspend fun getBlocklistByName(name: String): BlocklistEntity?
    
    @Query("SELECT * FROM blocklists WHERE category = :category ORDER BY name")
    fun getBlocklistsByCategory(category: String): Flow<List<BlocklistEntity>>
    
    @Query("SELECT COUNT(*) FROM blocklists WHERE enabled = 1")
    suspend fun getEnabledBlocklistsCount(): Int
    
    @Query("SELECT SUM(entriesCount) FROM blocklists WHERE enabled = 1")
    suspend fun getTotalEntriesCount(): Int?
    
    @Query("SELECT * FROM blocklists WHERE lastUpdated < :timestamp")
    suspend fun getOutdatedBlocklists(timestamp: Long): List<BlocklistEntity>
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlocklist(blocklist: BlocklistEntity)
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlocklists(blocklists: List<BlocklistEntity>)
    
    @Update
    suspend fun updateBlocklist(blocklist: BlocklistEntity)
    
    @Delete
    suspend fun deleteBlocklist(blocklist: BlocklistEntity)
    
    @Query("DELETE FROM blocklists WHERE name = :name")
    suspend fun deleteBlocklistByName(name: String)
    
    @Query("UPDATE blocklists SET enabled = :enabled WHERE name = :name")
    suspend fun updateBlocklistEnabled(name: String, enabled: Boolean)
    
    @Query("UPDATE blocklists SET lastUpdated = :timestamp, size = :size, entriesCount = :count, checksum = :checksum WHERE name = :name")
    suspend fun updateBlocklistInfo(name: String, timestamp: Long, size: Long, count: Int, checksum: String?)
    
    @Query("DELETE FROM blocklists")
    suspend fun deleteAllBlocklists()
    
    @Query("SELECT EXISTS(SELECT 1 FROM blocklists WHERE name = :name)")
    suspend fun blocklistExists(name: String): Boolean
}
