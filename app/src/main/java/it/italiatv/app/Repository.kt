package it.italiatv.app

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Provider(
    val name: String,
    val url: String,
    val type: String = "m3u",
    val username: String = "",
    val password: String = "",
    val epgUrl: String = ""
)

/** Fonte predefinita: la stessa di Hypnotix (Free-TV, canali gratuiti e pubblici, raggruppati per paese). */
val DefaultProvider = Provider(
    "Free-TV (come Hypnotix)",
    "https://raw.githubusercontent.com/Free-TV/IPTV/master/playlist.m3u8"
)

data class EpgEvent(val title: String, val start: Long, val stop: Long)
data class EpgGuide(val programmes: Map<String, List<EpgEvent>>)

class Repository(private val context: Context) {
    private val prefs = context.getSharedPreferences("italiatv", Context.MODE_PRIVATE)

    fun loadProviders(): List<Provider> {
        val json = prefs.getString("providers", null) ?: return listOf(DefaultProvider)
        return try {
            val arr = JSONArray(json)
            val list = (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                Provider(
                    name = o.getString("name"),
                    url = o.getString("url"),
                    type = o.optString("type", "m3u"),
                    username = o.optString("username", ""),
                    password = o.optString("password", ""),
                    epgUrl = o.optString("epgUrl", "")
                )
            }
            list.ifEmpty { listOf(DefaultProvider) }
        } catch (e: Exception) {
            listOf(DefaultProvider)
        }
    }

    fun saveProviders(list: List<Provider>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("name", it.name)
                    .put("url", it.url)
                    .put("type", it.type)
                    .put("username", it.username)
                    .put("password", it.password)
                    .put("epgUrl", it.epgUrl)
            )
        }
        prefs.edit().putString("providers", arr.toString()).apply()
    }

    fun loadFavorites(): Set<String> = prefs.getStringSet("favorites", emptySet()) ?: emptySet()

    fun saveFavorites(urls: Set<String>) {
        prefs.edit().putStringSet("favorites", HashSet(urls)).apply()
    }

    fun lastProviderUrl(): String? = prefs.getString("last_provider", null)
    fun saveLastProvider(url: String) = prefs.edit().putString("last_provider", url).apply()

    private fun cacheFile(provider: Provider) =
        File(context.filesDir, "playlist_${provider.url.hashCode()}.m3u")

    /**
     * Scarica la playlist (o la legge da file locale content://).
     * Se la rete non risponde usa l'ultima copia salvata.
     */
    suspend fun loadChannels(provider: Provider, forceRefresh: Boolean): Result<List<Channel>> =
        withContext(Dispatchers.IO) {
            val cache = cacheFile(provider)
            val isLocal = provider.url.startsWith("content://") || provider.url.startsWith("file://")
            val fresh = cache.exists() &&
                System.currentTimeMillis() - cache.lastModified() < 6 * 3600 * 1000L
            try {
                val text = when {
                    isLocal -> readLocal(provider.url)
                    !forceRefresh && fresh -> cache.readText()
                    provider.type == "xtream" -> downloadXtream(provider).also { cache.writeText(it) }
                    else -> download(provider.url).also { cache.writeText(it) }
                }
                Result.success(M3uParser.parse(text))
            } catch (e: Exception) {
                if (!isLocal && cache.exists()) {
                    Result.success(M3uParser.parse(cache.readText()))
                } else {
                    Result.failure(e)
                }
            }
        }

    private fun readLocal(uri: String): String =
        context.contentResolver.openInputStream(Uri.parse(uri))!!.bufferedReader().use { it.readText() }

    private fun downloadXtream(provider: Provider): String {
        val base = provider.url.trimEnd('/')
        val user = URLEncoder.encode(provider.username, "UTF-8")
        val pass = URLEncoder.encode(provider.password, "UTF-8")
        return download("$base/get.php?username=$user&password=$pass&type=m3u_plus&output=ts")
    }

    suspend fun loadEpg(epgUrl: String): EpgGuide =
        withContext(Dispatchers.IO) {
            if (epgUrl.isBlank()) return@withContext EpgGuide(emptyMap())
            val text = try {
                download(epgUrl)
            } catch (_: Exception) {
                return@withContext EpgGuide(emptyMap())
            }
            EpgParser.parse(text)
        }

    private fun download(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 30_000
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("User-Agent", "ItaliaTV/2.0")
        try {
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
