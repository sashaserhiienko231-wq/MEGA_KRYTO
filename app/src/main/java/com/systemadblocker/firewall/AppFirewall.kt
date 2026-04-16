package com.systemadblocker.firewall

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import com.github.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AppFirewall(private val context: Context) {

    companion object {
        private const val TAG = "AppFirewall"
        private const val IPTABLES = "iptables"
        private const val IP6TABLES = "ip6tables"
        private const val FIREWALL_CHAIN = "APP_FIREWALL"
        private const val FIREWALL_CHAIN_V6 = "APP_FIREWALL_V6"
    }

    private val packageManager = context.packageManager

    data class AppInfo(
        val packageName: String,
        val label: String,
        val uid: Int,
        val isSystemApp: Boolean,
        val hasInternet: Boolean,
        val isBlocked: Boolean
    )

    data class FirewallRule(
        val uid: Int,
        val packageName: String,
        val blockWifi: Boolean = false,
        val blockMobile: Boolean = false,
        val blockAll: Boolean = false
    )

    suspend fun getAllApps(): List<AppInfo> = withContext(Dispatchers.IO) {
        try {
            val installedApps = packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
            val firewallRules = getActiveFirewallRules()
            
            installedApps.map { appInfo ->
                val uid = appInfo.uid
                val packageName = appInfo.packageName
                val label = packageManager.getApplicationLabel(appInfo).toString()
                val isSystemApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val hasInternet = hasInternetPermission(appInfo)
                val isBlocked = firewallRules.any { it.uid == uid && it.blockAll }
                
                AppInfo(
                    packageName = packageName,
                    label = label,
                    uid = uid,
                    isSystemApp = isSystemApp,
                    hasInternet = hasInternet,
                    isBlocked = isBlocked
                )
            }.sortedBy { it.label.lowercase() }
            
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun getAppsRequiringInternet(): List<AppInfo> = withContext(Dispatchers.IO) {
        getAllApps().filter { it.hasInternet && !it.isSystemApp }
    }

    private fun hasInternetPermission(appInfo: ApplicationInfo): Boolean {
        return try {
            val packageInfo = packageManager.getPackageInfo(
                appInfo.packageName,
                PackageManager.GET_PERMISSIONS
            )
            packageInfo.requestedPermissions?.any { permission ->
                permission == "android.permission.INTERNET"
            } ?: false
        } catch (e: Exception) {
            false
        }
    }

    suspend fun blockAppInternet(packageName: String, blockWifi: Boolean = true, blockMobile: Boolean = true): Boolean = withContext(Dispatchers.IO) {
        try {
            val appInfo = packageManager.getApplicationInfo(packageName, PackageManager.GET_META_DATA)
            val uid = appInfo.uid
            
            return@withContext if (blockWifi && blockMobile) {
                blockAllInternet(uid)
            } else {
                blockSelectiveInternet(uid, blockWifi, blockMobile)
            }
            
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun unblockAppInternet(packageName: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val appInfo = packageManager.getApplicationInfo(packageName, PackageManager.GET_META_DATA)
            val uid = appInfo.uid
            
            return@withContext unblockAllInternet(uid)
            
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private suspend fun blockAllInternet(uid: Int): Boolean {
        try {
            val commands = listOf(
                "$IPTABLES -I OUTPUT -m owner --uid-owner $uid -j REJECT",
                "$IP6TABLES -I OUTPUT -m owner --uid-owner $uid -j REJECT"
            )
            
            val result = Shell.cmd(commands).exec()
            return result.isSuccess
            
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private suspend fun blockSelectiveInternet(uid: Int, blockWifi: Boolean, blockMobile: Boolean): Boolean {
        try {
            val commands = mutableListOf<String>()
            
            if (blockWifi) {
                commands.addAll(listOf(
                    "$IPTABLES -I OUTPUT -m owner --uid-owner $uid -m wifi --j REJECT",
                    "$IP6TABLES -I OUTPUT -m owner --uid-owner $uid -m wifi --j REJECT"
                ))
            }
            
            if (blockMobile) {
                commands.addAll(listOf(
                    "$IPTABLES -I OUTPUT -m owner --uid-owner $uid -m mobile --j REJECT",
                    "$IP6TABLES -I OUTPUT -m owner --uid-owner $uid -m mobile --j REJECT"
                ))
            }
            
            val result = Shell.cmd(commands).exec()
            return result.isSuccess
            
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private suspend fun unblockAllInternet(uid: Int): Boolean {
        try {
            val commands = listOf(
                "$IPTABLES -D OUTPUT -m owner --uid-owner $uid -j REJECT",
                "$IP6TABLES -D OUTPUT -m owner --uid-owner $uid -j REJECT"
            )
            
            val result = Shell.cmd(commands).exec()
            return result.isSuccess
            
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun getActiveFirewallRules(): List<FirewallRule> = withContext(Dispatchers.IO) {
        try {
            val result = Shell.cmd("$IPTABLES -L OUTPUT --line-numbers").exec()
            if (!result.isSuccess) return@withContext emptyList()
            
            val rules = mutableListOf<FirewallRule>()
            val lines = result.out.filter { it.isNotBlank() }
            
            lines.forEach { line ->
                if (line.contains("owner") && line.contains("uid-owner")) {
                    val uidMatch = Regex("uid-owner (\\d+)").find(line)
                    val uid = uidMatch?.groupValues?.get(1)?.toIntOrNull()
                    
                    if (uid != null) {
                        // Find package name for this UID
                        val packageName = getPackageNameByUid(uid)
                        
                        rules.add(
                            FirewallRule(
                                uid = uid,
                                packageName = packageName ?: "unknown",
                                blockAll = line.contains("REJECT")
                            )
                        )
                    }
                }
            }
            
            rules.distinctBy { it.uid }
            
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    private suspend fun getPackageNameByUid(uid: Int): String? = withContext(Dispatchers.IO) {
        try {
            val installedApps = packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
            installedApps.find { it.uid == uid }?.packageName
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun isAppBlocked(packageName: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val appInfo = packageManager.getApplicationInfo(packageName, PackageManager.GET_META_DATA)
            val uid = appInfo.uid
            
            val result = Shell.cmd("$IPTABLES -L OUTPUT | grep \"uid-owner $uid\"").exec()
            result.isSuccess && result.out.isNotEmpty()
            
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun clearAllFirewallRules(): Boolean = withContext(Dispatchers.IO) {
        try {
            val commands = listOf(
                "$IPTABLES -F OUTPUT",
                "$IP6TABLES -F OUTPUT"
            )
            
            val result = Shell.cmd(commands).exec()
            result.isSuccess
            
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun createAppFirewallChain(): Boolean = withContext(Dispatchers.IO) {
        try {
            val commands = listOf(
                "$IPTABLES -N $FIREWALL_CHAIN",
                "$IPTABLES -I OUTPUT -j $FIREWALL_CHAIN",
                "$IP6TABLES -N $FIREWALL_CHAIN_V6",
                "$IP6TABLES -I OUTPUT -j $FIREWALL_CHAIN_V6"
            )
            
            val result = Shell.cmd(commands).exec()
            result.isSuccess
            
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun deleteAppFirewallChain(): Boolean = withContext(Dispatchers.IO) {
        try {
            val commands = listOf(
                "$IPTABLES -F $FIREWALL_CHAIN",
                "$IP6TABLES -F $FIREWALL_CHAIN_V6",
                "$IPTABLES -D OUTPUT -j $FIREWALL_CHAIN",
                "$IP6TABLES -D OUTPUT -j $FIREWALL_CHAIN_V6",
                "$IPTABLES -X $FIREWALL_CHAIN",
                "$IP6TABLES -X $FIREWALL_CHAIN_V6"
            )
            
            val result = Shell.cmd(commands).exec()
            result.isSuccess
            
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun getFirewallStats(): Map<String, Long> = withContext(Dispatchers.IO) {
        try {
            val result = Shell.cmd("$IPTABLES -L OUTPUT -v -n").exec()
            if (!result.isSuccess) return@withContext emptyMap()
            
            val stats = mutableMapOf<String, Long>()
            val lines = result.out.filter { it.isNotBlank() }
            
            lines.forEach { line ->
                if (line.contains("owner") && line.contains("uid-owner")) {
                    val uidMatch = Regex("uid-owner (\\d+)").find(line)
                    val uid = uidMatch?.groupValues?.get(1)
                    
                    if (uid != null) {
                        val parts = line.trim().split("\\s+".toRegex())
                        if (parts.isNotEmpty()) {
                            val packets = parts[0].toLongOrNull() ?: 0L
                            stats["uid_$uid"] = packets
                        }
                    }
                }
            }
            
            stats
            
        } catch (e: Exception) {
            e.printStackTrace()
            emptyMap()
        }
    }
}
