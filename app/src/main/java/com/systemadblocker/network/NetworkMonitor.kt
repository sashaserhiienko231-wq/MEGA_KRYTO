package com.systemadblocker.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class NetworkMonitor(private val context: Context) {

    companion object {
        private const val TAG = "NetworkMonitor"
    }

    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _networkType = MutableStateFlow(NetworkType.NONE)
    val networkType: StateFlow<NetworkType> = _networkType.asStateFlow()

    private val _isMetered = MutableStateFlow(false)
    val isMetered: StateFlow<Boolean> = _isMetered.asStateFlow()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            super.onAvailable(network)
            updateNetworkStatus()
        }

        override fun onLost(network: Network) {
            super.onLost(network)
            updateNetworkStatus()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            super.onCapabilitiesChanged(network, networkCapabilities)
            updateNetworkStatus()
        }
    }

    init {
        registerNetworkCallback()
        updateNetworkStatus()
    }

    private fun registerNetworkCallback() {
        val networkRequest = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        connectivityManager.registerNetworkCallback(networkRequest, networkCallback)
    }

    private fun updateNetworkStatus() {
        try {
            val activeNetwork = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                connectivityManager.activeNetwork
            } else {
                @Suppress("DEPRECATION")
                connectivityManager.activeNetworkInfo
            }

            if (activeNetwork == null) {
                _isConnected.value = false
                _networkType.value = NetworkType.NONE
                _isMetered.value = false
                return
            }

            val capabilities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                connectivityManager.getNetworkCapabilities(activeNetwork)
            } else {
                @Suppress("DEPRECATION")
                val networkInfo = connectivityManager.activeNetworkInfo
                if (networkInfo != null) {
                    createNetworkCapabilitiesLegacy(networkInfo)
                } else {
                    null
                }
            }

            if (capabilities == null) {
                _isConnected.value = false
                _networkType.value = NetworkType.NONE
                _isMetered.value = false
                return
            }

            // Check if connected to internet
            val isConnected = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

            _isConnected.value = isConnected

            // Determine network type
            val networkType = when {
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkType.WIFI
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkType.CELLULAR
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkType.ETHERNET
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) -> NetworkType.BLUETOOTH
                else -> NetworkType.UNKNOWN
            }
            _networkType.value = networkType

            // Check if metered
            val isMetered = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
            } else {
                @Suppress("DEPRECATION")
                connectivityManager.isActiveNetworkMetered
            }
            _isMetered.value = isMetered

        } catch (e: Exception) {
            e.printStackTrace()
            _isConnected.value = false
            _networkType.value = NetworkType.NONE
            _isMetered.value = false
        }
    }

    @Suppress("DEPRECATION")
    private fun createNetworkCapabilitiesLegacy(networkInfo: android.net.NetworkInfo): NetworkCapabilities {
        // This is a simplified version for older Android versions
        return NetworkCapabilities.Builder()
            .addTransportCapability(
                when (networkInfo.type) {
                    ConnectivityManager.TYPE_WIFI -> NetworkCapabilities.TRANSPORT_WIFI
                    ConnectivityManager.TYPE_MOBILE -> NetworkCapabilities.TRANSPORT_CELLULAR
                    ConnectivityManager.TYPE_ETHERNET -> NetworkCapabilities.TRANSPORT_ETHERNET
                    else -> NetworkCapabilities.TRANSPORT_OTHER
                }
            )
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
    }

    fun isWifiConnected(): Boolean = _networkType.value == NetworkType.WIFI

    fun isCellularConnected(): Boolean = _networkType.value == NetworkType.CELLULAR

    fun isEthernetConnected(): Boolean = _networkType.value == NetworkType.ETHERNET

    fun getCurrentNetworkInfo(): NetworkInfo {
        return NetworkInfo(
            isConnected = _isConnected.value,
            networkType = _networkType.value,
            isMetered = _isMetered.value
        )
    }

    fun unregister() {
        try {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    enum class NetworkType {
        NONE,
        WIFI,
        CELLULAR,
        ETHERNET,
        BLUETOOTH,
        UNKNOWN
    }

    data class NetworkInfo(
        val isConnected: Boolean,
        val networkType: NetworkType,
        val isMetered: Boolean
    )
}
