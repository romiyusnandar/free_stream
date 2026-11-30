package com.freestream.app.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

sealed interface ResolvedPlayback {
    data class NativeVideo(val videoUrl: String, val referer: String? = null) : ResolvedPlayback
    data class WebEmbed(val embedUrl: String) : ResolvedPlayback
}

object StreamExtractor {

    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val dataPageRegex = Regex("""data-page="([^"]+)"""")

    suspend fun resolve(embedUrl: String): ResolvedPlayback = withContext(Dispatchers.IO) {
        val lower = embedUrl.lowercase()

        // Already a direct video stream
        if (lower.contains(".mp4") || lower.contains(".m3u8")) {
            return@withContext ResolvedPlayback.NativeVideo(embedUrl)
        }

        // Extract direct Cloudflare R2 MP4/HLS stream from Filedon embed page (100% ad-free)
        if (lower.contains("filedon.")) {
            val extracted = runCatching { extractFiledonVideoUrl(embedUrl) }.getOrNull()
            if (!extracted.isNullOrBlank() && extracted.startsWith("http")) {
                return@withContext ResolvedPlayback.NativeVideo(
                    videoUrl = extracted,
                    referer = "https://filedon.co/"
                )
            }
        }

        ResolvedPlayback.WebEmbed(embedUrl)
    }

    private fun extractFiledonVideoUrl(embedUrl: String): String? {
        val request = Request.Builder()
            .url(embedUrl)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .build()

        val html = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            response.body?.string()
        } ?: return null

        val rawDataPage = dataPageRegex.find(html)?.groupValues?.getOrNull(1) ?: return null
        val decodedJson = rawDataPage
            .replace("&quot;", "\"")
            .replace("&#039;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")

        val root = Json.parseToJsonElement(decodedJson).jsonObject
        val props = root["props"]?.jsonObject ?: return null

        val hlsUrl = props["media"]?.jsonObject?.get("hls_url")?.jsonPrimitive?.content
            ?.takeIf { it.isNotBlank() && it != "null" }
        if (!hlsUrl.isNullOrBlank()) return hlsUrl

        return props["url"]?.jsonPrimitive?.content
            ?.takeIf { it.isNotBlank() && it != "null" }
    }
}
