package com.freestream.app.data.remote

import com.freestream.app.data.local.AppPreferences
import com.freestream.app.data.local.TitleLanguage
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AnimeListItem(
    @SerialName("_id") val id: String = "",
    @SerialName("title_english") val titleEnglish: String = "",
    @SerialName("title_japanese") val titleJapanese: String = "",
    val poster: String = "",
    val slug: String = "",
    val rating: String = "N/A",
    val type: String = "TV",
    val status: String = "",
    @SerialName("broadcast_day") val broadcastDay: String = "",
    @SerialName("release_date") val releaseDate: String = "",
    @SerialName("total_episodes") val totalEpisodes: String = "N/A",
    @SerialName("is_new_episode") val isNewEpisode: Boolean = false
) {
    val displayTitle: String
        get() = when (AppPreferences.titleLanguageState.value) {
            TitleLanguage.JAPANESE -> titleJapanese.ifBlank { titleEnglish.ifBlank { slug } }
            TitleLanguage.ENGLISH -> titleEnglish.ifBlank { titleJapanese.ifBlank { slug } }
        }
}

@Serializable
data class AnimeDetail(
    @SerialName("_id") val id: String = "",
    @SerialName("title_english") val titleEnglish: String = "",
    @SerialName("title_japanese") val titleJapanese: String = "",
    val poster: String = "",
    val slug: String = "",
    val rating: String = "N/A",
    val type: String = "TV",
    val status: String = "",
    @SerialName("broadcast_day") val broadcastDay: String = "",
    @SerialName("release_date") val releaseDate: String = "",
    @SerialName("total_episodes") val totalEpisodes: String = "N/A",
    @SerialName("is_new_episode") val isNewEpisode: Boolean = false,
    val producers: List<String> = emptyList(),
    val studio: String = "",
    val genres: List<String> = emptyList(),
    val synopsis: String = "",
    @SerialName("franchise_id") val franchiseId: String? = null,
    @SerialName("created_at") val createdAt: String = ""
) {
    val displayTitle: String
        get() = when (AppPreferences.titleLanguageState.value) {
            TitleLanguage.JAPANESE -> titleJapanese.ifBlank { titleEnglish.ifBlank { slug } }
            TitleLanguage.ENGLISH -> titleEnglish.ifBlank { titleJapanese.ifBlank { slug } }
        }
}

@Serializable
data class StreamSource(
    @SerialName("_id") val id: String = "",
    @SerialName("server_name") val serverName: String = "",
    val url: String = "",
    val quality: String = "480p"
)

@Serializable
data class EpisodeSummary(
    @SerialName("_id") val id: String = "",
    @SerialName("episode_number") val episodeNumber: Double = 0.0,
    val title: String = "",
    val thumbnail: String = "",
    val streams: List<StreamSource> = emptyList()
) {
    val formattedNumber: String
        get() = if (episodeNumber % 1.0 == 0.0) {
            episodeNumber.toInt().toString()
        } else {
            episodeNumber.toString()
        }
}

@Serializable
data class PopulatedAnimeRef(
    @SerialName("_id") val id: String = "",
    @SerialName("title_english") val titleEnglish: String = ""
)

@Serializable
data class EpisodeDetail(
    @SerialName("_id") val id: String = "",
    @SerialName("anime_id") val animeRef: PopulatedAnimeRef? = null,
    @SerialName("episode_number") val episodeNumber: Double = 0.0,
    val title: String = "",
    val thumbnail: String = "",
    val streams: List<StreamSource> = emptyList(),
    @SerialName("created_at") val createdAt: String = ""
) {
    val formattedNumber: String
        get() = if (episodeNumber % 1.0 == 0.0) {
            episodeNumber.toInt().toString()
        } else {
            episodeNumber.toString()
        }
}

@Serializable
data class PaginationMeta(
    @SerialName("current_page") val currentPage: Int = 1,
    @SerialName("total_pages") val totalPages: Int = 1,
    @SerialName("total_items") val totalItems: Int = 0,
    val limit: Int = 24
)

@Serializable
data class AnimeListResponse(
    val data: List<AnimeListItem> = emptyList(),
    val meta: PaginationMeta = PaginationMeta()
)

@Serializable
data class OngoingResponse(
    val ongoing: List<AnimeListItem> = emptyList()
)

@Serializable
data class TodayResponse(
    val day: String = "",
    val data: List<AnimeListItem> = emptyList()
)

@Serializable
data class AnimeDetailResponse(
    val data: AnimeDetail,
    val episodes: List<EpisodeSummary> = emptyList(),
    @SerialName("related_anime") val relatedAnime: List<AnimeListItem> = emptyList()
)

@Serializable
data class RecommendationsResponse(
    val data: List<AnimeListItem> = emptyList()
)

@Serializable
data class ReportStreamRequest(
    @SerialName("anime_id") val animeId: String,
    @SerialName("episode_id") val episodeId: String,
    val reason: String = "video_not_playing",
    val description: String = ""
)
