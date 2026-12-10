package com.freestream.app.data.remote

import android.net.Uri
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

data class DownloadableStream(
    val url: String,
    val quality: String,
    val isHls: Boolean,
    val referer: String? = null
)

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
    private val packerRegex = Regex(
        """eval\(function\(p,a,c,k,e,d\)\{.*?\}\('(.*?)',(\d+),(\d+),'(.*?)'\.split\('\|'\)\)\)""",
        setOf(RegexOption.DOT_MATCHES_ALL)
    )
    private val linksJsonRegex = Regex("""var\s+links\s*=\s*(\{[^}]+\})""")
    private val m3u8UrlRegex = Regex("""https?://[^"'\\\s]+\.m3u8[^"'\\\s]*""")

    suspend fun resolve(embedUrl: String): ResolvedPlayback = withContext(Dispatchers.IO) {
        val lower = embedUrl.lowercase()

        // Already a direct video stream
        if (lower.contains(".mp4") || lower.contains(".m3u8")) {
            return@withContext ResolvedPlayback.NativeVideo(embedUrl)
        }

        // 1. Filedon: extract direct Cloudflare R2 MP4/HLS stream (100% ad-free)
        if (lower.contains("filedon.")) {
            val extracted = runCatching { extractFiledonVideoUrl(embedUrl) }.getOrNull()
            if (!extracted.isNullOrBlank() && extracted.startsWith("http")) {
                return@withContext ResolvedPlayback.NativeVideo(
                    videoUrl = extracted,
                    referer = "https://filedon.co/"
                )
            }
        }

        // 2. VidHide / EarnVids: follow redirects, unpack Dean Edwards JS if present,
        // or return final redirected URL so WebView doesn't block cross-domain mirror redirects
        if (lower.contains("vidhide") || lower.contains("earnvids")) {
            val (finalUrl, html) = runCatching { fetchHtmlWithFinalUrl(embedUrl) }.getOrNull()
                ?: (embedUrl to null)
            val extracted = if (!html.isNullOrBlank()) {
                runCatching { extractVidHideFromHtml(finalUrl, html) }.getOrNull()
            } else {
                null
            }
            if (!extracted.isNullOrBlank() && extracted.startsWith("http")) {
                val host = Uri.parse(finalUrl).host.orEmpty()
                return@withContext ResolvedPlayback.NativeVideo(
                    videoUrl = extracted,
                    referer = if (host.isNotBlank()) "https://$host/" else null
                )
            }
            return@withContext ResolvedPlayback.WebEmbed(finalUrl)
        }

        ResolvedPlayback.WebEmbed(embedUrl)
    }

    /**
     * Resolves the best downloadable stream for an episode:
     * 1. Filedon direct MP4 (fastest, downloaded via Android DownloadManager)
     * 2. Any direct .mp4 stream
     * 3. VidHide / EarnVids HLS (.m3u8) fallback (downloaded via HlsSegmentDownloader)
     * 4. Filedon HLS (.m3u8) fallback if no direct MP4 was exposed
     */
    suspend fun resolveDownloadableStream(
        streams: List<StreamSource>,
        preferredQuality: String? = null
    ): DownloadableStream? = withContext(Dispatchers.IO) {
        if (streams.isEmpty()) return@withContext null

        val mp4Candidates = buildList {
            if (!preferredQuality.isNullOrBlank()) {
                addAll(
                    streams.filter {
                        it.url.lowercase().contains("filedon.") &&
                            it.quality.equals(preferredQuality, ignoreCase = true)
                    }
                )
            }
            addAll(
                streams.filter { it.url.lowercase().contains("filedon.") }
                    .sortedBy { qualityPriority(it.quality) }
            )
            addAll(streams.filter { it.url.lowercase().contains(".mp4") })
        }.distinctBy { it.url }

        // Pass 1: Direct MP4 (Filedon or direct .mp4)
        for (candidate in mp4Candidates) {
            val lower = candidate.url.lowercase()
            if (lower.contains(".mp4")) {
                return@withContext DownloadableStream(
                    url = candidate.url,
                    quality = candidate.quality.ifBlank { "HD" },
                    isHls = false,
                    referer = null
                )
            }
            if (lower.contains("filedon.")) {
                val mp4Url = runCatching { extractFiledonDirectMp4(candidate.url) }.getOrNull()
                if (!mp4Url.isNullOrBlank() && mp4Url.startsWith("http") && !mp4Url.lowercase().contains(".m3u8")) {
                    return@withContext DownloadableStream(
                        url = mp4Url,
                        quality = candidate.quality.ifBlank { "HD" },
                        isHls = false,
                        referer = "https://filedon.co/"
                    )
                }
            }
        }

        // Pass 2: VidHide / EarnVids HLS fallback
        val hlsCandidates = buildList {
            if (!preferredQuality.isNullOrBlank()) {
                addAll(
                    streams.filter {
                        val l = it.url.lowercase()
                        (l.contains("vidhide") || l.contains("earnvids")) &&
                            it.quality.equals(preferredQuality, ignoreCase = true)
                    }
                )
            }
            addAll(
                streams.filter {
                    val l = it.url.lowercase()
                    l.contains("vidhide") || l.contains("earnvids") || l.contains(".m3u8")
                }.sortedBy { qualityPriority(it.quality) }
            )
            // Also fallback to Filedon HLS if direct MP4 wasn't available
            addAll(streams.filter { it.url.lowercase().contains("filedon.") })
        }.distinctBy { it.url }

        for (candidate in hlsCandidates) {
            val lower = candidate.url.lowercase()
            if (lower.contains(".m3u8")) {
                return@withContext DownloadableStream(
                    url = candidate.url,
                    quality = candidate.quality.ifBlank { "HD" },
                    isHls = true,
                    referer = null
                )
            }
            if (lower.contains("vidhide") || lower.contains("earnvids")) {
                val hlsUrl = runCatching { extractVidHideVideoUrl(candidate.url) }.getOrNull()
                if (!hlsUrl.isNullOrBlank() && hlsUrl.startsWith("http")) {
                    val host = Uri.parse(candidate.url).host.orEmpty()
                    return@withContext DownloadableStream(
                        url = hlsUrl,
                        quality = candidate.quality.ifBlank { "HD" },
                        isHls = true,
                        referer = if (host.isNotBlank()) "https://$host/" else null
                    )
                }
            }
            if (lower.contains("filedon.")) {
                val hlsUrl = runCatching { extractFiledonVideoUrl(candidate.url) }.getOrNull()
                if (!hlsUrl.isNullOrBlank() && hlsUrl.startsWith("http")) {
                    return@withContext DownloadableStream(
                        url = hlsUrl,
                        quality = candidate.quality.ifBlank { "HD" },
                        isHls = hlsUrl.lowercase().contains(".m3u8"),
                        referer = "https://filedon.co/"
                    )
                }
            }
        }
        null
    }

    fun isDownloadableServer(stream: StreamSource): Boolean {
        val l = stream.url.lowercase()
        return l.contains("filedon.") ||
            l.contains("vidhide") ||
            l.contains("earnvids") ||
            l.contains(".mp4") ||
            l.contains(".m3u8")
    }

    private fun qualityPriority(quality: String): Int = when {
        quality.contains("720") -> 0
        quality.contains("480") -> 1
        quality.contains("1080") -> 2
        quality.contains("360") -> 3
        else -> 4
    }

    private fun extractFiledonDirectMp4(embedUrl: String): String? {
        val html = fetchHtml(embedUrl) ?: return null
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

        val directUrl = props["url"]?.jsonPrimitive?.content
            ?.takeIf { it.isNotBlank() && it != "null" }
        if (!directUrl.isNullOrBlank()) return directUrl

        return props["media"]?.jsonObject?.get("url")?.jsonPrimitive?.content
            ?.takeIf { it.isNotBlank() && it != "null" }
    }

    private fun fetchHtml(url: String): String? {
        return fetchHtmlWithFinalUrl(url).second
    }

    private fun fetchHtmlWithFinalUrl(url: String): Pair<String, String?> {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .build()

        return client.newCall(request).execute().use { response ->
            val finalUrl = response.request.url.toString()
            if (!response.isSuccessful) return finalUrl to null
            finalUrl to response.body?.string()
        }
    }

    private fun extractFiledonVideoUrl(embedUrl: String): String? {
        val html = fetchHtml(embedUrl) ?: return null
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

    private fun extractVidHideVideoUrl(embedUrl: String): String? {
        val (finalUrl, html) = fetchHtmlWithFinalUrl(embedUrl)
        if (html.isNullOrBlank()) return null
        return extractVidHideFromHtml(finalUrl, html)
    }

    private fun extractVidHideFromHtml(embedUrl: String, html: String): String? {
        val match = packerRegex.find(html) ?: return null
        val payload = match.groupValues[1]
        val radix = match.groupValues[2].toIntOrNull() ?: return null
        val count = match.groupValues[3].toIntOrNull() ?: return null
        val symtab = match.groupValues[4].split("|")

        val unpacked = unpackDeanEdwards(payload, radix, count, symtab)
        val uri = Uri.parse(embedUrl)
        val origin = "${uri.scheme ?: "https"}://${uri.host.orEmpty()}"

        // Prefer links.hls4 (same-origin, fastest & most reliable), then hls3, then hls2
        val linksMatch = linksJsonRegex.find(unpacked)?.groupValues?.getOrNull(1)
        if (!linksMatch.isNullOrBlank()) {
            val linksObj = runCatching { Json.parseToJsonElement(linksMatch).jsonObject }.getOrNull()
            if (linksObj != null) {
                for (key in listOf("hls4", "hls3", "hls2")) {
                    val raw = linksObj[key]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                    if (!raw.isNullOrBlank()) {
                        return if (raw.startsWith("http")) raw else "$origin$raw"
                    }
                }
            }
        }

        return m3u8UrlRegex.find(unpacked)?.value
    }

    private fun unpackDeanEdwards(payload: String, radix: Int, count: Int, symtab: List<String>): String {
        val dict = HashMap<String, String>(count)
        for (i in 0 until count) {
            val word = symtab.getOrNull(i).orEmpty()
            if (word.isNotEmpty()) {
                dict[encodeBase(i, radix)] = word
            }
        }
        return Regex("""\b\w+\b""").replace(payload) { m ->
            dict[m.value] ?: m.value
        }
    }

    private fun encodeBase(value: Int, radix: Int): String {
        val alphabet = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
        if (value == 0) return "0"
        val sb = StringBuilder()
        var n = value
        while (n > 0) {
            sb.append(alphabet[n % radix])
            n /= radix
        }
        return sb.reverse().toString()
    }
}
