package com.systemadblocker.service

import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.util.Log
import kotlinx.coroutines.*
import timber.log.Timber
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.nio.channels.DatagramChannel

/**
 * VPN Service for network-level ad blocking
 */
class VPNService : VpnService() {

    companion object {
        private const val TAG = "VPNService"
        private const val VPN_ADDRESS = "10.8.0.2"
        private const val VPN_ROUTE = "0.0.0.0"
        private const val VPN_DNS = "8.8.8.8"
        
        @Volatile
        private var INSTANCE: VPNService? = null
        
        fun getInstance(): VPNService? = INSTANCE
        
        fun isRunning(): Boolean = INSTANCE != null
    }

    private var vpnInterface: ParcelFileDescriptor? = null
    private var vpnJob: Job? = null
    private var datagramChannel: DatagramChannel? = null

    override fun onCreate() {
        super.onCreate()
        INSTANCE = this
        Timber.d("VPNService created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            when (intent?.action) {
                ACTION_START_VPN -> startVPN()
                ACTION_STOP_VPN -> stopVPN()
                else -> startVPN()
            }
        } catch (e: Exception) {
            Timber.e(e, "Error in VPN service onStartCommand")
        }
        
        return START_STICKY
    }

    private fun startVPN() {
        try {
            if (vpnInterface != null) {
                Timber.w("VPN already running")
                return
            }

            vpnJob = CoroutineScope(Dispatchers.IO).launch {
                try {
                    // Build VPN interface
                    val builder = Builder()
                        .setSession("SystemAdBlocker")
                        .addAddress(VPN_ADDRESS, 24)
                        .addRoute(VPN_ROUTE, 0)
                        .addDnsServer(VPN_DNS)
                        .setMtu(1500)
                        .allowFamily(android.net.IPv4Address)
                        .allowFamily(android.net.IPv6Address)

                    vpnInterface = builder.establish()
                    
                    if (vpnInterface != null) {
                        Timber.d("VPN interface established")
                        startVPNTunnel()
                    } else {
                        Timber.e("Failed to establish VPN interface")
                    }
                    
                } catch (e: Exception) {
                    Timber.e(e, "Error starting VPN")
                    stopVPN()
                }
            }
            
        } catch (e: Exception) {
            Timber.e(e, "Error starting VPN service")
        }
    }

    private fun startVPNTunnel() {
        try {
            val vpnInput = FileInputStream(vpnInterface?.fileDescriptor)
            val vpnOutput = FileOutputStream(vpnInterface?.fileDescriptor)
            
            // Simple tunnel implementation
            vpnJob?.launch {
                try {
                    val buffer = ByteArray(32767)
                    while (isActive) {
                        val bytesRead = vpnInput.read(buffer)
                        if (bytesRead > 0) {
                            // Process packet (block ads if needed)
                            vpnOutput.write(buffer, 0, bytesRead)
                        }
                    }
                } catch (e: Exception) {
                    Timber.e(e, "Error in VPN tunnel")
                } finally {
                    vpnInput.close()
                    vpnOutput.close()
                }
            }
            
        } catch (e: Exception) {
            Timber.e(e, "Error starting VPN tunnel")
        }
    }

    private fun stopVPN() {
        try {
            vpnJob?.cancel()
            vpnInterface?.close()
            datagramChannel?.close()
            
            vpnInterface = null
            vpnJob = null
            datagramChannel = null
            
            Timber.d("VPN stopped")
            
        } catch (e: Exception) {
            Timber.e(e, "Error stopping VPN")
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        stopVPN()
        INSTANCE = null
        Timber.d("VPNService destroyed")
    }

    companion object {
        const val ACTION_START_VPN = "com.systemadblocker.START_VPN"
        const val ACTION_STOP_VPN = "com.systemadblocker.STOP_VPN"
    }
}
