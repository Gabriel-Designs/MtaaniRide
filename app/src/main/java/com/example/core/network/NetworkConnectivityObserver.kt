package com.example.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.core.model.NetworkConnectionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Global observer to detect network changes across the app and provide reactive StateFlow
 * for offline handling during active rides, map tracking, and payments.
 */
class NetworkConnectivityObserver(context: Context) {

    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val _connectionState = MutableStateFlow(checkInitialConnection())
    val connectionState: StateFlow<NetworkConnectionState> = _connectionState.asStateFlow()

    private val _isOnline = MutableStateFlow(checkInitialConnection() == NetworkConnectionState.CONNECTED)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            super.onAvailable(network)
            _connectionState.value = NetworkConnectionState.CONNECTED
            _isOnline.value = true
        }

        override fun onLost(network: Network) {
            super.onLost(network)
            // Re-evaluate if there is any remaining active network
            val stillConnected = checkInitialConnection() == NetworkConnectionState.CONNECTED
            _connectionState.value = if (stillConnected) NetworkConnectionState.CONNECTED else NetworkConnectionState.DISCONNECTED
            _isOnline.value = stillConnected
        }

        override fun onUnavailable() {
            super.onUnavailable()
            _connectionState.value = NetworkConnectionState.DISCONNECTED
            _isOnline.value = false
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            super.onCapabilitiesChanged(network, networkCapabilities)
            val hasInternet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            _connectionState.value = if (hasInternet) NetworkConnectionState.CONNECTED else NetworkConnectionState.DISCONNECTED
            _isOnline.value = hasInternet
        }
    }

    init {
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager.registerNetworkCallback(request, networkCallback)
        } catch (e: Exception) {
            // Fallback for restricted sandbox environments
            _isOnline.value = true
            _connectionState.value = NetworkConnectionState.CONNECTED
        }
    }

    private fun checkInitialConnection(): NetworkConnectionState {
        return try {
            val activeNetwork = connectivityManager.activeNetwork ?: return NetworkConnectionState.DISCONNECTED
            val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return NetworkConnectionState.DISCONNECTED
            if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                NetworkConnectionState.CONNECTED
            } else {
                NetworkConnectionState.DISCONNECTED
            }
        } catch (e: Exception) {
            NetworkConnectionState.CONNECTED
        }
    }
}
