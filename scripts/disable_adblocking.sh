#!/system/bin/sh

# System AdBlocker - Disable Ad Blocking Script
# This script disables system-wide ad blocking by restoring original files and clearing iptables rules

LOG_TAG="SystemAdBlocker"
LOG_FILE="/data/local/tmp/adblocker/disable.log"

# Create log directory
mkdir -p /data/local/tmp/adblocker

# Function to log messages
log_message() {
    echo "$(date '+%Y-%m-%d %H:%M:%S') - $1" >> "$LOG_FILE"
    log -t "$LOG_TAG" "$1"
}

# Function to check if running as root
check_root() {
    if [ "$(id -u)" != "0" ]; then
        log_message "ERROR: This script must be run as root"
        exit 1
    fi
}

# Function to mount system as read-write
mount_system_rw() {
    log_message "Mounting /system as read-write"
    mount -o rw,remount /system
    if [ $? -ne 0 ]; then
        log_message "ERROR: Failed to mount /system as read-write"
        exit 1
    fi
}

# Function to mount system as read-only
mount_system_ro() {
    log_message "Mounting /system as read-only"
    mount -o ro,remount /system
}

# Function to restore original hosts file
restore_hosts() {
    log_message "Restoring original hosts file"
    
    if [ -f "/system/etc/hosts.backup" ]; then
        cp /system/etc/hosts.backup /system/etc/hosts
        if [ $? -eq 0 ]; then
            log_message "Original hosts file restored successfully"
            
            # Set proper permissions
            chmod 644 /system/etc/hosts
            chown root:root /system/etc/hosts
            
            return 0
        else
            log_message "ERROR: Failed to restore original hosts file"
            return 1
        fi
    else
        log_message "WARNING: No backup hosts file found, creating default"
        # Create default hosts file
        cat > /system/etc/hosts << 'EOF'
127.0.0.1       localhost
::1             localhost
127.0.1.1       android
EOF
        chmod 644 /system/etc/hosts
        chown root:root /system/etc/hosts
        return 0
    fi
}

# Function to clear iptables rules
clear_iptables() {
    log_message "Clearing iptables rules"
    
    # Remove custom chain if it exists
    iptables -D OUTPUT -j ADBLOCK 2>/dev/null
    iptables -F ADBLOCK 2>/dev/null
    iptables -X ADBLOCK 2>/dev/null
    
    # Clear any remaining ad blocking rules
    iptables -D OUTPUT -p tcp --dport 80 -m string --string "doubleclick" --algo bm -j REJECT 2>/dev/null
    iptables -D OUTPUT -p tcp --dport 443 -m string --string "doubleclick" --algo bm -j REJECT 2>/dev/null
    iptables -D OUTPUT -p tcp --dport 80 -m string --string "googlesyndication" --algo bm -j REJECT 2>/dev/null
    iptables -D OUTPUT -p tcp --dport 443 -m string --string "googlesyndication" --algo bm -j REJECT 2>/dev/null
    iptables -D OUTPUT -p tcp --dport 80 -m string --string "googleads" --algo bm -j REJECT 2>/dev/null
    iptables -D OUTPUT -p tcp --dport 443 -m string --string "googleads" --algo bm -j REJECT 2>/dev/null
    iptables -D OUTPUT -p tcp --dport 80 -m string --string "google-analytics" --algo bm -j REJECT 2>/dev/null
    iptables -D OUTPUT -p tcp --dport 443 -m string --string "google-analytics" --algo bm -j REJECT 2>/dev/null
    iptables -D OUTPUT -p tcp --dport 80 -m string --string "facebook.com" --algo bm -j REJECT 2>/dev/null
    iptables -D OUTPUT -p tcp --dport 443 -m string --string "facebook.com" --algo bm -j REJECT 2>/dev/null
    
    # Clear YouTube ad blocking rules
    iptables -D OUTPUT -p tcp --dport 443 -m string --string "youtube.com/api/stats/ads" --algo bm -j REJECT 2>/dev/null
    iptables -D OUTPUT -p tcp --dport 443 -m string --string "youtube.com/ptracking" --algo bm -j REJECT 2>/dev/null
    iptables -D OUTPUT -p tcp --dport 443 -m string --string "googlevideo.com" --algo bm -j REJECT 2>/dev/null
    
    log_message "iptables rules cleared"
}

# Function to clear IPv6 iptables rules
clear_ip6tables() {
    log_message "Clearing IPv6 iptables rules"
    
    # Remove custom chain if it exists
    ip6tables -D OUTPUT -j ADBLOCK_V6 2>/dev/null
    ip6tables -F ADBLOCK_V6 2>/dev/null
    ip6tables -X ADBLOCK_V6 2>/dev/null
    
    # Clear any remaining ad blocking rules
    ip6tables -D OUTPUT -p tcp --dport 80 -m string --string "doubleclick" --algo bm -j REJECT 2>/dev/null
    ip6tables -D OUTPUT -p tcp --dport 443 -m string --string "doubleclick" --algo bm -j REJECT 2>/dev/null
    ip6tables -D OUTPUT -p tcp --dport 80 -m string --string "googlesyndication" --algo bm -j REJECT 2>/dev/null
    ip6tables -D OUTPUT -p tcp --dport 443 -m string --string "googlesyndication" --algo bm -j REJECT 2>/dev/null
    ip6tables -D OUTPUT -p tcp --dport 80 -m string --string "googleads" --algo bm -j REJECT 2>/dev/null
    ip6tables -D OUTPUT -p tcp --dport 443 -m string --string "googleads" --algo bm -j REJECT 2>/dev/null
    ip6tables -D OUTPUT -p tcp --dport 80 -m string --string "google-analytics" --algo bm -j REJECT 2>/dev/null
    ip6tables -D OUTPUT -p tcp --dport 443 -m string --string "google-analytics" --algo bm -j REJECT 2>/dev/null
    ip6tables -D OUTPUT -p tcp --dport 80 -m string --string "facebook.com" --algo bm -j REJECT 2>/dev/null
    ip6tables -D OUTPUT -p tcp --dport 443 -m string --string "facebook.com" --algo bm -j REJECT 2>/dev/null
    
    # Clear YouTube ad blocking rules
    ip6tables -D OUTPUT -p tcp --dport 443 -m string --string "youtube.com/api/stats/ads" --algo bm -j REJECT 2>/dev/null
    ip6tables -D OUTPUT -p tcp --dport 443 -m string --string "youtube.com/ptracking" --algo bm -j REJECT 2>/dev/null
    ip6tables -D OUTPUT -p tcp --dport 443 -m string --string "googlevideo.com" --algo bm -j REJECT 2>/dev/null
    
    log_message "IPv6 iptables rules cleared"
}

# Function to clear DNS override
clear_dns_override() {
    log_message "Clearing DNS override"
    
    # Reset DNS settings to defaults
    setprop net.dns1 ""
    setprop net.dns2 ""
    setprop net.dns1 ""
    setprop net.dns2 ""
    
    log_message "DNS override cleared"
}

# Function to cleanup temporary files
cleanup_temp_files() {
    log_message "Cleaning up temporary files"
    
    # Remove temporary hosts file
    rm -f /data/local/tmp/adblocker/hosts.adblock
    
    # Remove iptables rules files
    rm -f /data/local/tmp/adblocker/iptables.rules
    rm -f /data/local/tmp/adblocker/ip6tables.rules
    
    # Remove blocklist files
    rm -f /data/local/tmp/adblocker/blocklist.hosts
    
    log_message "Temporary files cleaned up"
}

# Function to reset DNS cache
reset_dns_cache() {
    log_message "Resetting DNS cache"
    
    # Flush DNS cache
    ndc flushcache
    ndc resolver flushnet default
    
    log_message "DNS cache reset"
}

# Main execution
main() {
    log_message "Starting ad blocking disable process"
    
    check_root
    mount_system_rw
    
    # Restore original hosts file
    if ! restore_hosts; then
        mount_system_ro
        exit 1
    fi
    
    # Clear iptables rules
    clear_iptables
    clear_ip6tables
    
    # Clear DNS override
    clear_dns_override
    
    # Reset DNS cache
    reset_dns_cache
    
    # Mount system as read-only
    mount_system_ro
    
    # Cleanup temporary files
    cleanup_temp_files
    
    log_message "Ad blocking disabled successfully"
    log_message "System has been restored to original state"
    log_message "Reboot may be required for full effectiveness"
    
    exit 0
}

# Run main function
main
