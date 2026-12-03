package com.eightmovie.app.data.model

data class DramaItem(
    val id: String,
    val title: String,
    val coverUrl: String,
    val episodesText: String = "",
    val isNew: Boolean = false
)

data class DramaCategory(
    val title: String,
    val path: String,
    val items: List<DramaItem>
)

data class HeroItem(
    val id: String,
    val title: String,
    val coverUrl: String
)

data class HomeData(
    val heroes: List<HeroItem>,
    val categories: List<DramaCategory>
)

data class TagItem(
    val name: String,
    val path: String,
    val tier: String = ""
)

data class UserProfile(
    val isLoggedIn: Boolean,
    val username: String = "",
    val memberId: String = "",
    val extraInfo: List<Pair<String, String>> = emptyList()
)

data class DramaDetail(
    val id: String,
    val title: String,
    val coverUrl: String,
    val status: String,
    val tags: List<String>,
    val summary: String,
    val episodesText: String,
    val related: List<DramaItem>
)

data class SubtitleTrack(
    val label: String,
    val lang: String,
    val src: String,
    val isDefault: Boolean
)

data class EpisodeItem(
    val episodeNumber: Int,
    val title: String,
    val videoUrl: String,
    val mimeType: String,
    val subtitles: List<SubtitleTrack> = emptyList()
)

data class PlayData(
    val id: String,
    val name: String,
    val count: Int,
    val episodes: List<EpisodeItem>
)

data class PagedDramaResult(
    val title: String,
    val items: List<DramaItem>,
    val currentPage: Int,
    val totalPages: Int
)
