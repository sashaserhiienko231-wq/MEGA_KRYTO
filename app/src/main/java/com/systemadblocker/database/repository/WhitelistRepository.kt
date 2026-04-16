package com.systemadblocker.database.repository

import com.systemadblocker.database.dao.WhitelistDao
import com.systemadblocker.database.entities.WhitelistEntity
import kotlinx.coroutines.flow.Flow

class WhitelistRepository(
    private val whitelistDao: WhitelistDao
) {

    fun getAllWhitelist(): Flow<List<WhitelistEntity>> = whitelistDao.getAllWhitelist()
    
    fun getEnabledWhitelist(): Flow<List<WhitelistEntity>> = whitelistDao.getEnabledWhitelist()
    
    suspend fun getWhitelistByDomain(domain: String): WhitelistEntity? = 
        whitelistDao.getWhitelistByDomain(domain)
    
    fun getWhitelistByType(type: String): Flow<List<WhitelistEntity>> = 
        whitelistDao.getWhitelistByType(type)
    
    suspend fun getEnabledWhitelistCount(): Int = whitelistDao.getEnabledWhitelistCount()
    
    suspend fun getEnabledDomains(): List<String> = whitelistDao.getEnabledDomains()
    
    suspend fun isDomainWhitelisted(domain: String): Boolean = 
        whitelistDao.isDomainWhitelisted(domain)
    
    suspend fun insertWhitelist(whitelist: WhitelistEntity): Long = 
        whitelistDao.insertWhitelist(whitelist)
    
    suspend fun insertWhitelistEntries(entries: List<WhitelistEntity>) = 
        whitelistDao.insertWhitelistEntries(entries)
    
    suspend fun updateWhitelist(whitelist: WhitelistEntity) = whitelistDao.updateWhitelist(whitelist)
    
    suspend fun deleteWhitelist(whitelist: WhitelistEntity) = whitelistDao.deleteWhitelist(whitelist)
    
    suspend fun deleteWhitelistByDomain(domain: String) = whitelistDao.deleteWhitelistByDomain(domain)
    
    suspend fun updateWhitelistEnabled(domain: String, enabled: Boolean) = 
        whitelistDao.updateWhitelistEnabled(domain, enabled)
    
    suspend fun deleteAllWhitelist() = whitelistDao.deleteAllWhitelist()
    
    suspend fun deleteDisabledWhitelist() = whitelistDao.deleteDisabledWhitelist()
    
    fun searchWhitelist(query: String): Flow<List<WhitelistEntity>> = 
        whitelistDao.searchWhitelist(query)
    
    // Utility methods
    suspend fun addToWhitelist(
        domain: String, 
        reason: String? = null, 
        type: String = "domain"
    ): WhitelistEntity {
        val existingEntry = getWhitelistByDomain(domain)
        return if (existingEntry != null) {
            val updatedEntry = existingEntry.copy(
                enabled = true,
                reason = reason,
                type = type,
                timestamp = System.currentTimeMillis()
            )
            updateWhitelist(updatedEntry)
            updatedEntry
        } else {
            val newEntry = WhitelistEntity(
                domain = domain,
                reason = reason,
                type = type
            )
            val id = insertWhitelist(newEntry)
            newEntry.copy(id = id)
        }
    }
    
    suspend fun removeFromWhitelist(domain: String) {
        deleteWhitelistByDomain(domain)
    }
    
    suspend fun enableWhitelistEntry(domain: String) = updateWhitelistEnabled(domain, true)
    
    suspend fun disableWhitelistEntry(domain: String) = updateWhitelistEnabled(domain, false)
    
    suspend fun toggleWhitelistEntry(domain: String): Boolean {
        val entry = getWhitelistByDomain(domain)
        return if (entry != null) {
            val newEnabled = !entry.enabled
            updateWhitelistEnabled(domain, newEnabled)
            newEnabled
        } else {
            false
        }
    }
    
    suspend fun isValidDomain(domain: String): Boolean {
        // Basic domain validation
        return domain.isNotBlank() && 
                domain.matches(Regex("^[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$")) &&
                !domain.startsWith(".") &&
                !domain.endsWith(".")
    }
    
    suspend fun addDefaultWhitelist() {
        val defaultEntries = listOf(
            "localhost",
            "127.0.0.1",
            "android.com",
            "google.com",
            "play.google.com"
        ).map { domain ->
            WhitelistEntity(
                domain = domain,
                reason = "System domain",
                type = "domain"
            )
        }
        
        insertWhitelistEntries(defaultEntries)
    }
}
