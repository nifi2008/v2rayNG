package com.v2ray.ang.ui.mobile.main.component

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.InetAddress
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.HttpsURLConnection

/**
 * Resolves a server hostname to its IP and asks ipwho.is for the country code.
 * Results are cached for this app process so each server is looked up only once.
 */
internal object ServerGeoLocator {
    private val cache = ConcurrentHashMap<String, String>()

    suspend fun flagFor(host: String?): String? = withContext(Dispatchers.IO) {
        val key = host?.trim()?.removePrefix("[")?.removeSuffix("]")?.takeIf { it.isNotBlank() }
            ?: return@withContext null
        cache[key]?.let { return@withContext it.ifBlank { null } }

        val ip = runCatching { InetAddress.getByName(key).hostAddress?.substringBefore('%') }
            .getOrNull()?.takeIf { it.isNotBlank() } ?: return@withContext null
        val address = runCatching { InetAddress.getByName(ip) }.getOrNull()
            ?: return@withContext null
        if (address.isAnyLocalAddress || address.isLoopbackAddress ||
            address.isLinkLocalAddress || address.isSiteLocalAddress
        ) {
            cache[key] = ""
            return@withContext null
        }

        val flag = runCatching {
            val encodedIp = URLEncoder.encode(ip, "UTF-8")
            val connection = (URL("https://ipwho.is/$encodedIp?fields=success,country_code")
                .openConnection() as HttpsURLConnection).apply {
                connectTimeout = 4500
                readTimeout = 4500
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
            }
            try {
                val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                if (!json.optBoolean("success")) return@runCatching null
                val code = json.optString("country_code").uppercase()
                if (code.length != 2 || code.any { it !in 'A'..'Z' }) return@runCatching null
                code.map { letter ->
                    String(Character.toChars(0x1F1E6 + letter.code - 'A'.code))
                }.joinToString("")
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
        cache[key] = flag.orEmpty()
        flag
    }
}
