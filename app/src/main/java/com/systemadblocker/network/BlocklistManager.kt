package com.systemadblocker.network

import android.content.Context
import com.systemadblocker.database.repository.BlocklistRepository
import com.systemadblocker.database.repository.StatsRepository
import com.systemadblocker.database.repository.WhitelistRepository
import com.systemadblocker.root.RootManager
import com.systemadblocker.utils.PreferencesManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

class BlocklistManager(
    private val context: Context,
    private val blocklistRepository: BlocklistRepository,
    private val rootManager: RootManager
) {

    companion object {
        private const val TAG = "BlocklistManager"
        private const val TIMEOUT_SECONDS = 30
        private const val MAX_RETRIES = 3
        
        // Blocklist URLs
        private const val OISD_FULL_URL = "https://big.oisd.nl/domainswild"
        private const val STEVENBLACK_URL = "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts"
        private const val ADAWAY_URL = "https://adaway.org/hosts.txt"
        private const val YOUTUBE_URL = "https://raw.githubusercontent.com/yokoffing/Blocklist/main/youtube.txt"
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(TIMEOUT_SECONDS.toLong(), TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS.toLong(), TimeUnit.SECONDS)
        .writeTimeout(TIMEOUT_SECONDS.toLong(), TimeUnit.SECONDS)
        .build()

    suspend fun initializeDefaultBlocklists() = withContext(Dispatchers.IO) {
        try {
            blocklistRepository.initializeDefaultBlocklists()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun updateAllBlocklists(): BlocklistUpdateResult = withContext(Dispatchers.IO) {
        val enabledBlocklists = blocklistRepository.getEnabledBlocklists()
        val results = mutableListOf<SingleBlocklistResult>()
        var totalDomains = 0
        var success = true

        enabledBlocklists.collect { blocklists ->
            blocklists.forEach { blocklist ->
                val result = updateSingleBlocklist(blocklist)
                results.add(result)
                
                if (result.success) {
                    totalDomains += result.domainsCount
                } else {
                    success = false
                }
            }
        }

        // Apply combined blocklist to system
        if (success && totalDomains > 0) {
            val combinedContent = generateCombinedBlocklist()
            val applied = rootManager.updateHostsFile(combinedContent)
            
            if (applied) {
                // Update statistics
                blocklistRepository.updateStatsFromBlocklist(totalDomains)
            } else {
                success = false
            }
        }

        BlocklistUpdateResult(
            success = success,
            totalBlocklists = results.size,
            successfulBlocklists = results.count { it.success },
            totalDomains = totalDomains,
            results = results
        )
    }

    suspend fun updateSingleBlocklist(blocklist: com.systemadblocker.database.entities.BlocklistEntity): SingleBlocklistResult = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(blocklist.url)
                .get()
                .build()

            val response = httpClient.newCall(request).execute()
            
            if (!response.isSuccessful) {
                return@withContext SingleBlocklistResult(
                    name = blocklist.name,
                    success = false,
                    error = "HTTP ${response.code}: ${response.message}"
                )
            }

            val content = response.body?.string() ?: ""
            
            if (content.isBlank()) {
                return@withContext SingleBlocklistResult(
                    name = blocklist.name,
                    success = false,
                    error = "Empty content received"
                )
            }

            // Parse content based on format
            val domains = parseBlocklistContent(content, blocklist.format)
            val checksum = generateChecksum(content)
            
            // Check if content has changed
            if (blocklist.checksum == checksum) {
                return@withContext SingleBlocklistResult(
                    name = blocklist.name,
                    success = true,
                    domainsCount = domains.size,
                    updated = false
                )
            }

            // Update blocklist info
            blocklistRepository.updateBlocklistInfo(
                name = blocklist.name,
                timestamp = System.currentTimeMillis(),
                size = content.length.toLong(),
                count = domains.size,
                checksum = checksum
            )

            SingleBlocklistResult(
                name = blocklist.name,
                success = true,
                domainsCount = domains.size,
                updated = true
            )

        } catch (e: IOException) {
            SingleBlocklistResult(
                name = blocklist.name,
                success = false,
                error = "Network error: ${e.message}"
            )
        } catch (e: Exception) {
            SingleBlocklistResult(
                name = blocklist.name,
                success = false,
                error = "Unexpected error: ${e.message}"
            )
        }
    }

    private fun parseBlocklistContent(content: String, format: String): List<String> {
        return when (format) {
            "hosts" -> parseHostsFormat(content)
            "domains" -> parseDomainsFormat(content)
            "wildcard" -> parseWildcardFormat(content)
            else -> parseGenericFormat(content)
        }
    }

    private fun parseHostsFormat(content: String): List<String> {
        val domains = mutableListOf<String>()
        val lines = content.lines()
        
        for (line in lines) {
            val trimmedLine = line.trim()
            
            // Skip comments and empty lines
            if (trimmedLine.startsWith("#") || trimmedLine.isEmpty()) {
                continue
            }
            
            // Parse hosts file format: IP_ADDRESS domain
            val parts = trimmedLine.split("\\s+".toRegex())
            if (parts.size >= 2) {
                val domain = parts[1]
                
                // Skip localhost and invalid entries
                if (domain != "localhost" && 
                    !domain.startsWith("127.") && 
                    !domain.startsWith("0.") &&
                    domain.contains(".") &&
                    !domain.startsWith("#")) {
                    domains.add(domain)
                }
            }
        }
        
        return domains.distinct()
    }

    private fun parseDomainsFormat(content: String): List<String> {
        return content.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .filter { it.contains(".") && !it.startsWith(".") }
            .distinct()
    }

    private fun parseWildcardFormat(content: String): List<String> {
        return content.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { if (it.startsWith("*.")) it.substring(2) else it }
            .filter { it.contains(".") }
            .distinct()
    }

    private fun parseGenericFormat(content: String): List<String> {
        // Try to extract domains from any format
        val domainRegex = Regex("""(?:^|\s)([a-zA-Z0-9.-]+\.[a-zA-Z]{2,})(?:\s|$)""")
        return domainRegex.findAll(content)
            .map { it.groupValues[1] }
            .filter { it != "localhost" && !it.startsWith("127.") && !it.startsWith("0.") }
            .distinct()
            .toList()
    }

    suspend fun generateCombinedBlocklist(): String = withContext(Dispatchers.IO) {
        val enabledBlocklists = blocklistRepository.getEnabledBlocklists()
        val allDomains = mutableSetOf<String>()
        
        enabledBlocklists.collect { blocklists ->
            blocklists.forEach { blocklist ->
                try {
                    val request = Request.Builder()
                        .url(blocklist.url)
                        .get()
                        .build()

                    val response = httpClient.newCall(request).execute()
                    val content = response.body?.string() ?: ""
                    
                    val domains = parseBlocklistContent(content, blocklist.format)
                    allDomains.addAll(domains)
                    
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }

        // Generate hosts file content
        buildString {
            appendLine("# System AdBlocker Generated Blocklist")
            appendLine("# Generated on: ${System.currentTimeMillis()}")
            appendLine("# Total domains blocked: ${allDomains.size}")
            appendLine()
            
            allDomains.sorted().forEach { domain ->
                appendLine("0.0.0.0 $domain")
                appendLine("127.0.0.1 $domain")
            }
        }
    }

    private fun generateChecksum(content: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hashBytes = digest.digest(content.toByteArray())
        return hashBytes.joinToString("") { "%02x".format(it) }
    }

    suspend fun checkForUpdates(): Boolean = withContext(Dispatchers.IO) {
        val enabledBlocklists = blocklistRepository.getEnabledBlocklists()
        var hasUpdates = false
        
        enabledBlocklists.collect { blocklists ->
            blocklists.forEach { blocklist ->
                try {
                    val request = Request.Builder()
                        .url(blocklist.url)
                        .header("If-None-Match", blocklist.checksum ?: "")
                        .get()
                        .build()

                    val response = httpClient.newCall(request).execute()
                    
                    if (response.code != 304) { // Not Modified
                        val content = response.body?.string() ?: ""
                        val newChecksum = generateChecksum(content)
                        
                        if (newChecksum != blocklist.checksum) {
                            hasUpdates = true
                            return@collect
                        }
                    }
                    
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
        
        hasUpdates
    }

    suspend fun getBlocklistStats(): BlocklistStats = withContext(Dispatchers.IO) {
        val allBlocklists = blocklistRepository.getAllBlocklists()
        var totalDomains = 0
        var enabledCount = 0
        var lastUpdateTime = 0L
        
        allBlocklists.collect { blocklists ->
            blocklists.forEach { blocklist ->
                if (blocklist.enabled) {
                    enabledCount++
                    totalDomains += blocklist.entriesCount
                }
                lastUpdateTime = maxOf(lastUpdateTime, blocklist.lastUpdated)
            }
        }
        
        BlocklistStats(
            totalBlocklists = blocklists.size,
            enabledBlocklists = enabledCount,
            totalDomains = totalDomains,
            lastUpdateTime = lastUpdateTime
        )
    }

    data class BlocklistUpdateResult(
        val success: Boolean,
        val totalBlocklists: Int,
        val successfulBlocklists: Int,
        val totalDomains: Int,
        val results: List<SingleBlocklistResult>
    )

    data class SingleBlocklistResult(
        val name: String,
        val success: Boolean,
        val domainsCount: Int = 0,
        val updated: Boolean = true,
        val error: String? = null
    )

    data class BlocklistStats(
        val totalBlocklists: Int,
        val enabledBlocklists: Int,
        val totalDomains: Int,
        val lastUpdateTime: Long
    )
}
