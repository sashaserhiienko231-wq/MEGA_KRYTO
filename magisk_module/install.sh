##########################################################################################
#
# System AdBlocker Magisk Module Installation Script
#
##########################################################################################

##########################################################################################
# Preparation
##########################################################################################

# Extract utilities
$ZIPFILE -o $ZIPDIR install.sh $TMPDIR 2>/dev/null

# Load utility functions
. $TMPDIR/install.sh

##########################################################################################
# Installation
##########################################################################################

print "- Installing System AdBlocker Magisk Module"

# Check if system is mounted
if ! is_mounted /system; then
  mount_system
fi

# Check if we have root access
if [ "$(id -u)" != "0" ]; then
  abort "!This module requires root access"
fi

# Create module directories
print "- Creating module directories"
mkdir -p $MODPATH/system/bin
mkdir -p $MODPATH/system/etc
mkdir -p $MODPATH/system/xbin
mkdir -p $MODPATH/adblocker

# Copy scripts to module
print "- Installing ad blocking scripts"
cp $ZIPDIR/scripts/enable_adblocking.sh $MODPATH/adblocker/
cp $ZIPDIR/scripts/disable_adblocking.sh $MODPATH/adblocker/
cp $ZIPDIR/scripts/update_blocklists.sh $MODPATH/adblocker/

# Make scripts executable
chmod +x $MODPATH/adblocker/*.sh

# Create system service script
print "- Creating system service"
cat > $MODPATH/adblocker/service.sh << 'EOF'
#!/system/bin/sh

# System AdBlocker Service Script
# This script runs on boot to enable ad blocking

# Wait for system to be ready
sleep 30

# Check if ad blocking is enabled
if [ -f "/data/local/tmp/adblocker/enabled" ]; then
  # Enable ad blocking
  /data/adb/modules/system_adblocker/adblocker/enable_adblocking.sh
fi
EOF

chmod +x $MODPATH/adblocker/service.sh

# Create post-fs-data.sh script
print "- Creating post-fs-data script"
cat > $MODPATH/post-fs-data.sh << 'EOF'
#!/system/bin/sh

# System AdBlocker Post-FS-Data Script
# This script runs after /data is mounted

# Create adblocker directory
mkdir -p /data/local/tmp/adblocker

# Set permissions
chmod 755 /data/local/tmp/adblocker

# Copy scripts to system if they don't exist
if [ ! -f "/data/local/tmp/adblocker/enable_adblocking.sh" ]; then
  cp /data/adb/modules/system_adblocker/adblocker/enable_adblocking.sh /data/local/tmp/adblocker/
  chmod +x /data/local/tmp/adblocker/enable_adblocking.sh
fi

if [ ! -f "/data/local/tmp/adblocker/disable_adblocking.sh" ]; then
  cp /data/adb/modules/system_adblocker/adblocker/disable_adblocking.sh /data/local/tmp/adblocker/
  chmod +x /data/local/tmp/adblocker/disable_adblocking.sh
fi

if [ ! -f "/data/local/tmp/adblocker/update_blocklists.sh" ]; then
  cp /data/adb/modules/system_adblocker/adblocker/update_blocklists.sh /data/local/tmp/adblocker/
  chmod +x /data/local/tmp/adblocker/update_blocklists.sh
fi
EOF

chmod +x $MODPATH/post-fs-data.sh

# Create service.sh script
print "- Creating service script"
cat > $MODPATH/service.sh << 'EOF'
#!/system/bin/sh

# System AdBlocker Service Script
# This script runs on boot

# Wait for system to be ready
sleep 60

# Check if ad blocking should be enabled
if [ -f "/data/local/tmp/adblocker/enabled" ]; then
  # Enable ad blocking
  /data/local/tmp/adblocker/enable_adblocking.sh
fi
EOF

chmod +x $MODPATH/service.sh

# Create uninstall script
print "- Creating uninstall script"
cat > $MODPATH/uninstall.sh << 'EOF'
#!/system/bin/sh

# System AdBlocker Uninstall Script

# Disable ad blocking
if [ -f "/data/local/tmp/adblocker/enable_adblocking.sh" ]; then
  /data/local/tmp/adblocker/disable_adblocking.sh
fi

# Remove adblocker directory
rm -rf /data/local/tmp/adblocker

# Restore original hosts file
if [ -f "/system/etc/hosts.backup" ]; then
  mount -o rw,remount /system
  cp /system/etc/hosts.backup /system/etc/hosts
  chmod 644 /system/etc/hosts
  chown root:root /system/etc/hosts
  mount -o ro,remount /system
fi

# Clear iptables rules
iptables -D OUTPUT -j ADBLOCK 2>/dev/null
iptables -F ADBLOCK 2>/dev/null
iptables -X ADBLOCK 2>/dev/null

ip6tables -D OUTPUT -j ADBLOCK_V6 2>/dev/null
ip6tables -F ADBLOCK_V6 2>/dev/null
ip6tables -X ADBLOCK_V6 2>/dev/null

echo "System AdBlocker uninstalled successfully"
EOF

chmod +x $MODPATH/uninstall.sh

# Create README file
print "- Creating README"
cat > $MODPATH/README.md << 'EOF'
# System AdBlocker Magisk Module

This module provides system-wide ad blocking for rooted Android devices.

## Features

- System-wide ad blocking via hosts file modification
- iptables rules for advanced filtering
- Automatic blocking on boot
- Easy enable/disable functionality
- YouTube ad blocking
- DNS override support

## Usage

### Enable Ad Blocking
```sh
/data/local/tmp/adblocker/enable_adblocking.sh
```

### Disable Ad Blocking
```sh
/data/local/tmp/adblocker/disable_adblocking.sh
```

### Update Blocklists
```sh
/data/local/tmp/adblocker/update_blocklists.sh
```

## Files

- `/data/local/tmp/adblocker/` - Main adblocker directory
- `/data/local/tmp/adblocker/enable_adblocking.sh` - Enable script
- `/data/local/tmp/adblocker/disable_adblocking.sh` - Disable script
- `/data/local/tmp/adblocker/update_blocklists.sh` - Update script
- `/system/etc/hosts.backup` - Original hosts file backup

## Logs

- `/data/local/tmp/adblocker/enable.log` - Enable log
- `/data/local/tmp/adblocker/disable.log` - Disable log
- `/data/local/tmp/adblocker/update.log` - Update log

## Notes

- This module requires root access
- System reboot may be required for full effectiveness
- Original hosts file is backed up before modification
- All changes are reversible through the disable script

## Support

For issues and support, please check the System AdBlocker app.
EOF

# Set permissions
print "- Setting permissions"
chmod -R 755 $MODPATH/adblocker
chmod 644 $MODPATH/README.md

##########################################################################################
# Finalization
##########################################################################################

print "- Installation completed successfully"
print "- Reboot to activate the module"
print "- Use the System AdBlocker app to control ad blocking"

# Mark as installed
touch $MODPATH/.installed

##########################################################################################
# Cleanup
##########################################################################################

# Clean up temporary files
rm -rf $TMPDIR
