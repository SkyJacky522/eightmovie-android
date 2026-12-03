package com.eightmovie.app.data.network

import android.content.Context
import android.content.SharedPreferences
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class PersistentCookieJar(context: Context) : CookieJar {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("eightmovie_cookies", Context.MODE_PRIVATE)
    private val cookiesByHost = mutableMapOf<String, MutableList<Cookie>>()

    init {
        loadFromPrefs()
    }

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val host = url.host
        val list = cookiesByHost.getOrPut(host) { mutableListOf() }
        for (cookie in cookies) {
            list.removeAll { it.name == cookie.name && it.domain == cookie.domain && it.path == cookie.path }
            if (cookie.expiresAt > System.currentTimeMillis()) {
                list.add(cookie)
            }
        }
        saveToPrefs()
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        val valid = mutableListOf<Cookie>()
        var changed = false
        for ((_, list) in cookiesByHost) {
            val it = list.iterator()
            while (it.hasNext()) {
                val cookie = it.next()
                if (cookie.expiresAt <= now) {
                    it.remove()
                    changed = true
                } else if (cookie.matches(url)) {
                    valid.add(cookie)
                }
            }
        }
        if (changed) saveToPrefs()
        return valid
    }

    @Synchronized
    fun clear() {
        cookiesByHost.clear()
        prefs.edit().clear().apply()
    }

    private fun saveToPrefs() {
        val root = JSONObject()
        for ((host, list) in cookiesByHost) {
            val arr = JSONArray()
            for (c in list) {
                val obj = JSONObject()
                obj.put("name", c.name)
                obj.put("value", c.value)
                obj.put("expiresAt", c.expiresAt)
                obj.put("domain", c.domain)
                obj.put("path", c.path)
                obj.put("secure", c.secure)
                obj.put("httpOnly", c.httpOnly)
                obj.put("hostOnly", c.hostOnly)
                arr.put(obj)
            }
            root.put(host, arr)
        }
        prefs.edit().putString("cookies", root.toString()).apply()
    }

    private fun loadFromPrefs() {
        val raw = prefs.getString("cookies", null) ?: return
        runCatching {
            val root = JSONObject(raw)
            val now = System.currentTimeMillis()
            for (host in root.keys()) {
                val arr = root.optJSONArray(host) ?: continue
                val list = mutableListOf<Cookie>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val expiresAt = obj.optLong("expiresAt", 0L)
                    if (expiresAt <= now) continue
                    val builder = Cookie.Builder()
                        .name(obj.optString("name"))
                        .value(obj.optString("value"))
                        .expiresAt(expiresAt)
                        .path(obj.optString("path", "/"))
                    val domain = obj.optString("domain")
                    if (obj.optBoolean("hostOnly", false)) {
                        builder.hostOnlyDomain(domain)
                    } else {
                        builder.domain(domain)
                    }
                    if (obj.optBoolean("secure", false)) builder.secure()
                    if (obj.optBoolean("httpOnly", false)) builder.httpOnly()
                    list.add(builder.build())
                }
                if (list.isNotEmpty()) {
                    cookiesByHost[host] = list
                }
            }
        }
    }
}

data class HttpResult(
    val finalUrl: String,
    val body: String
)

object EightMovieClient {
    const val BASE_URL = "https://8movie.com"
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private var cookieJar: PersistentCookieJar? = null

    fun init(context: Context) {
        if (cookieJar == null) {
            cookieJar = PersistentCookieJar(context.applicationContext)
        }
    }

    val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .apply {
                cookieJar?.let { cookieJar(it) }
            }
            .addInterceptor { chain ->
                val original = chain.request()
                val builder = original.newBuilder()
                    .header("User-Agent", USER_AGENT)
                if (original.header("Referer") == null) {
                    builder.header("Referer", "$BASE_URL/")
                }
                chain.proceed(builder.build())
            }
            .build()
    }

    fun clearSession() {
        cookieJar?.clear()
    }

    fun fetchHtml(url: String): String = fetchResponse(url).body

    fun fetchResponse(url: String): HttpResult {
        val request = Request.Builder()
            .url(url)
            .get()
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code} for $url")
            }
            return HttpResult(
                finalUrl = response.request.url.toString(),
                body = response.body?.string().orEmpty()
            )
        }
    }

    fun postForm(url: String, body: RequestBody, referer: String): HttpResult {
        val request = Request.Builder()
            .url(url)
            .header("Referer", referer)
            .header("Origin", BASE_URL)
            .post(body)
            .build()
        httpClient.newCall(request).execute().use { response ->
            return HttpResult(
                finalUrl = response.request.url.toString(),
                body = response.body?.string().orEmpty()
            )
        }
    }

    fun resolveUrl(pathOrUrl: String): String {
        val trimmed = pathOrUrl.trim()
        return when {
            trimmed.isEmpty() -> ""
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("/") -> "$BASE_URL$trimmed"
            else -> "$BASE_URL/$trimmed"
        }
    }
}
