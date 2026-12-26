package ru.mesh.expressive.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import ru.mesh.expressive.BuildConfig
import ru.mesh.expressive.MeshApplication
import ru.mesh.expressive.data.local.SessionManager
import ru.mesh.expressive.data.remote.RegionRegistry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object RegionDiagnosticsLog {
    private const val MAX_ENTRIES = 120
    private val entries = ArrayDeque<String>(MAX_ENTRIES)
    private val timeFmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    @Synchronized
    fun log(tag: String, message: String) {
        val ts = synchronized(timeFmt) { timeFmt.format(Date()) }
        val line = "[$ts][$tag] $message"
        if (entries.size >= MAX_ENTRIES) {
            entries.removeFirst()
        }
        entries.addLast(line)
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }

    @Synchronized
    fun dump(sessionManager: SessionManager): String {
        val region = RegionRegistry.currentRegion
        val sb = StringBuilder()
        sb.appendLine("=== MESH Expressive Diagnostics ===")
        sb.appendLine("App: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        sb.appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
        val regionLabel = if (region.shortName.isNotBlank() && region.shortName != region.name) {
            "${region.name} (${region.shortName})"
        } else {
            region.name
        }
        sb.appendLine("Region: rgn=${region.rgn}, name=$regionLabel")
        sb.appendLine("Endpoints: school=${region.apiSchoolUrl}, base=${region.apiBaseUrl}, epgu=${region.isGosuslugiProvider}")
        val networkSummary = buildNetworkSummary(sessionManager)
        sb.appendLine("Network: $networkSummary")
        val epguClaims = buildEpguJwtSummary(sessionManager.epguAccessToken)
        sb.appendLine(
            "Session: isLoggedIn=${sessionManager.isLoggedIn}, " +
                "authTokenLen=${sessionManager.authToken?.length ?: 0}, " +
                "profileIdLen=${sessionManager.profileId.length}, " +
                "personIdLen=${idLen(sessionManager.personId)}, " +
                "studentIdLen=${idLen(sessionManager.studentId)}, " +
                "epguSessionLen=${sessionManager.epguSessionId?.length ?: 0}, " +
                "epguAccessLen=${sessionManager.epguAccessToken?.length ?: 0}, " +
                "epguUserIdLen=${sessionManager.epguUserId?.length ?: 0}, " +
                "epguStudentIdLen=${sessionManager.epguStudentId?.length ?: 0}" +
                epguClaims
        )
        sb.appendLine("--- Logs (${entries.size}) ---")
        if (entries.isEmpty()) {
            sb.appendLine("(no errors recorded yet)")
        } else {
            entries.forEach { sb.appendLine(it) }
        }
        return redactFio(sb.toString(), sessionManager)
    }

    private fun idLen(id: Long): Int = if (id > 0L) id.toString().length else 0

    private fun buildEpguJwtSummary(token: String?): String {
        val raw = token?.trim().orEmpty()
        if (raw.isEmpty()) return ""
        return try {
            val parts = raw.split(".")
            if (parts.size < 2) return ", epguJwt=invalid"
            val payloadBytes = android.util.Base64.decode(
                parts[1],
                android.util.Base64.URL_SAFE or android.util.Base64.NO_PADDING or android.util.Base64.NO_WRAP
            )
            val obj = com.google.gson.JsonParser.parseString(String(payloadBytes, Charsets.UTF_8)).asJsonObject
            val tr = obj.get("urn:esia:sbj_is_tr")?.takeIf { !it.isJsonNull }?.asString
                ?: obj.get("trusted")?.takeIf { !it.isJsonNull }?.asString
                ?: "?"
            val scopeLen = obj.get("scope")?.takeIf { !it.isJsonNull }?.asString?.length ?: 0
            val expSec = obj.get("exp")?.takeIf { !it.isJsonNull }?.asLong
            val expState = if (expSec == null) {
                "?"
            } else if (System.currentTimeMillis() / 1000L >= expSec) {
                "exp"
            } else {
                "ok"
            }
            ", epguTr=$tr, epguScopeLen=$scopeLen, epguJwtExp=$expState"
        } catch (_: Exception) {
            ", epguJwt=unreadable"
        }
    }

    private fun buildNetworkSummary(sessionManager: SessionManager): String {
        val ctx = MeshApplication.appContext
        val vpnState = if (ctx != null) {
            try {
                val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                val activeCaps = cm?.getNetworkCapabilities(cm.activeNetwork)
                @Suppress("DEPRECATION")
                val hasVpn = cm?.allNetworks?.any { net ->
                    cm.getNetworkCapabilities(net)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
                } == true
                val activeVpn = activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
                val boundNet = cm?.boundNetworkForProcess != null
                "vpnPresent=$hasVpn, activeVpn=$activeVpn, processBound=$boundNet"
            } catch (_: Exception) {
                "vpn=unknown"
            }
        } else {
            "vpn=no_ctx"
        }
        return "bypassVpn=${sessionManager.bypassVpnForNetwork}, $vpnState"
    }

    private fun redactFio(text: String, sessionManager: SessionManager): String {
        var result = text
        val profile = sessionManager.cachedProfile
        if (profile != null) {
            listOf(profile.lastName, profile.firstName, profile.middleName)
                .map { it.trim() }
                .filter { it.length >= 2 }
                .distinct()
                .forEach { part ->
                    result = result.replace(part, "[ФИО скрыто]", ignoreCase = true)
                }
        }
        result = result.replace(
            Regex("""("(?:student_)?(?:first|last|middle)_?[Nn]ame"\s*:\s*")[^"]*(")"""),
            "$1[ФИО скрыто]$2"
        )
        return result
    }
}
