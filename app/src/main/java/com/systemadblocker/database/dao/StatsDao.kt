package com.systemadblocker.database.dao

import androidx.room.*
import com.systemadblocker.database.entities.StatsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StatsDao {
    
    @Query("SELECT * FROM stats WHERE id = 1 LIMIT 1")
    suspend fun getStats(): StatsEntity?
    
    @Query("SELECT * FROM stats WHERE id = 1 LIMIT 1")
    fun getStatsFlow(): Flow<StatsEntity?>
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStats(stats: StatsEntity)
    
    @Update
    suspend fun updateStats(stats: StatsEntity)
    
    @Query("UPDATE stats SET totalAdsBlocked = totalAdsBlocked + :increment WHERE id = 1")
    suspend fun incrementAdsBlocked(increment: Long = 1)
    
    @Query("UPDATE stats SET totalRequestsBlocked = totalRequestsBlocked + :increment WHERE id = 1")
    suspend fun incrementRequestsBlocked(increment: Long = 1)
    
    @Query("UPDATE stats SET domainsBlocked = :count WHERE id = 1")
    suspend fun updateDomainsBlocked(count: Int)
    
    @Query("UPDATE stats SET lastUpdateTime = :timestamp WHERE id = 1")
    suspend fun updateLastUpdateTime(timestamp: Long)
    
    @Query("UPDATE stats SET uptime = uptime + :increment WHERE id = 1")
    suspend fun incrementUptime(increment: Long)
    
    @Query("UPDATE stats SET version = :version WHERE id = 1")
    suspend fun updateVersion(version: String)
    
    @Query("DELETE FROM stats")
    suspend fun deleteStats()
    
    @Query("SELECT totalAdsBlocked FROM stats WHERE id = 1 LIMIT 1")
    suspend fun getTotalAdsBlocked(): Long?
    
    @Query("SELECT totalRequestsBlocked FROM stats WHERE id = 1 LIMIT 1")
    suspend fun getTotalRequestsBlocked(): Long?
    
    @Query("SELECT domainsBlocked FROM stats WHERE id = 1 LIMIT 1")
    suspend fun getDomainsBlocked(): Int?
    
    @Query("SELECT uptime FROM stats WHERE id = 1 LIMIT 1")
    suspend fun getUptime(): Long?
    
    @Query("SELECT (julianday('now') - julianday(lastUpdateTime/1000, 'unixepoch')) * 24 * 60 FROM stats WHERE id = 1")
    suspend fun getMinutesSinceLastUpdate(): Double?
}
