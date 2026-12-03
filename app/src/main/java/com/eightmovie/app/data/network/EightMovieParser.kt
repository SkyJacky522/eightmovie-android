package com.eightmovie.app.data.network

import com.eightmovie.app.data.model.DramaCategory
import com.eightmovie.app.data.model.DramaDetail
import com.eightmovie.app.data.model.DramaItem
import com.eightmovie.app.data.model.EpisodeItem
import com.eightmovie.app.data.model.HeroItem
import com.eightmovie.app.data.model.HomeData
import com.eightmovie.app.data.model.PagedDramaResult
import com.eightmovie.app.data.model.PlayData
import com.eightmovie.app.data.model.SubtitleTrack
import com.eightmovie.app.data.model.TagItem
import com.eightmovie.app.data.model.UserProfile
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

object EightMovieParser {

    fun parseHomeData(html: String): HomeData {
        val doc = Jsoup.parse(html, EightMovieClient.BASE_URL)

        // Hero carousel items
        val heroes = mutableListOf<HeroItem>()
        val seenHeroIds = mutableSetOf<String>()
        for (slide in doc.select(".carousel-item, .swiper-slide")) {
            val link = slide.selectFirst("a[href*='/play/'], a[href*='/movies/']") ?: continue
            val id = Regex("/(?:play|movies)/(\\d+)").find(link.attr("href"))?.groupValues?.get(1) ?: continue
            if (!seenHeroIds.add(id)) continue
            val title = slide.selectFirst("h1, h2, h3, h5")?.text()?.trim()
                ?.ifBlank { link.text().trim() }
                .orEmpty()
            val img = slide.selectFirst("img")
            val rawCover = img?.attr("data-src")?.ifBlank { img.attr("src") }.orEmpty()
            val coverUrl = if (rawCover.contains("cover-placeholder")) "" else EightMovieClient.resolveUrl(rawCover)
            if (title.isNotEmpty()) {
                heroes.add(HeroItem(id = id, title = title, coverUrl = coverUrl))
            }
        }

        // Category sections
        val categories = mutableListOf<DramaCategory>()
        val seenPaths = mutableSetOf<String>()
        for (titleBar in doc.select(".def_title_bar")) {
            val title = titleBar.selectFirst("h6")?.text()?.trim().orEmpty()
            val moreHref = titleBar.selectFirst("a.badge_more")?.attr("href")?.trim().orEmpty()
            if (title.isEmpty() || moreHref.isEmpty() || !seenPaths.add(moreHref)) continue

            val cardSection = titleBar.closest(".card") ?: titleBar.parent()?.parent() ?: continue
            val items = parseCards(cardSection)
            if (items.isNotEmpty()) {
                categories.add(DramaCategory(title = title, path = moreHref, items = items))
            }
        }
        return HomeData(heroes = heroes, categories = categories)
    }

    fun parseTags(html: String): List<TagItem> {
        val doc = Jsoup.parse(html, EightMovieClient.BASE_URL)
        val result = mutableListOf<TagItem>()
        val seen = mutableSetOf<String>()
        for (pill in doc.select(".tag-all-cloud a.tag-all-pill, a[href*='/movies/tags/']")) {
            val href = pill.attr("href").trim()
            if (href == "/movies/tags/" || !href.contains("/movies/tags/") || !seen.add(href)) continue
            val name = pill.text().trim().ifBlank { pill.attr("title").trim() }
            val tier = when {
                pill.hasClass("tag-all-pill-hot") -> "hot"
                pill.hasClass("tag-all-pill-warm") -> "warm"
                else -> "normal"
            }
            if (name.isNotEmpty()) {
                result.add(TagItem(name = name, path = href, tier = tier))
            }
        }
        return result
    }

    fun parseHiddenFields(html: String): Map<String, String> {
        val doc = Jsoup.parse(html, EightMovieClient.BASE_URL)
        val map = mutableMapOf<String, String>()
        for (input in doc.select("form input[type=hidden]")) {
            val name = input.attr("name").trim()
            if (name.isNotEmpty()) {
                map[name] = input.attr("value")
            }
        }
        return map
    }

    fun extractAlertMessage(html: String): String {
        if (html.contains("會員ID或密碼錯誤")) return "會員ID或密碼錯誤。"
        val match = Regex("""alert\((['"])([\s\S]*?)\1\)""", RegexOption.IGNORE_CASE).find(html)
        if (match != null) {
            return match.groupValues[2]
                .replace("\\r\\n", "\n")
                .replace("\\n", "\n")
                .replace("\\'", "'")
                .replace("\\\"", "\"")
                .trim()
        }
        return ""
    }

    fun parseUserProfile(html: String, finalUrl: String): UserProfile {
        if (finalUrl.contains("/user/login", ignoreCase = true)) {
            return UserProfile(isLoggedIn = false)
        }
        val doc = Jsoup.parse(html, EightMovieClient.BASE_URL)
        val text = doc.body().text()
        if (doc.selectFirst("form.form-signin, input[name='username'][id='floatingInput']") != null) {
            return UserProfile(isLoggedIn = false)
        }

        val username = doc.selectFirst(".user-name, .member-name, #lb_username, #username")
            ?.text()?.trim()
            ?.ifBlank {
                Regex("(?:帳號|用戶名|會員名稱)[：:]\\s*(\\S+)").find(text)?.groupValues?.get(1).orEmpty()
            }.orEmpty()

        val memberId = Regex("(?:會員ID|UID|ID)[：:]\\s*(\\d+)").find(text)?.groupValues?.get(1).orEmpty()

        val extras = mutableListOf<Pair<String, String>>()
        for (li in doc.select(".list-group-item, .user-info-item, .info-row")) {
            val rowText = li.text().trim()
            val idx = rowText.indexOfFirst { it == ':' || it == '：' }
            if (idx > 0 && idx < rowText.length - 1) {
                val k = rowText.substring(0, idx).trim()
                val v = rowText.substring(idx + 1).trim()
                if (k.isNotEmpty() && v.isNotEmpty() && extras.size < 8) {
                    extras.add(k to v)
                }
            }
        }

        return UserProfile(
            isLoggedIn = true,
            username = username.ifBlank { "已登入會員" },
            memberId = memberId,
            extraInfo = extras
        )
    }

    fun parsePagedList(html: String, currentPage: Int, fallbackTitle: String = ""): PagedDramaResult {
        val doc = Jsoup.parse(html, EightMovieClient.BASE_URL)
        val title = doc.selectFirst(".def_title_bar h6")?.text()?.trim()
            ?.replace(Regex("\\s+"), " ")
            ?: fallbackTitle
        val loadMore = doc.selectFirst(".loadmore")
        val totalPages = loadMore?.attr("total")?.toIntOrNull() ?: currentPage
        val items = parseCards(doc)
        return PagedDramaResult(
            title = title,
            items = items,
            currentPage = currentPage,
            totalPages = totalPages.coerceAtLeast(currentPage)
        )
    }

    fun parseCards(root: Element): List<DramaItem> {
        val items = mutableListOf<DramaItem>()
        val seenIds = mutableSetOf<String>()

        for (picBox in root.select(".picsize")) {
            val link = picBox.selectFirst("a[href*='/movies/']") ?: continue
            val href = link.attr("href")
            val id = Regex("/movies/(\\d+)").find(href)?.groupValues?.get(1) ?: continue
            if (!seenIds.add(id)) continue

            val title = link.attr("title").ifBlank {
                picBox.parent()?.selectFirst("h6")?.text().orEmpty()
            }.trim()

            val img = picBox.selectFirst("img")
            val rawCover = img?.attr("data-src")?.ifBlank { img.attr("src") }.orEmpty()
            val coverUrl = if (rawCover.contains("cover-placeholder")) "" else EightMovieClient.resolveUrl(rawCover)
            val epsText = picBox.selectFirst("eps")?.text()?.trim().orEmpty()
            val isNew = picBox.selectFirst("i.isnew") != null

            if (title.isNotEmpty()) {
                items.add(
                    DramaItem(
                        id = id,
                        title = title,
                        coverUrl = coverUrl,
                        episodesText = epsText,
                        isNew = isNew
                    )
                )
            }
        }
        return items
    }

    fun parseDetail(html: String, id: String): DramaDetail {
        val doc = Jsoup.parse(html, EightMovieClient.BASE_URL)
        val title = doc.selectFirst("h1, .item-title, title")
            ?.text()
            ?.substringBefore(" - 8movie.com")
            ?.trim()
            .orEmpty()

        val coverImg = doc.selectFirst(".picsize img, .item-poster img, img[src*='/p/']")
        val rawCover = coverImg?.attr("data-src")?.ifBlank { coverImg.attr("src") }.orEmpty()
        val coverUrl = EightMovieClient.resolveUrl(rawCover)

        val status = doc.selectFirst(".item-info-status")?.text()?.trim().orEmpty()
        val tagsText = doc.selectFirst(".item-info-tags, .item-info li:contains(類型)")?.text().orEmpty()
        val tags = tagsText
            .replace("類型:", "")
            .replace("類型：", "")
            .split("、", ",", " ")
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("狀態") }

        val summary = doc.selectFirst(".item-info-summary .full_text")?.text()?.trim().orEmpty()
        val episodesText = doc.selectFirst(".picsize eps")?.text()?.trim().orEmpty()

        val relatedContainer = doc.selectFirst(".related-movies-list")
        val related = if (relatedContainer != null) parseCards(relatedContainer) else emptyList()

        return DramaDetail(
            id = id,
            title = title,
            coverUrl = coverUrl,
            status = status,
            tags = tags,
            summary = summary,
            episodesText = episodesText,
            related = related
        )
    }

    fun parsePlayData(html: String, fallbackId: String): PlayData {
        val markerIdx = html.indexOf("PlayMvData")
        if (markerIdx < 0) {
            throw IllegalStateException("找不到播放資料 (PlayMvData)")
        }
        val braceStart = html.indexOf('{', markerIdx)
        if (braceStart < 0) {
            throw IllegalStateException("PlayMvData 格式異常")
        }
        val block = extractBalancedBlock(html, braceStart, '{', '}')

        val id = Regex("""\bid\s*:\s*"([^"]*)"""").find(block)?.groupValues?.get(1) ?: fallbackId
        val count = Regex("""\bcount\s*:\s*(\d+)""").find(block)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val name = Regex("""\bname\s*:\s*"([^"]*)"""").find(block)?.groupValues?.get(1).orEmpty()

        val subtitlesMap = parseSubtitlesMap(block)
        val episodes = parseEpisodesArray(block, subtitlesMap)

        return PlayData(
            id = id,
            name = name,
            count = if (count > 0) count else episodes.size,
            episodes = episodes
        )
    }

    private fun parseSubtitlesMap(block: String): Map<Int, List<SubtitleTrack>> {
        val keyMatch = Regex("""\bsubtitles\s*:\s*\{""").find(block) ?: return emptyMap()
        val startIdx = keyMatch.range.last
        val jsonStr = extractBalancedBlock(block, startIdx, '{', '}')
        val obj = JSONObject(jsonStr)
        val result = mutableMapOf<Int, List<SubtitleTrack>>()
        for (key in obj.keys()) {
            val epNum = key.toIntOrNull() ?: continue
            val arr = obj.optJSONArray(key) ?: continue
            val tracks = mutableListOf<SubtitleTrack>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val src = EightMovieClient.resolveUrl(item.optString("src"))
                if (src.isNotEmpty()) {
                    tracks.add(
                        SubtitleTrack(
                            label = item.optString("label", "字幕"),
                            lang = item.optString("lang", ""),
                            src = src,
                            isDefault = item.optBoolean("isDefault", false)
                        )
                    )
                }
            }
            result[epNum] = tracks
        }
        return result
    }

    private fun parseEpisodesArray(
        block: String,
        subtitlesMap: Map<Int, List<SubtitleTrack>>
    ): List<EpisodeItem> {
        val keyMatch = Regex("""\bepisodes\s*:\s*\[""").find(block) ?: return emptyList()
        val startIdx = keyMatch.range.last
        val jsonStr = extractBalancedBlock(block, startIdx, '[', ']')
        val arr = JSONArray(jsonStr)
        val list = mutableListOf<EpisodeItem>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val epNum = item.optString("episode").toIntOrNull() ?: (i + 1)
            val title = item.optString("title", epNum.toString())
            val src = EightMovieClient.resolveUrl(item.optString("src"))
            val type = item.optString("type", "video/mp4")
            if (src.isNotEmpty()) {
                list.add(
                    EpisodeItem(
                        episodeNumber = epNum,
                        title = title,
                        videoUrl = src,
                        mimeType = type,
                        subtitles = subtitlesMap[epNum].orEmpty()
                    )
                )
            }
        }
        return list
    }

    private fun extractBalancedBlock(
        text: String,
        startIndex: Int,
        openChar: Char,
        closeChar: Char
    ): String {
        var depth = 0
        var inString = false
        var escaped = false
        for (i in startIndex until text.length) {
            val c = text[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (c == '\\' && inString) {
                escaped = true
                continue
            }
            if (c == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (c == openChar) depth++
                else if (c == closeChar) {
                    depth--
                    if (depth == 0) {
                        return text.substring(startIndex, i + 1)
                    }
                }
            }
        }
        throw IllegalStateException("Unclosed block starting at $startIndex")
    }
}
