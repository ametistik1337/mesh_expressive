package ru.mesh.expressive

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import ru.mesh.expressive.data.local.SessionManager

class MeshApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        appContext = applicationContext
        installCrashLogger()
        val sessionManager = SessionManager(this)
        if (sessionManager.bypassVpnForNetwork) {
            bindPhysicalNetwork(this)
        }
        ru.mesh.expressive.util.StudyNotificationManager.ensureChannels(this)
        ru.mesh.expressive.util.StudyNotificationManager.scheduleDailyCdzAlarm(this, sessionManager)
        ru.mesh.expressive.util.StudyNotificationManager.rescheduleAllNoteReminders(this, sessionManager)
    }

    private fun installCrashLogger() {
        try {
            val crashFile = java.io.File(filesDir, "last_crash.txt")
            if (crashFile.exists()) {
                val prev = crashFile.readText().trim()
                if (prev.isNotBlank()) {
                    ru.mesh.expressive.util.RegionDiagnosticsLog.log("LAST_CRASH", prev.take(1500))
                }
                crashFile.delete()
            }
            val prevHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                try {
                    val sw = java.io.StringWriter()
                    throwable.printStackTrace(java.io.PrintWriter(sw))
                    crashFile.writeText("${thread.name}: ${sw.toString().take(2000)}")
                } catch (_: Throwable) {}
                prevHandler?.uncaughtException(thread, throwable)
            }
        } catch (_: Throwable) {}
    }

    companion object {
        @Volatile
        var appContext: Context? = null
            private set

        @Volatile
        private var activeCallback: ConnectivityManager.NetworkCallback? = null

        private fun safeBindProcessToNetwork(cm: ConnectivityManager, network: Network?): Boolean {
            return try {
                val bound = cm.bindProcessToNetwork(network)
                if (!bound) {
                    Log.w("MeshApp", "bindProcessToNetwork($network) returned false")
                }
                bound
            } catch (t: Throwable) {
                Log.w("MeshApp", "bindProcessToNetwork($network) failed", t)
                false
            }
        }

        fun bindPhysicalNetwork(context: Context) {
            try {
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return

                val physicalNetwork = cm.allNetworks.firstOrNull { net ->
                    val caps = cm.getNetworkCapabilities(net) ?: return@firstOrNull false
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                }

                if (physicalNetwork != null && safeBindProcessToNetwork(cm, physicalNetwork)) {
                    Log.i("MeshApp", "Process bound to direct physical network: $physicalNetwork")
                }

                if (activeCallback != null) return

                val request = NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                    .build()

                val callback = object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        if (safeBindProcessToNetwork(cm, network)) {
                            Log.i("MeshApp", "Switched process binding to physical network: $network")
                        }
                    }

                    override fun onLost(network: Network) {
                        try {
                            val fallback = cm.allNetworks.firstOrNull { net ->
                                val caps = cm.getNetworkCapabilities(net) ?: return@firstOrNull false
                                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                                !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                            }
                            safeBindProcessToNetwork(cm, fallback)
                        } catch (e: Exception) {
                            Log.w("MeshApp", "Failed fallback network bind", e)
                        }
                    }
                }
                activeCallback = callback
                cm.registerNetworkCallback(request, callback)
            } catch (e: Exception) {
                Log.w("MeshApp", "Error binding to physical network", e)
            }
        }

        fun unbindPhysicalNetwork(context: Context) {
            try {
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
                activeCallback?.let {
                    runCatching { cm.unregisterNetworkCallback(it) }
                    activeCallback = null
                }
                safeBindProcessToNetwork(cm, null)
                Log.i("MeshApp", "Unbound process from physical network (VPN allowed)")
            } catch (e: Exception) {
                Log.w("MeshApp", "Error unbinding physical network", e)
            }
        }
    }
}
