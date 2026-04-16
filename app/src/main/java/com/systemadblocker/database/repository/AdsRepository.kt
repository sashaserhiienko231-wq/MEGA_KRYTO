package com.systemadblocker.database.repository

import com.systemadblocker.database.dao.AdsDao
import com.systemadblocker.database.entities.AdsEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AdsRepository @Inject constructor(
    private val adsDao: AdsDao
) {

    fun getAllAds(): Flow<List<AdsEntity>> = adsDao.getAllAds()
    
    fun getBlockedAds(): Flow<List<AdsEntity>> = adsDao.getBlockedAds()
    
    suspend fun getAdByDomain(domain: String): AdsEntity? = adsDao.getAdByDomain(domain)
    
    fun getAdsBySource(source: String): Flow<List<AdsEntity>> = adsDao.getAdsBySource(source)
    
    suspend fun getBlockedAdsCount(): Int = adsDao.getBlockedAdsCount()
    
    suspend fun getTotalAdsCount(): Int = adsDao.getTotalAdsCount()
    
    suspend fun getTotalRequestsBlocked(): Long = adsDao.getTotalRequestsBlocked() ?: 0L
    
    suspend fun getAllSources(): List<String> = adsDao.getAllSources()
    
    fun searchAds(query: String): Flow<List<AdsEntity>> = adsDao.searchAds(query)
    
    suspend fun insertAd(ad: AdsEntity): Long = adsDao.insertAd(ad)
    
    suspend fun insertAds(ads: List<AdsEntity>) = adsDao.insertAds(ads)
    
    suspend fun updateAd(ad: AdsEntity) = adsDao.updateAd(ad)
    
    suspend fun deleteAd(ad: AdsEntity) = adsDao.deleteAd(ad)
    
    suspend fun deleteAdByDomain(domain: String) = adsDao.deleteAdByDomain(domain)
    
    suspend fun deleteAdsBySource(source: String) = adsDao.deleteAdsBySource(source)
    
    suspend fun deleteAllAds() = adsDao.deleteAllAds()
    
    suspend fun incrementRequestsBlocked(domain: String) = adsDao.incrementRequestsBlocked(domain)
    
    suspend fun updateAdBlockedStatus(domain: String, blocked: Boolean) = 
        adsDao.updateAdBlockedStatus(domain, blocked)
    
    suspend fun deleteOldAds(timestamp: Long) = adsDao.deleteOldAds(timestamp)
    
    // Utility methods
    suspend fun addOrUpdateAd(domain: String, source: String, blocked: Boolean = true): AdsEntity {
        val existingAd = getAdByDomain(domain)
        return if (existingAd != null) {
            val updatedAd = existingAd.copy(
                blocked = blocked,
                timestamp = System.currentTimeMillis(),
                source = source
            )
            updateAd(updatedAd)
            updatedAd
        } else {
            val newAd = AdsEntity(
                domain = domain,
                blocked = blocked,
                source = source
            )
            val id = insertAd(newAd)
            newAd.copy(id = id)
        }
    }
    
    suspend fun blockDomain(domain: String, source: String) {
        addOrUpdateAd(domain, source, true)
    }
    
    suspend fun unblockDomain(domain: String) {
        updateAdBlockedStatus(domain, false)
    }
    
    suspend fun isDomainBlocked(domain: String): Boolean {
        val ad = getAdByDomain(domain)
        return ad?.blocked == true
    }
}
