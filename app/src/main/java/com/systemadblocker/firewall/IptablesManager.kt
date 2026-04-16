package com.systemadblocker.firewall

import com.github.topjohnwu.superuser.Shell
import com.systemadblocker.root.RootManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class IptablesManager(private val rootManager: RootManager) {

    companion object {
        private const val TAG = "IptablesManager"
        
        // iptables commands
        private const val IPTABLES = "iptables"
        private const val IP6TABLES = "ip6tables"
        
        // Chain names
        private const val ADBLOCK_CHAIN = "ADBLOCK"
        private const val ADBLOCK_CHAIN_V6 = "ADBLOCK_V6"
        
        // Common ad/tracker ports and protocols
        private val AD_PORTS = listOf(
            "80",   // HTTP
            "443",  // HTTPS
            "8080", // HTTP alternate
            "8443"  // HTTPS alternate
        )
        
        // Known ad networks IP ranges (simplified)
        private val AD_IP_RANGES = listOf(
            "0.0.0.0/8",      // Null route
            "127.0.0.0/8",    // Loopback
            "169.254.0.0/16", // Link-local
            "224.0.0.0/4"     // Multicast
        )
        
        // Known ad domains (for DNS-based blocking fallback)
        private val AD_DOMAINS = listOf(
            "doubleclick.net",
            "googleadservices.com",
            "googlesyndication.com",
            "google-analytics.com",
            "facebook.com",
            "googletagmanager.com",
            "googletagservices.com",
            "googleads.g.doubleclick.net",
            "adservice.google.com",
            "youtube.com/api/stats/ads",
            "googlevideo.com"
        )
    }

    private var rulesApplied = false

    suspend fun initializeFirewall(): Boolean = withContext(Dispatchers.IO) {
        if (!rootManager.isRootAvailable()) return@withContext false
        
        try {
            // Create custom chains
            createChains()
            
            // Apply basic blocking rules
            applyBasicRules()
            
            // Apply advanced blocking rules
            applyAdvancedRules()
            
            rulesApplied = true
            true
            
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun clearAllRules(): Boolean = withContext(Dispatchers.IO) {
        if (!rootManager.isRootAvailable()) return@withContext false
        
        try {
            // Flush all chains
            val flushCommands = listOf(
                "$IPTABLES -F",
                "$IP6TABLES -F",
                "$IPTABLES -F $ADBLOCK_CHAIN",
                "$IP6TABLES -F $ADBLOCK_CHAIN_V6"
            )
            
            Shell.cmd(flushCommands).exec()
            
            // Delete custom chains
            val deleteCommands = listOf(
                "$IPTABLES -X $ADBLOCK_CHAIN",
                "$IP6TABLES -X $ADBLOCK_CHAIN_V6"
            )
            
            Shell.cmd(deleteCommands).exec()
            
            rulesApplied = false
            true
            
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private suspend fun createChains(): Boolean = withContext(Dispatchers.IO) {
        try {
            val commands = listOf(
                // Create IPv4 chain
                "$IPTABLES -N $ADBLOCK_CHAIN",
                "$IPTABLES -I OUTPUT -j $ADBLOCK_CHAIN",
                
                // Create IPv6 chain
                "$IP6TABLES -N $ADBLOCK_CHAIN_V6",
                "$IP6TABLES -I OUTPUT -j $ADBLOCK_CHAIN_V6"
            )
            
            val result = Shell.cmd(commands).exec()
            result.isSuccess
            
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private suspend fun applyBasicRules(): Boolean = withContext(Dispatchers.IO) {
        try {
            val rules = mutableListOf<String>()
            
            // Block null route and private networks
            AD_IP_RANGES.forEach { range ->
                rules.add("$IPTABLES -A $ADBLOCK_CHAIN -d $range -j REJECT")
            }
            
            // Block common ad ports on known ad servers
            AD_DOMAINS.forEach { domain ->
                AD_PORTS.forEach { port ->
                    rules.add("$IPTABLES -A $ADBLOCK_CHAIN -d $domain -p tcp --dport $port -j REJECT")
                    rules.add("$IPTABLES -A $ADBLOCK_CHAIN -d $domain -p udp --dport $port -j REJECT")
                }
            }
            
            // Apply same rules for IPv6
            AD_DOMAINS.forEach { domain ->
                AD_PORTS.forEach { port ->
                    rules.add("$IP6TABLES -A $ADBLOCK_CHAIN_V6 -d $domain -p tcp --dport $port -j REJECT")
                    rules.add("$IP6TABLES -A $ADBLOCK_CHAIN_V6 -d $domain -p udp --dport $port -j REJECT")
                }
            }
            
            val result = Shell.cmd(rules).exec()
            result.isSuccess
            
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private suspend fun applyAdvancedRules(): Boolean = withContext(Dispatchers.IO) {
        try {
            val rules = mutableListOf<String>()
            
            // Block HTTP/HTTPS to known ad networks by string matching
            val adKeywords = listOf(
                "doubleclick",
                "googlesyndication",
                "googleads",
                "adsystem",
                "adserver",
                "advertising",
                "analytics",
                "tracker",
                "telemetry"
            )
            
            adKeywords.forEach { keyword ->
                // Block HTTP requests containing ad keywords
                rules.add("$IPTABLES -A $ADBLOCK_CHAIN -p tcp --dport 80 -m string --string \"$keyword\" --algo bm -j REJECT")
                rules.add("$IP6TABLES -A $ADBLOCK_CHAIN_V6 -p tcp --dport 80 -m string --string \"$keyword\" --algo bm -j REJECT")
                
                // Block HTTPS requests containing ad keywords (SNI filtering)
                rules.add("$IPTABLES -A $ADBLOCK_CHAIN -p tcp --dport 443 -m string --string \"$keyword\" --algo bm -j REJECT")
                rules.add("$IP6TABLES -A $ADLOCK_CHAIN_V6 -p tcp --dport 443 -m string --string \"$keyword\" --algo bm -j REJECT")
            }
            
            // Block user-agents commonly used by ad systems
            val adUserAgents = listOf(
                "AdsBot-Google",
                "Googlebot-Image",
                "Mediapartners-Google",
                "facebookexternalhit"
            )
            
            adUserAgents.forEach { userAgent ->
                rules.add("$IPTABLES -A $ADBLOCK_CHAIN -p tcp --dport 80 -m string --string \"$userAgent\" --algo bm -j REJECT")
                rules.add("$IP6TABLES -A $ADBLOCK_CHAIN_V6 -p tcp --dport 80 -m string --string \"$userAgent\" --algo bm -j REJECT")
            }
            
            // Block specific YouTube ad endpoints
            val youtubeAdEndpoints = listOf(
                "youtube.com/api/stats/ads",
                "youtube.com/get_video_info",
                "googlevideo.com/videoplayback",
                "youtube.com/ptracking"
            )
            
            youtubeAdEndpoints.forEach { endpoint ->
                rules.add("$IPTABLES -A $ADBLOCK_CHAIN -p tcp --dport 443 -m string --string \"$endpoint\" --algo bm -j REJECT")
                rules.add("$IP6TABLES -A $ADBLOCK_CHAIN_V6 -p tcp --dport 443 -m string --string \"$endpoint\" --algo bm -j REJECT")
            }
            
            // Allow loopback and local traffic (important for system functionality)
            val allowRules = listOf(
                "$IPTABLES -A $ADBLOCK_CHAIN -d 127.0.0.0/8 -j ACCEPT",
                "$IPTABLES -A $ADBLOCK_CHAIN -d 192.168.0.0/16 -j ACCEPT",
                "$IPTABLES -A $ADBLOCK_CHAIN -d 10.0.0.0/8 -j ACCEPT",
                "$IPTABLES -A $ADBLOCK_CHAIN -d 172.16.0.0/12 -j ACCEPT",
                "$IP6TABLES -A $ADBLOCK_CHAIN_V6 -d ::1/128 -j ACCEPT",
                "$IP6TABLES -A $ADBLOCK_CHAIN_V6 -d fc00::/7 -j ACCEPT"
            )
            
            rules.addAll(allowRules)
            
            val result = Shell.cmd(rules).exec()
            result.isSuccess
            
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun addDomainRule(domain: String, action: String = "REJECT"): Boolean = withContext(Dispatchers.IO) {
        if (!rootManager.isRootAvailable()) return@withContext false
        
        try {
            val rules = listOf(
                "$IPTABLES -A $ADBLOCK_CHAIN -d $domain -j $action",
                "$IP6TABLES -A $ADBLOCK_CHAIN_V6 -d $domain -j $action"
            )
            
            val result = Shell.cmd(rules).exec()
            result.isSuccess
            
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun removeDomainRule(domain: String): Boolean = withContext(Dispatchers.IO) {
        if (!rootManager.isRootAvailable()) return@withContext false
        
        try {
            val rules = listOf(
                "$IPTABLES -D $ADBLOCK_CHAIN -d $domain -j REJECT",
                "$IP6TABLES -D $ADBLOCK_CHAIN_V6 -d $domain -j REJECT"
            )
            
            val result = Shell.cmd(rules).exec()
            result.isSuccess
            
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun addAppBlockingRule(uid: Int, action: String = "REJECT"): Boolean = withContext(Dispatchers.IO) {
        if (!rootManager.isRootAvailable()) return@withContext false
        
        try {
            val rules = listOf(
                "$IPTABLES -A OUTPUT -m owner --uid-owner $uid -j $action",
                "$IP6TABLES -A OUTPUT -m owner --uid-owner $uid -j $action"
            )
            
            val result = Shell.cmd(rules).exec()
            result.isSuccess
            
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun removeAppBlockingRule(uid: Int): Boolean = withContext(Dispatchers.IO) {
        if (!rootManager.isRootAvailable()) return@withContext false
        
        try {
            val rules = listOf(
                "$IPTABLES -D OUTPUT -m owner --uid-owner $uid -j REJECT",
                "$IP6TABLES -D OUTPUT -m owner --uid-owner $uid -j REJECT"
            )
            
            val result = Shell.cmd(rules).exec()
            result.isSuccess
            
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun getActiveRules(): List<String> = withContext(Dispatchers.IO) {
        if (!rootManager.isRootAvailable()) return@withContext emptyList()
        
        try {
            val result = Shell.cmd("$IPTABLES -L $ADBLOCK_CHAIN --line-numbers").exec()
            if (result.isSuccess) {
                result.out.filter { it.isNotBlank() }
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun isRuleActive(rule: String): Boolean = withContext(Dispatchers.IO) {
        val activeRules = getActiveRules()
        activeRules.any { it.contains(rule, ignoreCase = true) }
    }

    suspend fun getChainStats(): Map<String, ChainStats> = withContext(Dispatchers.IO) {
        if (!rootManager.isRootAvailable()) return@withContext emptyMap()
        
        try {
            val result = Shell.cmd("$IPTABLES -L $ADBLOCK_CHAIN -v -n").exec()
            if (!result.isSuccess) return@withContext emptyMap()
            
            val stats = mutableMapOf<String, ChainStats>()
            val lines = result.out.filter { it.isNotBlank() }
            
            // Skip header lines
            val dataLines = lines.drop(2)
            
            dataLines.forEach { line ->
                val parts = line.trim().split("\\s+".toRegex())
                if (parts.size >= 8) {
                    val packets = parts[0].toLongOrNull() ?: 0L
                    val bytes = parts[1].toLongOrNull() ?: 0L
                    val target = parts[2]
                    val protocol = parts[3]
                    val source = parts[4]
                    val destination = parts[5]
                    
                    stats[line] = ChainStats(
                        packets = packets,
                        bytes = bytes,
                        target = target,
                        protocol = protocol,
                        source = source,
                        destination = destination
                    )
                }
            }
            
            stats
            
        } catch (e: Exception) {
            e.printStackTrace()
            emptyMap()
        }
    }

    data class ChainStats(
        val packets: Long,
        val bytes: Long,
        val target: String,
        val protocol: String,
        val source: String,
        val destination: String
    )

    fun areRulesApplied(): Boolean = rulesApplied
}
