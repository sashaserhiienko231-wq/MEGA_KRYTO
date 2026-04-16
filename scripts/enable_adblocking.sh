#!/system/bin/sh

# System AdBlocker - Enable Ad Blocking Script
# This script enables system-wide ad blocking by modifying system files and iptables rules

LOG_TAG="SystemAdBlocker"
LOG_FILE="/data/local/tmp/adblocker/enable.log"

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

# Function to backup original hosts file
backup_hosts() {
    log_message "Backing up original hosts file"
    
    if [ ! -f "/system/etc/hosts.backup" ]; then
        cp /system/etc/hosts /system/etc/hosts.backup
        if [ $? -eq 0 ]; then
            log_message "Hosts file backup created successfully"
        else
            log_message "ERROR: Failed to create hosts file backup"
            return 1
        fi
    else
        log_message "Hosts file backup already exists"
    fi
}

# Function to create ad blocking hosts file
create_adblock_hosts() {
    log_message "Creating ad blocking hosts file"
    
    ADBLOCK_HOSTS="/data/local/tmp/adblocker/hosts.adblock"
    
    # Create ad blocking hosts file
    cat > "$ADBLOCK_HOSTS" << 'EOF'
# System AdBlocker Generated Hosts File
# This file contains ad and tracking domains that will be blocked
# Generated on: $(date)

# Redirect ad domains to localhost
0.0.0.0 doubleclick.net
0.0.0.0 googleadservices.com
0.0.0.0 googlesyndication.com
0.0.0.0 google-analytics.com
0.0.0.0 googletagmanager.com
0.0.0.0 googletagservices.com
0.0.0.0 googleads.g.doubleclick.net
0.0.0.0 adservice.google.com
0.0.0.0 facebook.com
0.0.0.0 connect.facebook.net
0.0.0.0 www.facebook.com
0.0.0.0 static.xx.fbcdn.net
0.0.0.0 scontent.cdninstagram.com
0.0.0.0 ad.doubleclick.net
0.0.0.0 ads.pinterest.com
0.0.0.0 analytics.twitter.com
0.0.0.0 ads-twitter.com
0.0.0.0 platform.twitter.com
0.0.0.0 syndication.twitter.com
0.0.0.0 www.youtube.com/api/stats/ads
0.0.0.0 www.youtube.com/ptracking
0.0.0.0 www.youtube.com/get_video_info
0.0.0.0 googlevideo.com
0.0.0.0 r2---sn-vgqskn76.googlevideo.com
0.0.0.0 r1---sn-vgqskn76.googlevideo.com
0.0.0.0 r3---sn-vgqskn76.googlevideo.com
0.0.0.0 r4---sn-vgqskn76.googlevideo.com
0.0.0.0 r5---sn-vgqskn76.googlevideo.com
0.0.0.0 r6---sn-vgqskn76.googlevideo.com
0.0.0.0 r7---sn-vgqskn76.googlevideo.com
0.0.0.0 r8---sn-vgqskn76.googlevideo.com
0.0.0.0 r9---sn-vgqskn76.googlevideo.com
0.0.0.0 s0.2mdn.net
0.0.0.0 s1.2mdn.net
0.0.0.0 s2.2mdn.net
0.0.0.0 s3.2mdn.net
0.0.0.0 s4.2mdn.net
0.0.0.0 s5.2mdn.net
0.0.0.0 s6.2mdn.net
0.0.0.0 s7.2mdn.net
0.0.0.0 s8.2mdn.net
0.0.0.0 s9.2mdn.net
0.0.0.0 s10.2mdn.net
0.0.0.0 s11.2mdn.net
0.0.0.0 s12.2mdn.net
0.0.0.0 s13.2mdn.net
0.0.0.0 s14.2mdn.net
0.0.0.0 s15.2mdn.net
0.0.0.0 s16.2mdn.net
0.0.0.0 t0.2mdn.net
0.0.0.0 t1.2mdn.net
0.0.0.0 t2.2mdn.net
0.0.0.0 t3.2mdn.net
0.0.0.0 t4.2mdn.net
0.0.0.0 t5.2mdn.net
0.0.0.0 t6.2mdn.net
0.0.0.0 t7.2mdn.net
0.0.0.0 t8.2mdn.net
0.0.0.0 t9.2mdn.net
0.0.0.0 t10.2mdn.net
0.0.0.0 t11.2mdn.net
0.0.0.0 t12.2mdn.net
0.0.0.0 t13.2mdn.net
0.0.0.0 t14.2mdn.net
0.0.0.0 t15.2mdn.net
0.0.0.0 t16.2mdn.net
0.0.0.0 pagead2.googlesyndication.com
0.0.0.0 pagead2.googleadservices.com
0.0.0.0 partner.googleadservices.com
0.0.0.0 googlesyndication.com
0.0.0.0 googleads.g.doubleclick.net
0.0.0.0 ad.google.com
0.0.0.0 adwords.google.com
0.0.0.0 adclick.google.com
0.0.0.0 adservices.google.com
0.0.0.0 adsense.google.com
0.0.0.0 doubleclick.net
0.0.0.0 googleadservices.com
0.0.0.0 googletagmanager.com
0.0.0.0 google-analytics.com
0.0.0.0 analytics.google.com
0.0.0.0 ssl.google-analytics.com
0.0.0.0 youtube.com
0.0.0.0 m.youtube.com
0.0.0.0 www.youtube.com
0.0.0.0 youtubei.googleapis.com
0.0.0.0 youtube.googleapis.com
0.0.0.0 www.youtube-nocookie.com
0.0.0.0 youtube-nocookie.com
0.0.0.0 youtubeeducation.com
0.0.0.0 youtubeembed.com
0.0.0.0 youtubeembedded.com
0.0.0.0 yt.be
0.0.0.0 youtu.be
0.0.0.0 youtube-ui.l.google.com
0.0.0.0 youtubei.l.google.com
0.0.0.0 youtube-profile.google.com
0.0.0.0 youtube-music.l.google.com
0.0.0.0 youtube-mp3.l.google.com
0.0.0.0 youtube-ui.l.google.com
0.0.0.0 youtubei.l.google.com
0.0.0.0 youtube-profile.google.com
0.0.0.0 youtube-music.l.google.com
0.0.0.0 youtube-mp3.l.google.com
0.0.0.0 googlevideo.com
0.0.0.0 r1---sn-vgqskn76.googlevideo.com
0.0.0.0 r2---sn-vgqskn76.googlevideo.com
0.0.0.0 r3---sn-vgqskn76.googlevideo.com
0.0.0.0 r4---sn-vgqskn76.googlevideo.com
0.0.0.0 r5---sn-vgqskn76.googlevideo.com
0.0.0.0 r6---sn-vgqskn76.googlevideo.com
0.0.0.0 r7---sn-vgqskn76.googlevideo.com
0.0.0.0 r8---sn-vgqskn76.googlevideo.com
0.0.0.0 r9---sn-vgqskn76.googlevideo.com
0.0.0.0 r10---sn-vgqskn76.googlevideo.com
0.0.0.0 r11---sn-vgqskn76.googlevideo.com
0.0.0.0 r12---sn-vgqskn76.googlevideo.com
0.0.0.0 r13---sn-vgqskn76.googlevideo.com
0.0.0.0 r14---sn-vgqskn76.googlevideo.com
0.0.0.0 r15---sn-vgqskn76.googlevideo.com
0.0.0.0 r16---sn-vgqskn76.googlevideo.com
0.0.0.0 r17---sn-vgqskn76.googlevideo.com
0.0.0.0 r18---sn-vgqskn76.googlevideo.com
0.0.0.0 r19---sn-vgqskn76.googlevideo.com
0.0.0.0 r20---sn-vgqskn76.googlevideo.com
0.0.0.0 rr1---sn-vgqskn76.googlevideo.com
0.0.0.0 rr2---sn-vgqskn76.googlevideo.com
0.0.0.0 rr3---sn-vgqskn76.googlevideo.com
0.0.0.0 rr4---sn-vgqskn76.googlevideo.com
0.0.0.0 rr5---sn-vgqskn76.googlevideo.com
0.0.0.0 rr6---sn-vgqskn76.googlevideo.com
0.0.0.0 rr7---sn-vgqskn76.googlevideo.com
0.0.0.0 rr8---sn-vgqskn76.googlevideo.com
0.0.0.0 rr9---sn-vgqskn76.googlevideo.com
0.0.0.0 rr10---sn-vgqskn76.googlevideo.com
0.0.0.0 rr11---sn-vgqskn76.googlevideo.com
0.0.0.0 rr12---sn-vgqskn76.googlevideo.com
0.0.0.0 rr13---sn-vgqskn76.googlevideo.com
0.0.0.0 rr14---sn-vgqskn76.googlevideo.com
0.0.0.0 rr15---sn-vgqskn76.googlevideo.com
0.0.0.0 rr16---sn-vgqskn76.googlevideo.com
0.0.0.0 rr17---sn-vgqskn76.googlevideo.com
0.0.0.0 rr18---sn-vgqskn76.googlevideo.com
0.0.0.0 rr19---sn-vgqskn76.googlevideo.com
0.0.0.0 rr20---sn-vgqskn76.googlevideo.com
0.0.0.0 h1.2mdn.net
0.0.0.0 h2.2mdn.net
0.0.0.0 h3.2mdn.net
0.0.0.0 h4.2mdn.net
0.0.0.0 h5.2mdn.net
0.0.0.0 h6.2mdn.net
0.0.0.0 h7.2mdn.net
0.0.0.0 h8.2mdn.net
0.0.0.0 h9.2mdn.net
0.0.0.0 h10.2mdn.net
0.0.0.0 h11.2mdn.net
0.0.0.0 h12.2mdn.net
0.0.0.0 h13.2mdn.net
0.0.0.0 h14.2mdn.net
0.0.0.0 h15.2mdn.net
0.0.0.0 h16.2mdn.net
0.0.0.0 googleads.g.doubleclick.net
0.0.0.0 googleads3.l.google.com
0.0.0.0 googleads4.l.google.com
0.0.0.0 googleads.g.doubleclick.net
0.0.0.0 googleads15.l.google.com
0.0.0.0 googleads16.l.google.com
0.0.0.0 googleads17.l.google.com
0.0.0.0 googleads18.l.google.com
0.0.0.0 googleads19.l.google.com
0.0.0.0 googleads20.l.google.com
0.0.0.0 ad.google.com
0.0.0.0 adclick.google.com
0.0.0.0 adwords.google.com
0.0.0.0 adservices.google.com
0.0.0.0 adsense.google.com
0.0.0.0 doubleclick.net
0.0.0.0 googleadservices.com
0.0.0.0 googletagmanager.com
0.0.0.0 google-analytics.com
0.0.0.0 analytics.google.com
0.0.0.0 ssl.google-analytics.com
0.0.0.0 googleads.g.doubleclick.net
0.0.0.0 pagead2.googlesyndication.com
0.0.0.0 pagead2.googleadservices.com
0.0.0.0 partner.googleadservices.com
0.0.0.0 googlesyndication.com
0.0.0.0 googleads.g.doubleclick.net
0.0.0.0 ad.google.com
0.0.0.0 adclick.google.com
0.0.0.0 adwords.google.com
0.0.0.0 adservices.google.com
0.0.0.0 adsense.google.com
0.0.0.0 doubleclick.net
0.0.0.0 googleadservices.com
0.0.0.0 googletagmanager.com
0.0.0.0 google-analytics.com
0.0.0.0 analytics.google.com
0.0.0.0 ssl.google-analytics.com
0.0.0.0 googleads.g.doubleclick.net
0.0.0.0 pagead2.googlesyndication.com
0.0.0.0 pagead2.googleadservices.com
0.0.0.0 partner.googleadservices.com
0.0.0.0 googlesyndication.com
0.0.0.0 googleads.g.doubleclick.net
0.0.0.0 ad.google.com
0.0.0.0 adclick.google.com
0.0.0.0 adwords.google.com
0.0.0.0 adservices.google.com
0.0.0.0 adsense.google.com
0.0.0.0 doubleclick.net
0.0.0.0 googleadservices.com
0.0.0.0 googletagmanager.com
0.0.0.0 google-analytics.com
0.0.0.0 analytics.google.com
0.0.0.0 ssl.google-analytics.com
EOF

    if [ $? -eq 0 ]; then
        log_message "Ad blocking hosts file created successfully"
        return 0
    else
        log_message "ERROR: Failed to create ad blocking hosts file"
        return 1
    fi
}

# Function to update system hosts file
update_hosts_file() {
    log_message "Updating system hosts file"
    
    # Combine original hosts with ad blocking entries
    cat /system/etc/hosts.backup "$ADBLOCK_HOSTS" > /system/etc/hosts
    
    if [ $? -eq 0 ]; then
        log_message "System hosts file updated successfully"
        
        # Set proper permissions
        chmod 644 /system/etc/hosts
        chown root:root /system/etc/hosts
        
        return 0
    else
        log_message "ERROR: Failed to update system hosts file"
        return 1
    fi
}

# Function to setup iptables rules
setup_iptables() {
    log_message "Setting up iptables rules"
    
    # Create custom chain for ad blocking
    iptables -N ADBLOCK 2>/dev/null
    iptables -I OUTPUT -j ADBLOCK
    
    # Block ad domains by string matching
    iptables -A ADBLOCK -p tcp --dport 80 -m string --string "doubleclick" --algo bm -j REJECT
    iptables -A ADBLOCK -p tcp --dport 443 -m string --string "doubleclick" --algo bm -j REJECT
    iptables -A ADBLOCK -p tcp --dport 80 -m string --string "googlesyndication" --algo bm -j REJECT
    iptables -A ADBLOCK -p tcp --dport 443 -m string --string "googlesyndication" --algo bm -j REJECT
    iptables -A ADBLOCK -p tcp --dport 80 -m string --string "googleads" --algo bm -j REJECT
    iptables -A ADBLOCK -p tcp --dport 443 -m string --string "googleads" --algo bm -j REJECT
    iptables -A ADBLOCK -p tcp --dport 80 -m string --string "google-analytics" --algo bm -j REJECT
    iptables -A ADBLOCK -p tcp --dport 443 -m string --string "google-analytics" --algo bm -j REJECT
    iptables -A ADBLOCK -p tcp --dport 80 -m string --string "facebook.com" --algo bm -j REJECT
    iptables -A ADBLOCK -p tcp --dport 443 -m string --string "facebook.com" --algo bm -j REJECT
    
    # Block YouTube ad endpoints
    iptables -A ADBLOCK -p tcp --dport 443 -m string --string "youtube.com/api/stats/ads" --algo bm -j REJECT
    iptables -A ADBLOCK -p tcp --dport 443 -m string --string "youtube.com/ptracking" --algo bm -j REJECT
    iptables -A ADBLOCK -p tcp --dport 443 -m string --string "googlevideo.com" --algo bm -j REJECT
    
    # Allow localhost and local network
    iptables -A ADBLOCK -d 127.0.0.0/8 -j ACCEPT
    iptables -A ADBLOCK -d 192.168.0.0/16 -j ACCEPT
    iptables -A ADBLOCK -d 10.0.0.0/8 -j ACCEPT
    iptables -A ADBLOCK -d 172.16.0.0/12 -j ACCEPT
    
    log_message "iptables rules applied successfully"
}

# Function to setup IPv6 iptables rules
setup_ip6tables() {
    log_message "Setting up IPv6 iptables rules"
    
    # Create custom chain for ad blocking
    ip6tables -N ADBLOCK_V6 2>/dev/null
    ip6tables -I OUTPUT -j ADBLOCK_V6
    
    # Block ad domains by string matching
    ip6tables -A ADBLOCK_V6 -p tcp --dport 80 -m string --string "doubleclick" --algo bm -j REJECT
    ip6tables -A ADBLOCK_V6 -p tcp --dport 443 -m string --string "doubleclick" --algo bm -j REJECT
    ip6tables -A ADBLOCK_V6 -p tcp --dport 80 -m string --string "googlesyndication" --algo bm -j REJECT
    ip6tables -A ADBLOCK_V6 -p tcp --dport 443 -m string --string "googlesyndication" --algo bm -j REJECT
    ip6tables -A ADBLOCK_V6 -p tcp --dport 80 -m string --string "googleads" --algo bm -j REJECT
    ip6tables -A ADBLOCK_V6 -p tcp --dport 443 -m string --string "googleads" --algo bm -j REJECT
    ip6tables -A ADBLOCK_V6 -p tcp --dport 80 -m string --string "google-analytics" --algo bm -j REJECT
    ip6tables -A ADBLOCK_V6 -p tcp --dport 443 -m string --string "google-analytics" --algo bm -j REJECT
    ip6tables -A ADBLOCK_V6 -p tcp --dport 80 -m string --string "facebook.com" --algo bm -j REJECT
    ip6tables -A ADBLOCK_V6 -p tcp --dport 443 -m string --string "facebook.com" --algo bm -j REJECT
    
    # Block YouTube ad endpoints
    ip6tables -A ADBLOCK_V6 -p tcp --dport 443 -m string --string "youtube.com/api/stats/ads" --algo bm -j REJECT
    ip6tables -A ADBLOCK_V6 -p tcp --dport 443 -m string --string "youtube.com/ptracking" --algo bm -j REJECT
    ip6tables -A ADBLOCK_V6 -p tcp --dport 443 -m string --string "googlevideo.com" --algo bm -j REJECT
    
    # Allow localhost
    ip6tables -A ADBLOCK_V6 -d ::1/128 -j ACCEPT
    ip6tables -A ADBLOCK_V6 -d fc00::/7 -j ACCEPT
    
    log_message "IPv6 iptables rules applied successfully"
}

# Function to save iptables rules
save_iptables_rules() {
    log_message "Saving iptables rules"
    
    # Save rules to file for persistence
    iptables-save > /data/local/tmp/adblocker/iptables.rules
    ip6tables-save > /data/local/tmp/adblocker/ip6tables.rules
    
    log_message "iptables rules saved"
}

# Main execution
main() {
    log_message "Starting ad blocking enable process"
    
    check_root
    mount_system_rw
    
    # Backup original hosts file
    if ! backup_hosts; then
        mount_system_ro
        exit 1
    fi
    
    # Create ad blocking hosts file
    if ! create_adblock_hosts; then
        mount_system_ro
        exit 1
    fi
    
    # Update system hosts file
    if ! update_hosts_file; then
        mount_system_ro
        exit 1
    fi
    
    # Setup iptables rules
    setup_iptables
    setup_ip6tables
    
    # Save iptables rules
    save_iptables_rules
    
    # Mount system as read-only
    mount_system_ro
    
    log_message "Ad blocking enabled successfully"
    log_message "System has been configured to block ads and trackers"
    log_message "Reboot may be required for full effectiveness"
    
    exit 0
}

# Run main function
main
