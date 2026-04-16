package com.systemadblocker.database.repository

import com.systemadblocker.database.dao.StatsDao
import com.systemadblocker.database.entities.StatsEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StatsRepository @Inject constructor(
    private val statsDao: StatsDao
) {

    fun getStatsFlow(): Flow<StatsEntity?> = statsDao.getStatsFlow()
    
    suspend fun getStats(): StatsEntity? = statsDao.getStats()
    
    suspend fun insertStats(stats: StatsEntity) = statsDao.insertStats(stats)
    
    suspend fun updateStats(stats: StatsEntity) = statsDao.updateStats(stats)
    
    suspend fun incrementAdsBlocked(increment: Long = 1) = statsDao.incrementAdsBlocked(increment)
    
    suspend fun incrementRequestsBlocked(increment: Long = 1) = statsDao.incrementRequestsBlocked(increment)
    
    suspend fun updateDomainsBlocked(count: Int) = statsDao.updateDomainsBlocked(count)
    
    suspend fun updateLastUpdateTime(timestamp: Long = System.currentTimeMillis()) = 
        statsDao.updateLastUpdateTime(timestamp)
    
    suspend fun incrementUptime(increment: Long) = statsDao.incrementUptime(increment)
    
    suspend fun updateVersion(version: String) = statsDao.updateVersion(version)
    
    suspend fun deleteStats() = statsDao.deleteStats()
    
    suspend fun getTotalAdsBlocked(): Long = statsDao.getTotalAdsBlocked() ?: 0L
    
    suspend fun getTotalRequestsBlocked(): Long = statsDao.getTotalRequestsBlocked() ?: 0L
    
    suspend fun getDomainsBlocked(): Int = statsDao.getDomainsBlocked() ?: 0
    
    suspend fun getUptime(): Long = statsDao.getUptime() ?: 0L
    
    suspend fun getMinutesSinceLastUpdate(): Double = statsDao.getMinutesSinceLastUpdate() ?: 0.0
    
    // Utility methods
    suspend fun initializeStats(version: String = "1.0.0") {
        val existingStats = getStats()
        if (existingStats == null) {
            val newStats = StatsEntity(
                id = 1,
                version = version,
                startTime = System.currentTimeMillis()
            )
            insertStats(newStats)
        }
    }
    
    suspend fun resetStats() {
        val stats = StatsEntity(
            id = 1,
            totalAdsBlocked = 0L,
            totalRequestsBlocked = 0L,
            domainsBlocked = 0,
            lastUpdateTime = System.currentTimeMillis(),
            startTime = System.currentTimeMillis(),
            uptime = 0L
        )
        insertStats(stats)
    }
    
    suspend fun updateStatsFromBlocklist(domainsCount: Int) {
        updateDomainsBlocked(domainsCount)
        updateLastUpdateTime()
    }
    
    suspend fun recordAdBlocked() {
        incrementAdsBlocked()
        incrementRequestsBlocked()
    }
    
    suspend fun recordRequestBlocked() {
        incrementRequestsBlocked()
    }
    
    suspend fun addUptime(duration: Long) {
        incrementUptime(duration)
    }
}
