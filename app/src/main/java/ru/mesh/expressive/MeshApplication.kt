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
        runCatching { ru.mesh.expressive.util.AppIconManager.ensureValidLauncherIcon(this) }
        runCatching { ru.mesh.expressive.ui.theme.CustomFontManager.init(this) }
        val sessionManager = SessionManager(this)
        if (sessionManager.homeworkReminderEnabled) {
            runCatching { ru.mesh.expressive.util.HomeworkReminderManager.scheduleDailyReminder(this, sessionManager) }
        }
        if (sessionManager.bypassVpnForNetwork) {
            bindPhysicalNetwork(this)
        }
        ru.mesh.expressive.ui.widgets.WidgetUpdateManager.triggerAsyncUpdate(this)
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
                    android.util.Log.e("MeshCrash", "Uncaught in ${thread.name}", throwable)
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

        @Volatile
        private var boundNetwork: Network? = null

        private fun transportPriority(caps: NetworkCapabilities): Int = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> 0
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> 1
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> 2
            else -> 3
        }

        private fun isUsablePhysicalNetwork(cm: ConnectivityManager, network: Network): Boolean {
            val caps = cm.getNetworkCapabilities(network) ?: return false
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return false
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) return false
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return false
            val dns = cm.getLinkProperties(network)?.dnsServers
            return !dns.isNullOrEmpty()
        }

        fun selectBestPhysicalNetwork(cm: ConnectivityManager): Network? {
            val active = cm.activeNetwork
            val activeCaps = active?.let { cm.getNetworkCapabilities(it) }
            // Если системная активная сеть уже не VPN (работает split tunneling), привязка не нужна.
            if (active != null && activeCaps != null && !activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) && isUsablePhysicalNetwork(cm, active)) {
                return null
            }
            return cm.allNetworks
                .filter { isUsablePhysicalNetwork(cm, it) }
                .minByOrNull { net ->
                    val caps = cm.getNetworkCapabilities(net)!!
                    transportPriority(caps)
                }
        }

        private fun safeBindProcessToNetwork(cm: ConnectivityManager, network: Network?): Boolean {
            return try {
                val bound = cm.bindProcessToNetwork(network)
                if (bound) {
                    boundNetwork = network
                } else {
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
                val best = selectBestPhysicalNetwork(cm)
                if (best != null) {
                    if (safeBindProcessToNetwork(cm, best)) {
                        Log.i("MeshApp", "Process bound to direct physical network: $best")
                    }
                } else if (boundNetwork != null) {
                    safeBindProcessToNetwork(cm, null)
                }

                if (activeCallback != null) return

                val request = NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                    .build()

                val callback = object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        val candidate = selectBestPhysicalNetwork(cm)
                        val cur = boundNetwork
                        val curCaps = cur?.let { cm.getNetworkCapabilities(it) }
                        val candCaps = candidate?.let { cm.getNetworkCapabilities(it) }
                        if (candidate == null) {
                            if (cur != null) safeBindProcessToNetwork(cm, null)
                            return
                        }
                        val shouldSwitch = cur == null ||
                            curCaps == null ||
                            !isUsablePhysicalNetwork(cm, cur) ||
                            (candCaps != null && transportPriority(candCaps) < transportPriority(curCaps))
                        if (shouldSwitch && safeBindProcessToNetwork(cm, candidate)) {
                            Log.i("MeshApp", "Switched process binding to physical network: $candidate")
                        }
                    }

                    override fun onLost(network: Network) {
                        try {
                            if (boundNetwork == network || boundNetwork == null) {
                                val fallback = selectBestPhysicalNetwork(cm)
                                safeBindProcessToNetwork(cm, fallback)
                            }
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
