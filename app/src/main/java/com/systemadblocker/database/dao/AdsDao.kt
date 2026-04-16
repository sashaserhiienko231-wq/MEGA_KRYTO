package com.systemadblocker.database.dao

import androidx.room.*
import com.systemadblocker.database.entities.AdsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AdsDao {
    
    @Query("SELECT * FROM ads ORDER BY timestamp DESC")
    fun getAllAds(): Flow<List<AdsEntity>>
    
    @Query("SELECT * FROM ads WHERE blocked = 1 ORDER BY timestamp DESC")
    fun getBlockedAds(): Flow<List<AdsEntity>>
    
    @Query("SELECT * FROM ads WHERE domain = :domain LIMIT 1")
    suspend fun getAdByDomain(domain: String): AdsEntity?
    
    @Query("SELECT * FROM ads WHERE source = :source ORDER BY timestamp DESC")
    fun getAdsBySource(source: String): Flow<List<AdsEntity>>
    
    @Query("SELECT COUNT(*) FROM ads WHERE blocked = 1")
    suspend fun getBlockedAdsCount(): Int
    
    @Query("SELECT COUNT(*) FROM ads")
    suspend fun getTotalAdsCount(): Int
    
    @Query("SELECT SUM(requestsBlocked) FROM ads WHERE blocked = 1")
    suspend fun getTotalRequestsBlocked(): Long?
    
    @Query("SELECT DISTINCT source FROM ads")
    suspend fun getAllSources(): List<String>
    
    @Query("SELECT * FROM ads WHERE domain LIKE :query OR source LIKE :query")
    fun searchAds(query: String): Flow<List<AdsEntity>>
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAd(ad: AdsEntity): Long
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAds(ads: List<AdsEntity>)
    
    @Update
    suspend fun updateAd(ad: AdsEntity)
    
    @Delete
    suspend fun deleteAd(ad: AdsEntity)
    
    @Query("DELETE FROM ads WHERE domain = :domain")
    suspend fun deleteAdByDomain(domain: String)
    
    @Query("DELETE FROM ads WHERE source = :source")
    suspend fun deleteAdsBySource(source: String)
    
    @Query("DELETE FROM ads")
    suspend fun deleteAllAds()
    
    @Query("UPDATE ads SET requestsBlocked = requestsBlocked + 1 WHERE domain = :domain")
    suspend fun incrementRequestsBlocked(domain: String)
    
    @Query("UPDATE ads SET blocked = :blocked WHERE domain = :domain")
    suspend fun updateAdBlockedStatus(domain: String, blocked: Boolean)
    
    @Query("DELETE FROM ads WHERE timestamp < :timestamp")
    suspend fun deleteOldAds(timestamp: Long) // Clean up old entries
}
