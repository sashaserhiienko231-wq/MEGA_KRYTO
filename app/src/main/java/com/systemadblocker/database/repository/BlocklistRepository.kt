package com.systemadblocker.database.repository

import com.systemadblocker.database.dao.BlocklistDao
import com.systemadblocker.database.entities.BlocklistEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BlocklistRepository @Inject constructor(
    private val blocklistDao: BlocklistDao
) {

    fun getAllBlocklists(): Flow<List<BlocklistEntity>> = blocklistDao.getAllBlocklists()
    
    fun getEnabledBlocklists(): Flow<List<BlocklistEntity>> = blocklistDao.getEnabledBlocklists()
    
    suspend fun getBlocklistByName(name: String): BlocklistEntity? = 
        blocklistDao.getBlocklistByName(name)
    
    fun getBlocklistsByCategory(category: String): Flow<List<BlocklistEntity>> = 
        blocklistDao.getBlocklistsByCategory(category)
    
    suspend fun getEnabledBlocklistsCount(): Int = blocklistDao.getEnabledBlocklistsCount()
    
    suspend fun getTotalEntriesCount(): Int = blocklistDao.getTotalEntriesCount() ?: 0
    
    suspend fun getOutdatedBlocklists(timestamp: Long): List<BlocklistEntity> = 
        blocklistDao.getOutdatedBlocklists(timestamp)
    
    suspend fun insertBlocklist(blocklist: BlocklistEntity) = blocklistDao.insertBlocklist(blocklist)
    
    suspend fun insertBlocklists(blocklists: List<BlocklistEntity>) = 
        blocklistDao.insertBlocklists(blocklists)
    
    suspend fun updateBlocklist(blocklist: BlocklistEntity) = blocklistDao.updateBlocklist(blocklist)
    
    suspend fun deleteBlocklist(blocklist: BlocklistEntity) = blocklistDao.deleteBlocklist(blocklist)
    
    suspend fun deleteBlocklistByName(name: String) = blocklistDao.deleteBlocklistByName(name)
    
    suspend fun updateBlocklistEnabled(name: String, enabled: Boolean) = 
        blocklistDao.updateBlocklistEnabled(name, enabled)
    
    suspend fun updateBlocklistInfo(
        name: String, 
        timestamp: Long, 
        size: Long, 
        count: Int, 
        checksum: String?
    ) = blocklistDao.updateBlocklistInfo(name, timestamp, size, count, checksum)
    
    suspend fun deleteAllBlocklists() = blocklistDao.deleteAllBlocklists()
    
    suspend fun blocklistExists(name: String): Boolean = blocklistDao.blocklistExists(name)
    
    // Utility methods
    suspend fun createOrUpdateBlocklist(
        name: String,
        url: String,
        enabled: Boolean = true,
        category: String = "general",
        description: String? = null
    ): BlocklistEntity {
        val existingBlocklist = getBlocklistByName(name)
        return if (existingBlocklist != null) {
            val updatedBlocklist = existingBlocklist.copy(
                url = url,
                enabled = enabled,
                category = category,
                description = description
            )
            updateBlocklist(updatedBlocklist)
            updatedBlocklist
        } else {
            val newBlocklist = BlocklistEntity(
                name = name,
                url = url,
                enabled = enabled,
                category = category,
                description = description
            )
            insertBlocklist(newBlocklist)
            newBlocklist
        }
    }
    
    suspend fun enableBlocklist(name: String) = updateBlocklistEnabled(name, true)
    
    suspend fun disableBlocklist(name: String) = updateBlocklistEnabled(name, false)
    
    suspend fun isBlocklistEnabled(name: String): Boolean {
        val blocklist = getBlocklistByName(name)
        return blocklist?.enabled == true
    }
    
    suspend fun getBlocklistUrls(): List<String> {
        return getEnabledBlocklists().collect { blocklists ->
            blocklists.map { it.url }
        }.let { emptyList() } // This needs proper Flow collection
    }
    
    suspend fun initializeDefaultBlocklists() {
        val defaultBlocklists = listOf(
            BlocklistEntity(
                name = "oisd_full",
                url = "https://big.oisd.nl/domainswild",
                enabled = true,
                category = "general",
                description = "OISD Full Blocklist - Comprehensive ad and tracker blocking"
            ),
            BlocklistEntity(
                name = "stevenblack",
                url = "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts",
                enabled = true,
                category = "general",
                description = "StevenBlack's Unified Hosts File"
            ),
            BlocklistEntity(
                name = "adaway",
                url = "https://adaway.org/hosts.txt",
                enabled = true,
                category = "general",
                description = "AdAway Community Hosts File"
            ),
            BlocklistEntity(
                name = "youtube",
                url = "https://raw.githubusercontent.com/yokoffing/Blocklist/main/youtube.txt",
                enabled = true,
                category = "youtube",
                description = "YouTube-specific ad blocking"
            )
        )
        
        insertBlocklists(defaultBlocklists)
    }
}
