package com.example.sharedexpenses.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Abstraction so tests can use a fake network. */
interface NetworkMonitor {
    /** true = requests can reach the server. */
    val online: StateFlow<Boolean>
    fun isOnline(): Boolean = online.value
}

/**
 * Real connectivity, from the system's default network.
 *
 * registerDefaultNetworkCallback follows the one network the app actually uses. When the default network
 * switches (Wi-Fi -> cellular), Android calls onAvailable(new network) and does *not* call onLost for the old one:
 * onLost is only called for the network last given to onAvailable, and only when no other network can take over.
 * So onLost can't arrive after the switch and leave [online] stuck at false.
 */
class AndroidNetworkMonitor(context: Context) : NetworkMonitor {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    private val _online = MutableStateFlow(
        connectivity.activeNetwork
            ?.let { connectivity.getNetworkCapabilities(it) }
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    )
    override val online: StateFlow<Boolean> = _online.asStateFlow()

    init {
        connectivity.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { _online.value = true }
            override fun onLost(network: Network) { _online.value = false }
        })
    }
}
