package com.eightmovie.app.data.repository

import android.content.Context
import com.eightmovie.app.data.model.DramaDetail
import com.eightmovie.app.data.model.DramaItem
import com.eightmovie.app.data.model.HomeData
import com.eightmovie.app.data.model.PagedDramaResult
import com.eightmovie.app.data.model.PlayData
import com.eightmovie.app.data.model.TagItem
import com.eightmovie.app.data.model.UserProfile
import com.eightmovie.app.data.network.EightMovieClient
import com.eightmovie.app.data.network.EightMovieParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MultipartBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

class EightMovieRepository(context: Context) {

    private val bookmarkPrefs =
        context.applicationContext.getSharedPreferences("eightmovie_bookmarks", Context.MODE_PRIVATE)

    suspend fun getHomeData(): HomeData = withContext(Dispatchers.IO) {
        val html = EightMovieClient.fetchHtml("${EightMovieClient.BASE_URL}/")
        EightMovieParser.parseHomeData(html)
    }

    suspend fun getCategoryPage(path: String, page: Int = 1): PagedDramaResult = withContext(Dispatchers.IO) {
        val cleanPath = path.trimEnd('/')
        val url = if (page <= 1) {
            "${EightMovieClient.BASE_URL}$cleanPath/"
        } else {
            "${EightMovieClient.BASE_URL}$cleanPath/$page.html"
        }
        val html = EightMovieClient.fetchHtml(url)
        EightMovieParser.parsePagedList(html, page)
    }

    suspend fun getTags(): List<TagItem> = withContext(Dispatchers.IO) {
        val html = EightMovieClient.fetchHtml("${EightMovieClient.BASE_URL}/movies/tags/")
        EightMovieParser.parseTags(html)
    }

    suspend fun search(query: String, page: Int = 1): PagedDramaResult = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val url = if (page <= 1) {
            "${EightMovieClient.BASE_URL}/search/?key=$encoded"
        } else {
            "${EightMovieClient.BASE_URL}/search/?key=$encoded&page=$page"
        }
        val html = EightMovieClient.fetchHtml(url)
        EightMovieParser.parsePagedList(html, page, fallbackTitle = "搜尋：$query")
    }

    suspend fun getDramaDetail(id: String): DramaDetail = withContext(Dispatchers.IO) {
        val html = EightMovieClient.fetchHtml("${EightMovieClient.BASE_URL}/movies/$id")
        EightMovieParser.parseDetail(html, id)
    }

    suspend fun getPlayData(id: String): PlayData = withContext(Dispatchers.IO) {
        val html = EightMovieClient.fetchHtml("${EightMovieClient.BASE_URL}/play/$id")
        EightMovieParser.parsePlayData(html, id)
    }

    suspend fun getUserProfile(): UserProfile = withContext(Dispatchers.IO) {
        val res = EightMovieClient.fetchResponse("${EightMovieClient.BASE_URL}/user/info/")
        EightMovieParser.parseUserProfile(res.body, res.finalUrl)
    }

    suspend fun login(username: String, password: String): Result<UserProfile> = withContext(Dispatchers.IO) {
        runCatching {
            val loginUrl = "${EightMovieClient.BASE_URL}/user/login/"
            val getHtml = EightMovieClient.fetchHtml(loginUrl)
            val hidden = EightMovieParser.parseHiddenFields(getHtml)

            val form = MultipartBody.Builder().setType(MultipartBody.FORM)
            hidden.forEach { (k, v) -> form.addFormDataPart(k, v) }
            form.addFormDataPart("username", username.trim())
            form.addFormDataPart("password", password)
            form.addFormDataPart("cb", "1")
            form.addFormDataPart("r", "/user/info/")

            val postRes = EightMovieClient.postForm(loginUrl, form.build(), referer = loginUrl)
            val alert = EightMovieParser.extractAlertMessage(postRes.body)
            if (alert.isNotEmpty()) {
                throw IllegalStateException(alert)
            }

            val profile = getUserProfile()
            if (!profile.isLoggedIn) {
                throw IllegalStateException("登入失敗，請確認帳號或密碼是否正確。")
            }
            profile
        }
    }

    suspend fun register(
        username: String,
        password: String,
        confirmPassword: String,
        email: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val regUrl = "${EightMovieClient.BASE_URL}/user/reg/"
            val getHtml = EightMovieClient.fetchHtml(regUrl)
            val hidden = EightMovieParser.parseHiddenFields(getHtml)

            val form = MultipartBody.Builder().setType(MultipartBody.FORM)
            hidden.forEach { (k, v) -> form.addFormDataPart(k, v) }
            form.addFormDataPart("tb_username", username.trim())
            form.addFormDataPart("tb_password", password)
            form.addFormDataPart("tb_repassword", confirmPassword)
            form.addFormDataPart("tb_email", email.trim())
            form.addFormDataPart("tb_nickname", "")
            form.addFormDataPart("tb_pwquestion", "禁止")
            form.addFormDataPart("tb_pwanswer", "")
            form.addFormDataPart("tb_referral", "")
            form.addFormDataPart("tb_area", "")
            form.addFormDataPart("cb", "1")
            form.addFormDataPart("cb_terms", "1")
            form.addFormDataPart("bt_ok", "完成註冊")

            val postRes = EightMovieClient.postForm(regUrl, form.build(), referer = regUrl)
            val alert = EightMovieParser.extractAlertMessage(postRes.body)
            if (alert.isNotEmpty() && !alert.contains("成功")) {
                throw IllegalStateException(alert)
            }
            val profile = getUserProfile()
            if (profile.isLoggedIn) {
                "註冊成功並已自動登入！"
            } else if (alert.isNotEmpty()) {
                alert
            } else {
                "註冊請求已送出，請嘗試登入。"
            }
        }
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        runCatching { EightMovieClient.fetchHtml("${EightMovieClient.BASE_URL}/user/logout/") }
        EightMovieClient.clearSession()
    }

    suspend fun getBookmarks(): List<DramaItem> = withContext(Dispatchers.IO) {
        val local = loadLocalBookmarks()
        val cloud = runCatching {
            val res = EightMovieClient.fetchResponse("${EightMovieClient.BASE_URL}/bookmark/")
            if (res.finalUrl.contains("/user/login", ignoreCase = true)) {
                emptyList()
            } else {
                val doc = org.jsoup.Jsoup.parse(res.body, EightMovieClient.BASE_URL)
                EightMovieParser.parseCards(doc)
            }
        }.getOrDefault(emptyList())
        (cloud + local).distinctBy { it.id }
    }

    fun isBookmarked(id: String): Boolean {
        return loadLocalBookmarks().any { it.id == id }
    }

    suspend fun toggleBookmark(item: DramaItem): Boolean = withContext(Dispatchers.IO) {
        val current = loadLocalBookmarks().toMutableList()
        val exists = current.any { it.id == item.id }
        if (exists) {
            current.removeAll { it.id == item.id }
            runCatching {
                EightMovieClient.fetchHtml("${EightMovieClient.BASE_URL}/user/bookmark.aspx?del=1&type=movie&id=${item.id}")
            }
        } else {
            current.add(0, item)
            runCatching {
                EightMovieClient.fetchHtml("${EightMovieClient.BASE_URL}/user/bookmark.aspx?type=movie&id=${item.id}")
            }
        }
        saveLocalBookmarks(current)
        !exists
    }

    private fun loadLocalBookmarks(): List<DramaItem> {
        val raw = bookmarkPrefs.getString("items", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        DramaItem(
                            id = obj.optString("id"),
                            title = obj.optString("title"),
                            coverUrl = obj.optString("coverUrl"),
                            episodesText = obj.optString("episodesText")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveLocalBookmarks(list: List<DramaItem>) {
        val arr = JSONArray()
        for (item in list) {
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("coverUrl", item.coverUrl)
                    put("episodesText", item.episodesText)
                }
            )
        }
        bookmarkPrefs.edit().putString("items", arr.toString()).apply()
    }
}
