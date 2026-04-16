package com.systemadblocker.root

import android.content.Context
import com.github.topjohnwu.superuser.Shell
import com.github.topjohnwu.superuser.io.SuFile
import com.github.topjohnwu.superuser.io.SuFileInputStream
import com.github.topjohnwu.superuser.io.SuFileOutputStream
import com.systemadblocker.R
import com.systemadblocker.utils.PreferencesManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

class RootManager(
    private val context: Context,
    private val preferencesManager: PreferencesManager
) {

    companion object {
        private const val TAG = "RootManager"
        
        // System paths
        private const val SYSTEM_ETC = "/system/etc"
        private const val HOSTS_FILE = "$SYSTEM_ETC/hosts"
        private const val HOSTS_BACKUP = "$SYSTEM_ETC/hosts.backup"
        private const val SYSTEM_BUILD_PROP = "/system/build.prop"
        private const val SYSTEM_BUILD_PROP_BACKUP = "/system/build.prop.backup"
        
        // AdBlocker paths
        private const val ADBLOCKER_DIR = "/data/local/tmp/adblocker"
        private const val BLOCKLIST_FILE = "$ADBLOCKER_DIR/blocklist.hosts"
        private const val SCRIPTS_DIR = "$ADBLOCKER_DIR/scripts"
        private const val IPTABLES_RULES_FILE = "$ADBLOCKER_DIR/iptables.rules"
        
        // Commands
        private const val MOUNT_SYSTEM_RW = "mount -o rw,remount /system"
        private const val MOUNT_SYSTEM_RO = "mount -o ro,remount /system"
        private const val CHMOD_644 = "chmod 644"
        private const val IPTABLES = "iptables"
        private const val IP6TABLES = "ip6tables"
        
        // DNS servers
        private const val ADGUARD_DNS = "94.140.14.14"
        private const val ADGUARD_DNS_BACKUP = "94.140.15.15"
        private const val CLOUDFLARE_FAMILY = "1.1.1.3"
        private const val CLOUDFLARE_FAMILY_BACKUP = "1.0.0.3"
    }

    private var hasRootAccess = false
    private var isSystemMounted = false

    init {
        Shell.enableVerboseLogging = if (com.systemadblocker.BuildConfig.DEBUG) Shell.VERBOSE else Shell.QUIET
    }

    suspend fun checkRootAccess(): Boolean = withContext(Dispatchers.IO) {
        try {
            val result = Shell.cmd("su -c 'echo root_access_granted'").exec()
            hasRootAccess = result.isSuccess && result.out.contains("root_access_granted")
            
            if (hasRootAccess) {
                createAdblockerDirectory()
            }
            
            hasRootAccess
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun mountSystemReadWrite(): Boolean = withContext(Dispatchers.IO) {
        if (!hasRootAccess) return@withContext false
        
        try {
            val result = Shell.cmd(MOUNT_SYSTEM_RW).exec()
            isSystemMounted = result.isSuccess
            
            if (isSystemMounted) {
                // Verify write access
                val testResult = Shell.cmd("test -w $SYSTEM_ETC && echo writable").exec()
                isSystemMounted = testResult.isSuccess && testResult.out.contains("writable")
            }
            
            isSystemMounted
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun mountSystemReadOnly(): Boolean = withContext(Dispatchers.IO) {
        if (!hasRootAccess || !isSystemMounted) return@withContext true
        
        try {
            val result = Shell.cmd(MOUNT_SYSTEM_RO).exec()
            isSystemMounted = !result.isSuccess
            !isSystemMounted
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun backupHostsFile(): Boolean = withContext(Dispatchers.IO) {
        if (!hasRootAccess) return@withContext false
        
        try {
            // Mount system as read-write
            if (!mountSystemReadWrite()) return@withContext false
            
            // Create backup if it doesn't exist
            val backupExists = Shell.cmd("[ -f $HOSTS_BACKUP ]").exec().isSuccess
            
            if (!backupExists) {
                val result = Shell.cmd("cp $HOSTS_FILE $HOSTS_BACKUP").exec()
                if (!result.isSuccess) return@withContext false
            }
            
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        } finally {
            mountSystemReadOnly()
        }
    }

    suspend fun restoreHostsFile(): Boolean = withContext(Dispatchers.IO) {
        if (!hasRootAccess) return@withContext false
        
        try {
            // Mount system as read-write
            if (!mountSystemReadWrite()) return@withContext false
            
            // Check if backup exists
            val backupExists = Shell.cmd("[ -f $HOSTS_BACKUP ]").exec().isSuccess
            if (!backupExists) return@withContext false
            
            // Restore from backup
            val result = Shell.cmd("cp $HOSTS_BACKUP $HOSTS_FILE").exec()
            if (!result.isSuccess) return@withContext false
            
            // Set proper permissions
            Shell.cmd("$CHMOD_644 $HOSTS_FILE").exec()
            
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        } finally {
            mountSystemReadOnly()
        }
    }

    suspend fun updateHostsFile(blocklistContent: String): Boolean = withContext(Dispatchers.IO) {
        if (!hasRootAccess) return@withContext false
        
        try {
            // Mount system as read-write
            if (!mountSystemReadWrite()) return@withContext false
            
            // Create backup first
            if (!backupHostsFile()) return@withContext false
            
            // Write new hosts file
            val hostsFile = SuFile.open(HOSTS_FILE)
            val originalContent = if (hostsFile.exists()) {
                hostsFile.readText()
            } else {
                context.getString(R.string.default_hosts_content)
            }
            
            // Combine original content with blocklist
            val newContent = buildString {
                appendLine("# System AdBlocker Generated Hosts File")
                appendLine("# Generated on: ${System.currentTimeMillis()}")
                appendLine()
                appendLine(originalContent)
                appendLine()
                appendLine("# Ad Blocking Rules")
                appendLine(blocklistContent)
            }
            
            hostsFile.writeText(newContent)
            
            // Set proper permissions
            Shell.cmd("$CHMOD_644 $HOSTS_FILE").exec()
            
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        } finally {
            mountSystemReadOnly()
        }
    }

    suspend fun applyIptablesRules(rules: List<String>): Boolean = withContext(Dispatchers.IO) {
        if (!hasRootAccess) return@withContext false
        
        try {
            // Clear existing rules first
            Shell.cmd("$IPTABLES -F OUTPUT").exec()
            Shell.cmd("$IP6TABLES -F OUTPUT").exec()
            
            // Apply new rules
            val allRules = mutableListOf<String>()
            
            // Add IPv4 rules
            rules.forEach { rule ->
                allRules.add("$IPTABLES $rule")
            }
            
            // Add IPv6 rules
            rules.forEach { rule ->
                allRules.add("$IP6TABLES $rule")
            }
            
            // Execute all rules
            val result = Shell.cmd(allRules).exec()
            
            // Save rules for persistence
            if (result.isSuccess) {
                val rulesContent = allRules.joinToString("\n")
                val rulesFile = SuFile.open(IPTABLES_RULES_FILE)
                rulesFile.writeText(rulesContent)
            }
            
            result.isSuccess
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun clearIptablesRules(): Boolean = withContext(Dispatchers.IO) {
        if (!hasRootAccess) return@withContext false
        
        try {
            // Clear all rules
            val result = Shell.cmd(listOf(
                "$IPTABLES -F OUTPUT",
                "$IP6TABLES -F OUTPUT"
            )).exec()
            
            // Remove rules file
            SuFile.open(IPTABLES_RULES_FILE).delete()
            
            result.isSuccess
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun setDnsOverride(dnsServers: List<String>): Boolean = withContext(Dispatchers.IO) {
        if (!hasRootAccess) return@withContext false
        
        try {
            // This would typically require modifying system properties
            // or using specific commands based on the Android version
            val commands = mutableListOf<String>()
            
            dnsServers.forEach { dns ->
                commands.add("setprop net.dns1 $dns")
            }
            
            if (dnsServers.size > 1) {
                commands.add("setprop net.dns2 ${dnsServers[1]}")
            }
            
            val result = Shell.cmd(commands).exec()
            result.isSuccess
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun enableAdBlocking(): Boolean = withContext(Dispatchers.IO) {
        if (!hasRootAccess) return@withContext false
        
        try {
            var success = true
            
            // Backup original hosts file
            success = backupHostsFile() && success
            
            // Apply iptables rules for additional blocking
            val basicRules = listOf(
                "-A OUTPUT -d 0.0.0.0/8 -j REJECT",
                "-A OUTPUT -d 127.0.0.0/8 -j REJECT",
                "-A OUTPUT -p tcp --dport 80 -j DROP",
                "-A OUTPUT -p tcp --dport 443 -j DROP"
            )
            success = applyIptablesRules(basicRules) && success
            
            if (success) {
                preferencesManager.setAdBlockingEnabled(true)
            }
            
            success
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun disableAdBlocking(): Boolean = withContext(Dispatchers.IO) {
        if (!hasRootAccess) return@withContext false
        
        try {
            var success = true
            
            // Restore original hosts file
            success = restoreHostsFile() && success
            
            // Clear iptables rules
            success = clearIptablesRules() && success
            
            // Reset DNS
            success = setDnsOverride(listOf()) && success
            
            if (success) {
                preferencesManager.setAdBlockingEnabled(false)
            }
            
            success
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun restoreAdBlockingState(): Boolean = withContext(Dispatchers.IO) {
        if (!hasRootAccess || !preferencesManager.isAdBlockingEnabled()) {
            return@withContext false
        }
        
        try {
            // Restore iptables rules if they exist
            val rulesFile = SuFile.open(IPTABLES_RULES_FILE)
            if (rulesFile.exists()) {
                val rules = rulesFile.readText().lines().filter { it.isNotBlank() }
                applyIptablesRules(rules)
            }
            
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private suspend fun createAdblockerDirectory(): Boolean = withContext(Dispatchers.IO) {
        try {
            val result = Shell.cmd("mkdir -p $ADBLOCKER_DIR $SCRIPTS_DIR").exec()
            result.isSuccess
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun isRootAvailable(): Boolean = hasRootAccess

    fun isSystemMounted(): Boolean = isSystemMounted

    suspend fun getSystemInfo(): Map<String, String> = withContext(Dispatchers.IO) {
        if (!hasRootAccess) return@withContext emptyMap()
        
        try {
            val commands = listOf(
                "getprop ro.product.model",
                "getprop ro.build.version.release",
                "getprop ro.build.version.sdk",
                "cat /proc/version"
            )
            
            val result = Shell.cmd(commands).exec()
            if (!result.isSuccess) return@withContext emptyMap()
            
            mapOf(
                "model" to result.out.getOrNull(0) ?: "Unknown",
                "android_version" to result.out.getOrNull(1) ?: "Unknown",
                "sdk_version" to result.out.getOrNull(2) ?: "Unknown",
                "kernel_version" to result.out.getOrNull(3) ?: "Unknown"
            )
        } catch (e: Exception) {
            e.printStackTrace()
            emptyMap()
        }
    }
}
