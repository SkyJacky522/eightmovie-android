package com.eightmovie.app.data.repository

import com.eightmovie.app.data.model.DramaCategory
import com.eightmovie.app.data.model.DramaDetail
import com.eightmovie.app.data.model.PagedDramaResult
import com.eightmovie.app.data.model.PlayData
import com.eightmovie.app.data.network.EightMovieClient
import com.eightmovie.app.data.network.EightMovieParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URLEncoder

class EightMovieRepository {

    suspend fun getHomeCategories(): List<DramaCategory> = withContext(Dispatchers.IO) {
        val html = EightMovieClient.fetchHtml("${EightMovieClient.BASE_URL}/")
        EightMovieParser.parseHome(html)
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
}
