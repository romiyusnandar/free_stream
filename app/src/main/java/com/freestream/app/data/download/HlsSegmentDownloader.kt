package com.freestream.app.data.download

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.net.URI
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Pure-Kotlin HLS (.m3u8) segment downloader that fetches all MPEG-TS segments
 * (handling master playlists & optional AES-128 encryption) and writes a single
 * playable `.ts` video file directly into `Downloads/FreeStream/`.
 */
object HlsSegmentDownloader {

    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    data class HlsDownloadResult(
        val fileUri: String,
        val totalBytes: Long
    )

    private data class OutputTarget(
        val uri: Uri,
        val outputStream: OutputStream,
        val markComplete: () -> Unit,
        val deleteOnFailure: () -> Unit
    )

    suspend fun downloadToPublicDownloads(
        context: Context,
        playlistUrl: String,
        referer: String?,
        fileName: String,
        onProgress: suspend (downloadedBytes: Long, estimatedTotalBytes: Long) -> Unit
    ): HlsDownloadResult = withContext(Dispatchers.IO) {
        // 1. Fetch playlist (resolve master playlist if needed)
        val firstPlaylist = fetchText(playlistUrl, referer)
            ?: throw IllegalStateException("Gagal mengunduh playlist HLS")

        val (mediaPlaylistUrl, mediaPlaylistText) = if (firstPlaylist.contains("#EXT-X-STREAM-INF")) {
            val bestVariantUrl = pickBestVariantUrl(playlistUrl, firstPlaylist)
                ?: throw IllegalStateException("Variant HLS tidak ditemukan")
            val text = fetchText(bestVariantUrl, referer)
                ?: throw IllegalStateException("Gagal mengunduh media playlist HLS")
            bestVariantUrl to text
        } else {
            playlistUrl to firstPlaylist
        }

        // 2. Parse optional AES-128 key & segment list
        val aesKeyBytes = parseAes128KeyUrl(mediaPlaylistUrl, mediaPlaylistText)?.let { keyUrl ->
            fetchBytes(keyUrl, referer)
        }
        val mediaSequence = parseMediaSequence(mediaPlaylistText)
        val segments = parseSegmentUrls(mediaPlaylistUrl, mediaPlaylistText)
        if (segments.isEmpty()) {
            throw IllegalStateException("Segmen video HLS kosong")
        }

        // 3. Open output stream in public Downloads/FreeStream/
        val target = createPublicOutputTarget(context, fileName)
        var totalWritten = 0L

        try {
            target.outputStream.use { out ->
                val totalCount = segments.size
                var lastProgressTime = 0L

                segments.forEachIndexed { index, segUrl ->
                    ensureActive()
                    val rawBytes = fetchBytesWithRetry(segUrl, referer)
                        ?: throw IllegalStateException("Gagal mengunduh segmen ${index + 1}/$totalCount")

                    val finalBytes = if (aesKeyBytes != null && aesKeyBytes.size == 16) {
                        decryptAes128(rawBytes, aesKeyBytes, mediaSequence + index)
                    } else {
                        rawBytes
                    }

                    out.write(finalBytes)
                    totalWritten += finalBytes.size

                    val now = System.currentTimeMillis()
                    if (now - lastProgressTime >= 600L || index == totalCount - 1) {
                        lastProgressTime = now
                        val avgPerSeg = totalWritten / (index + 1)
                        val estimatedTotal = (avgPerSeg * totalCount).coerceAtLeast(totalWritten)
                        onProgress(totalWritten, estimatedTotal)
                    }
                }
                out.flush()
            }

            target.markComplete()
            HlsDownloadResult(
                fileUri = target.uri.toString(),
                totalBytes = totalWritten
            )
        } catch (e: CancellationException) {
            target.deleteOnFailure()
            throw e
        } catch (e: Exception) {
            target.deleteOnFailure()
            throw e
        }
    }

    private fun createPublicOutputTarget(context: Context, fileName: String): OutputTarget {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "video/mp2t")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/FreeStream")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Gagal membuat file di Downloads/FreeStream")
            val stream = resolver.openOutputStream(uri)
                ?: run {
                    resolver.delete(uri, null, null)
                    throw IllegalStateException("Gagal membuka stream file")
                }
            return OutputTarget(
                uri = uri,
                outputStream = stream,
                markComplete = {
                    val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                    runCatching { resolver.update(uri, done, null, null) }
                },
                deleteOnFailure = {
                    runCatching { resolver.delete(uri, null, null) }
                }
            )
        } else {
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "FreeStream"
            )
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, fileName)
            val stream = FileOutputStream(file)
            return OutputTarget(
                uri = Uri.fromFile(file),
                outputStream = stream,
                markComplete = {},
                deleteOnFailure = { runCatching { if (file.exists()) file.delete() } }
            )
        }
    }

    private fun pickBestVariantUrl(baseUrl: String, masterPlaylist: String): String? {
        val lines = masterPlaylist.lines().map { it.trim() }
        var bestBandwidth = -1L
        var bestUrl: String? = null
        var pendingBandwidth = 0L

        for (line in lines) {
            if (line.startsWith("#EXT-X-STREAM-INF")) {
                val bwMatch = Regex("""BANDWIDTH=(\d+)""").find(line)
                pendingBandwidth = bwMatch?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
            } else if (line.isNotEmpty() && !line.startsWith("#")) {
                val resolved = resolveUrl(baseUrl, line)
                if (pendingBandwidth >= bestBandwidth) {
                    bestBandwidth = pendingBandwidth
                    bestUrl = resolved
                }
                pendingBandwidth = 0L
            }
        }
        return bestUrl
    }

    private fun parseAes128KeyUrl(baseUrl: String, playlist: String): String? {
        val keyLine = playlist.lines().firstOrNull {
            it.trim().startsWith("#EXT-X-KEY") && it.contains("METHOD=AES-128", ignoreCase = true)
        } ?: return null
        val uriMatch = Regex("""URI="([^"]+)"""").find(keyLine) ?: return null
        return resolveUrl(baseUrl, uriMatch.groupValues[1])
    }

    private fun parseMediaSequence(playlist: String): Long {
        val seqLine = playlist.lines().firstOrNull { it.trim().startsWith("#EXT-X-MEDIA-SEQUENCE:") }
            ?: return 0L
        return seqLine.substringAfter(":").trim().toLongOrNull() ?: 0L
    }

    private fun parseSegmentUrls(baseUrl: String, playlist: String): List<String> {
        return playlist.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .map { resolveUrl(baseUrl, it) }
    }

    private fun resolveUrl(baseUrl: String, relativeOrAbs: String): String {
        if (relativeOrAbs.startsWith("http://") || relativeOrAbs.startsWith("https://")) {
            return relativeOrAbs
        }
        return runCatching { URI(baseUrl).resolve(relativeOrAbs).toString() }
            .getOrDefault(relativeOrAbs)
    }

    private fun buildRequest(url: String, referer: String?): Request {
        return Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .apply {
                if (!referer.isNullOrBlank()) {
                    header("Referer", referer)
                }
            }
            .build()
    }

    private fun fetchText(url: String, referer: String?): String? {
        return runCatching {
            client.newCall(buildRequest(url, referer)).execute().use { res ->
                if (!res.isSuccessful) return null
                res.body?.string()
            }
        }.getOrNull()
    }

    private fun fetchBytes(url: String, referer: String?): ByteArray? {
        return runCatching {
            client.newCall(buildRequest(url, referer)).execute().use { res ->
                if (!res.isSuccessful) return null
                res.body?.bytes()
            }
        }.getOrNull()
    }

    private suspend fun fetchBytesWithRetry(url: String, referer: String?): ByteArray? {
        repeat(3) { attempt ->
            val data = fetchBytes(url, referer)
            if (data != null && data.isNotEmpty()) return data
            if (attempt < 2) delay(500L * (attempt + 1))
        }
        return null
    }

    private fun decryptAes128(data: ByteArray, key: ByteArray, sequenceNumber: Long): ByteArray {
        val iv = ByteArray(16)
        var seq = sequenceNumber
        for (i in 15 downTo 8) {
            iv[i] = (seq and 0xFF).toByte()
            seq = seq ushr 8
        }
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        return cipher.doFinal(data)
    }
}
