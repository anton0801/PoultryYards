package com.yardspoul.poultryyards.attribution

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Whether the device is online: its default network has internet and Android has checked that it
 * works (validated), so a captive portal or a Wi-Fi without internet counts as offline.
 */
object Connectivity {
    private const val TAG = "Connectivity"

    fun isOnline(context: Context): Boolean {
        val manager = context.manager()
        return manager.getNetworkCapabilities(manager.activeNetwork).hasInternet()
    }

    /** [isOnline] now, then again on every change. */
    fun changes(context: Context): Flow<Boolean> = callbackFlow {
        val manager = context.manager()
        val callback = object : ConnectivityManager.NetworkCallback() {
            /** The default network the last answer is about; a late loss of an older one is ignored. */
            @Volatile
            private var current: Network? = null

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                current = network
                trySend(capabilities.hasInternet())
            }

            override fun onLost(network: Network) {
                if (network != current) return
                current = null
                trySend(false)
            }
        }
        trySend(isOnline(context))
        try {
            manager.registerDefaultNetworkCallback(callback)
        } catch (e: RuntimeException) {
            // Only the first answer is known then: a later loss of the connection goes unseen.
            Log.w(TAG, "network callback unavailable", e)
            awaitClose()
            return@callbackFlow
        }
        awaitClose { manager.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    private fun Context.manager() = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private fun NetworkCapabilities?.hasInternet() = this != null &&
        hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}
