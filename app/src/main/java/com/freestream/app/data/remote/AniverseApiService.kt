package com.freestream.app.data.remote

import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface AniverseApiService {

    @GET("anime")
    suspend fun getAnimeList(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 24,
        @Query("status") status: String? = null,
        @Query("day") day: String? = null,
        @Query("genre") genre: String? = null
    ): AnimeListResponse

    @GET("anime/search")
    suspend fun searchAnime(
        @Query("q") query: String
    ): List<AnimeListItem>

    @GET("anime/top")
    suspend fun getTopAnime(
        @Query("limit") limit: Int = 12
    ): List<AnimeListItem>

    @GET("anime/ongoing")
    suspend fun getOngoingAnime(): OngoingResponse

    @GET("anime/today")
    suspend fun getTodayAnime(): TodayResponse

    @GET("anime/{slugOrId}")
    suspend fun getAnimeDetail(
        @Path("slugOrId") slugOrId: String
    ): AnimeDetailResponse

    @GET("anime/{slugOrId}/recommendations")
    suspend fun getRecommendations(
        @Path("slugOrId") slugOrId: String,
        @Query("limit") limit: Int = 10
    ): RecommendationsResponse

    @GET("episode/anime/{slugOrId}")
    suspend fun getAnimeEpisodes(
        @Path("slugOrId") slugOrId: String
    ): List<EpisodeDetail>

    @GET("episode/{id}")
    suspend fun getEpisodeDetail(
        @Path("id") id: String
    ): EpisodeDetail

    @POST("report")
    suspend fun reportBrokenStream(
        @Body request: ReportStreamRequest
    ): ResponseBody
}
