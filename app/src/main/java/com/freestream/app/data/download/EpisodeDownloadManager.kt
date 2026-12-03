package com.freestream.app.data.download

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.core.net.toUri
import com.freestream.app.data.local.DownloadDao
import com.freestream.app.data.local.DownloadedEpisodeEntity
import com.freestream.app.data.remote.AnimeDetail
import com.freestream.app.data.remote.EpisodeSummary
import com.freestream.app.data.remote.StreamExtractor
import com.freestream.app.data.repository.AnimeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

object EpisodeDownloadManager {

    const val STATUS_DOWNLOADING = "DOWNLOADING"
    const val STATUS_COMPLETED = "COMPLETED"
    const val STATUS_FAILED = "FAILED"

    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    data class EnqueueResult(
        val success: Boolean,
        val message: String
    )

    data class BatchEnqueueResult(
        val queuedCount: Int,
        val skippedCount: Int,
        val failedCount: Int
    )

    suspend fun enqueueEpisodeDownload(
        context: Context,
        downloadDao: DownloadDao,
        anime: AnimeDetail,
        episode: EpisodeSummary,
        preferredQuality: String? = null
    ): EnqueueResult = withContext(Dispatchers.IO) {
        val existing = downloadDao.getDownload(episode.id)
        if (existing != null && existing.status == STATUS_DOWNLOADING) {
            return@withContext EnqueueResult(false, "Episode ${episode.formattedNumber} sedang diunduh")
        }
        if (existing != null && existing.status == STATUS_COMPLETED && isLocalFileAccessible(context, existing.fileUri)) {
            return@withContext EnqueueResult(false, "Episode ${episode.formattedNumber} sudah terunduh")
        }

        var mp4 = StreamExtractor.resolveDownloadableMp4(
            streams = episode.streams,
            preferredQuality = preferredQuality
        )
        var attempt = 1
        while (mp4 == null && attempt < 3) {
            delay(700L * attempt)
            mp4 = StreamExtractor.resolveDownloadableMp4(
                streams = episode.streams,
                preferredQuality = preferredQuality
            )
            attempt++
        }

        if (mp4 == null) {
            val safeAnimeTitle = sanitizeFileName(anime.displayTitle).take(48).ifBlank { "Anime" }
            val fallbackQ = preferredQuality?.ifBlank { "HD" } ?: "HD"
            downloadDao.upsertDownload(
                DownloadedEpisodeEntity(
                    episodeId = episode.id,
                    animeSlug = anime.slug,
                    animeTitle = anime.displayTitle,
                    animePoster = anime.poster,
                    episodeNumber = episode.episodeNumber,
                    episodeTitle = episode.title.ifBlank { "Episode ${episode.formattedNumber}" },
                    quality = fallbackQ,
                    fileName = "$safeAnimeTitle - Ep ${episode.formattedNumber} ($fallbackQ).mp4",
                    fileUri = "",
                    systemDownloadId = -1L,
                    status = STATUS_FAILED,
                    downloadedBytes = 0L,
                    totalBytes = 0L,
                    downloadedAt = System.currentTimeMillis()
                )
            )
            return@withContext EnqueueResult(
                false,
                "Server MP4 (Filedon) gagal dimuat untuk Episode ${episode.formattedNumber}"
            )
        }

        val safeAnimeTitle = sanitizeFileName(anime.displayTitle).take(48).ifBlank { "Anime" }
        val safeQuality = sanitizeFileName(mp4.quality).ifBlank { "HD" }
        val fileName = "$safeAnimeTitle - Ep ${episode.formattedNumber} ($safeQuality).mp4"

        return@withContext runCatching {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val request = DownloadManager.Request(mp4.url.toUri())
                .setTitle("${anime.displayTitle} • Ep ${episode.formattedNumber}")
                .setDescription("Mengunduh video ($safeQuality) ke Downloads/FreeStream")
                .setMimeType("video/mp4")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(
                    Environment.DIRECTORY_DOWNLOADS,
                    "FreeStream/$fileName"
                )
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)
                .addRequestHeader("User-Agent", USER_AGENT)
                .apply {
                    if (!mp4.referer.isNullOrBlank()) {
                        addRequestHeader("Referer", mp4.referer)
                    }
                }

            val downloadId = dm.enqueue(request)
            val fallbackPath = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "FreeStream/$fileName"
            ).toURI().toString()

            downloadDao.upsertDownload(
                DownloadedEpisodeEntity(
                    episodeId = episode.id,
                    animeSlug = anime.slug,
                    animeTitle = anime.displayTitle,
                    animePoster = anime.poster,
                    episodeNumber = episode.episodeNumber,
                    episodeTitle = episode.title.ifBlank { "Episode ${episode.formattedNumber}" },
                    quality = mp4.quality,
                    fileName = fileName,
                    fileUri = fallbackPath,
                    systemDownloadId = downloadId,
                    status = STATUS_DOWNLOADING,
                    downloadedBytes = 0L,
                    totalBytes = 0L,
                    downloadedAt = System.currentTimeMillis()
                )
            )
            EnqueueResult(true, "Mengunduh Episode ${episode.formattedNumber} (${mp4.quality})")
        }.getOrElse { e ->
            EnqueueResult(false, "Gagal memulai unduhan: ${e.localizedMessage ?: "error"}")
        }
    }

    suspend fun enqueueBatchDownloads(
        context: Context,
        downloadDao: DownloadDao,
        anime: AnimeDetail,
        episodes: List<EpisodeSummary>,
        preferredQuality: String? = null
    ): BatchEnqueueResult = withContext(Dispatchers.IO) {
        var queued = 0
        var skipped = 0
        var failed = 0

        for (ep in episodes.sortedBy { it.episodeNumber }) {
            val existing = downloadDao.getDownload(ep.id)
            if (existing != null &&
                (existing.status == STATUS_DOWNLOADING ||
                    (existing.status == STATUS_COMPLETED && isLocalFileAccessible(context, existing.fileUri)))
            ) {
                skipped++
                continue
            }

            val res = enqueueEpisodeDownload(
                context = context,
                downloadDao = downloadDao,
                anime = anime,
                episode = ep,
                preferredQuality = preferredQuality
            )
            if (res.success) queued++ else failed++
            delay(350L)
        }

        BatchEnqueueResult(
            queuedCount = queued,
            skippedCount = skipped,
            failedCount = failed
        )
    }

    suspend fun retryDownload(
        context: Context,
        repository: AnimeRepository,
        item: DownloadedEpisodeEntity
    ): EnqueueResult = withContext(Dispatchers.IO) {
        runCatching {
            val detail = repository.getAnimeDetail(item.animeSlug)
            val ep = detail.episodes.find { it.id == item.episodeId }
                ?: return@withContext EnqueueResult(false, "Episode ${item.formattedEpisodeNumber} tidak ditemukan")

            // Clean old failed download task if any
            if (item.systemDownloadId > 0L) {
                val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                runCatching { dm.remove(item.systemDownloadId) }
            }

            enqueueEpisodeDownload(
                context = context,
                downloadDao = repository.downloadDao,
                anime = detail.data,
                episode = ep,
                preferredQuality = item.quality.takeIf { it.isNotBlank() && it != "HD" }
            )
        }.getOrElse { e ->
            EnqueueResult(false, "Gagal mengulang unduhan: ${e.localizedMessage ?: "error"}")
        }
    }

    suspend fun syncActiveDownloads(
        context: Context,
        downloadDao: DownloadDao
    ) = withContext(Dispatchers.IO) {
        val active = downloadDao.getActiveDownloads()
        if (active.isEmpty()) return@withContext

        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        for (item in active) {
            if (item.systemDownloadId <= 0L) continue
            val query = DownloadManager.Query().setFilterById(item.systemDownloadId)
            runCatching {
                dm.query(query)?.use { cursor ->
                    if (!cursor.moveToFirst()) {
                        downloadDao.updateDownloadState(
                            episodeId = item.episodeId,
                            status = STATUS_FAILED,
                            downloadedBytes = item.downloadedBytes,
                            totalBytes = item.totalBytes,
                            fileUri = item.fileUri
                        )
                        return@use
                    }

                    val statusCol = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                    val downloadedCol = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                    val totalCol = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                    val localUriCol = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)

                    val dmStatus = if (statusCol >= 0) cursor.getInt(statusCol) else DownloadManager.STATUS_RUNNING
                    val downloaded = if (downloadedCol >= 0) cursor.getLong(downloadedCol).coerceAtLeast(0L) else 0L
                    val total = if (totalCol >= 0) cursor.getLong(totalCol).coerceAtLeast(0L) else 0L
                    val localUri = if (localUriCol >= 0) cursor.getString(localUriCol).orEmpty() else ""

                    val resolvedUri = when (dmStatus) {
                        DownloadManager.STATUS_SUCCESSFUL -> {
                            dm.getUriForDownloadedFile(item.systemDownloadId)?.toString()
                                ?: localUri.ifBlank { item.fileUri }
                        }
                        else -> localUri.ifBlank { item.fileUri }
                    }

                    val mappedStatus = when (dmStatus) {
                        DownloadManager.STATUS_SUCCESSFUL -> STATUS_COMPLETED
                        DownloadManager.STATUS_FAILED -> STATUS_FAILED
                        else -> STATUS_DOWNLOADING
                    }

                    downloadDao.updateDownloadState(
                        episodeId = item.episodeId,
                        status = mappedStatus,
                        downloadedBytes = downloaded,
                        totalBytes = total,
                        fileUri = resolvedUri
                    )
                }
            }
        }
    }

    suspend fun deleteDownload(
        context: Context,
        downloadDao: DownloadDao,
        item: DownloadedEpisodeEntity
    ) = withContext(Dispatchers.IO) {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        if (item.systemDownloadId > 0L) {
            runCatching { dm.remove(item.systemDownloadId) }
        }
        runCatching {
            val uri = Uri.parse(item.fileUri)
            when (uri.scheme) {
                "content" -> context.contentResolver.delete(uri, null, null)
                "file" -> uri.path?.let { File(it).delete() }
            }
        }
        runCatching {
            val publicFile = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "FreeStream/${item.fileName}"
            )
            if (publicFile.exists()) publicFile.delete()
        }
        downloadDao.deleteDownload(item.episodeId)
    }

    fun isLocalFileAccessible(context: Context, uriString: String): Boolean {
        if (uriString.isBlank()) return false
        return runCatching {
            val uri = Uri.parse(uriString)
            when (uri.scheme) {
                "content" -> {
                    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
                }
                "file" -> {
                    val path = uri.path ?: return false
                    File(path).exists() && File(path).length() > 0L
                }
                else -> false
            }
        }.getOrDefault(false)
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.replace(Regex("""[\\/:*?"<>|]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}
