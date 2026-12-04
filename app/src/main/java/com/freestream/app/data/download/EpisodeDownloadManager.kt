package com.freestream.app.data.download

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.core.net.toUri
import com.freestream.app.data.local.DownloadDao
import com.freestream.app.data.local.DownloadedEpisodeEntity
import com.freestream.app.data.remote.AnimeDetail
import com.freestream.app.data.remote.EpisodeSummary
import com.freestream.app.data.remote.StreamExtractor
import com.freestream.app.data.repository.AnimeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

object EpisodeDownloadManager {

    const val STATUS_QUEUED = "QUEUED"
    const val STATUS_DOWNLOADING = "DOWNLOADING"
    const val STATUS_COMPLETED = "COMPLETED"
    const val STATUS_FAILED = "FAILED"

    private const val MAX_CONCURRENT_DOWNLOADS = 2

    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private val queueScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queueMutex = Mutex()

    // In-memory cache of EpisodeSummary + AnimeDetail for queued batch items
    private data class QueuedMeta(
        val anime: AnimeDetail,
        val episode: EpisodeSummary,
        val preferredQuality: String?
    )

    private val pendingMetaMap = ConcurrentHashMap<String, QueuedMeta>()
    private val activeHlsJobs = ConcurrentHashMap<String, Job>()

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
        preferredQuality: String? = null,
        allowQueued: Boolean = false
    ): EnqueueResult = withContext(Dispatchers.IO) {
        val existing = downloadDao.getDownload(episode.id)
        if (existing != null &&
            (existing.status == STATUS_DOWNLOADING || (!allowQueued && existing.status == STATUS_QUEUED))
        ) {
            return@withContext EnqueueResult(false, "Episode ${episode.formattedNumber} sudah dalam antrian")
        }
        if (existing != null && existing.status == STATUS_COMPLETED && isLocalFileAccessible(context, existing.fileUri)) {
            return@withContext EnqueueResult(false, "Episode ${episode.formattedNumber} sudah terunduh")
        }

        val hasSupportedServer = episode.streams.any { StreamExtractor.isDownloadableServer(it) }
        if (!hasSupportedServer) {
            saveFailedRecord(
                downloadDao = downloadDao,
                anime = anime,
                episode = episode,
                quality = preferredQuality ?: "HD",
                reason = "Hanya tersedia server Mega (tidak mendukung direct download)"
            )
            return@withContext EnqueueResult(
                false,
                "Episode ${episode.formattedNumber} hanya memiliki server Mega"
            )
        }

        var resolved = StreamExtractor.resolveDownloadableStream(
            streams = episode.streams,
            preferredQuality = preferredQuality
        )
        var attempt = 1
        while (resolved == null && attempt < 3) {
            delay(800L * attempt)
            resolved = StreamExtractor.resolveDownloadableStream(
                streams = episode.streams,
                preferredQuality = preferredQuality
            )
            attempt++
        }

        if (resolved == null) {
            saveFailedRecord(
                downloadDao = downloadDao,
                anime = anime,
                episode = episode,
                quality = preferredQuality ?: "HD",
                reason = "Link video Filedon/VidHide gagal dimuat"
            )
            return@withContext EnqueueResult(
                false,
                "Link video tidak tersedia untuk Episode ${episode.formattedNumber}"
            )
        }

        val safeAnimeTitle = sanitizeFileName(anime.displayTitle).take(48).ifBlank { "Anime" }
        val safeQuality = sanitizeFileName(resolved.quality).ifBlank { "HD" }

        // Path A: VidHide / HLS fallback -> pure-Kotlin segment downloader to Downloads/FreeStream/*.ts
        if (resolved.isHls) {
            val hlsFileName = "$safeAnimeTitle - Ep ${episode.formattedNumber} ($safeQuality).ts"
            val appContext = context.applicationContext

            downloadDao.upsertDownload(
                DownloadedEpisodeEntity(
                    episodeId = episode.id,
                    animeSlug = anime.slug,
                    animeTitle = anime.displayTitle,
                    animePoster = anime.poster,
                    episodeNumber = episode.episodeNumber,
                    episodeTitle = episode.title.ifBlank { "Episode ${episode.formattedNumber}" },
                    quality = resolved.quality,
                    fileName = hlsFileName,
                    fileUri = "",
                    systemDownloadId = -2L, // Marks HLS download managed by HlsSegmentDownloader
                    status = STATUS_DOWNLOADING,
                    downloadedBytes = 0L,
                    totalBytes = 0L,
                    downloadedAt = System.currentTimeMillis(),
                    errorMessage = ""
                )
            )

            val job = queueScope.launch {
                try {
                    val result = HlsSegmentDownloader.downloadToPublicDownloads(
                        context = appContext,
                        playlistUrl = resolved.url,
                        referer = resolved.referer,
                        fileName = hlsFileName,
                        onProgress = { downloaded, estimatedTotal ->
                            downloadDao.updateDownloadState(
                                episodeId = episode.id,
                                status = STATUS_DOWNLOADING,
                                downloadedBytes = downloaded,
                                totalBytes = estimatedTotal,
                                fileUri = "",
                                errorMessage = ""
                            )
                        }
                    )
                    downloadDao.updateDownloadState(
                        episodeId = episode.id,
                        status = STATUS_COMPLETED,
                        downloadedBytes = result.totalBytes,
                        totalBytes = result.totalBytes,
                        fileUri = result.fileUri,
                        errorMessage = ""
                    )
                } catch (_: CancellationException) {
                    // User cancelled/deleted
                } catch (e: Exception) {
                    downloadDao.updateDownloadState(
                        episodeId = episode.id,
                        status = STATUS_FAILED,
                        downloadedBytes = 0L,
                        totalBytes = 0L,
                        fileUri = "",
                        errorMessage = e.localizedMessage ?: "Unduhan HLS VidHide gagal"
                    )
                } finally {
                    activeHlsJobs.remove(episode.id)
                    if (downloadDao.getQueuedDownloads().isNotEmpty()) {
                        drainQueue(appContext, downloadDao)
                    }
                }
            }
            activeHlsJobs[episode.id] = job
            return@withContext EnqueueResult(
                true,
                "Mengunduh Episode ${episode.formattedNumber} (${resolved.quality} • HLS)"
            )
        }

        // Path B: Direct MP4 (Filedon) -> Android system DownloadManager
        val fileName = "$safeAnimeTitle - Ep ${episode.formattedNumber} ($safeQuality).mp4"

        return@withContext runCatching {
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                val targetDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "FreeStream"
                )
                if (!targetDir.exists()) targetDir.mkdirs()
            }
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val request = DownloadManager.Request(resolved.url.toUri())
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
                    if (!resolved.referer.isNullOrBlank()) {
                        addRequestHeader("Referer", resolved.referer)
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
                    quality = resolved.quality,
                    fileName = fileName,
                    fileUri = fallbackPath,
                    systemDownloadId = downloadId,
                    status = STATUS_DOWNLOADING,
                    downloadedBytes = 0L,
                    totalBytes = 0L,
                    downloadedAt = System.currentTimeMillis(),
                    errorMessage = ""
                )
            )
            EnqueueResult(true, "Mengunduh Episode ${episode.formattedNumber} (${resolved.quality})")
        }.getOrElse { e ->
            val reason = e.localizedMessage ?: "Gagal memulai DownloadManager"
            saveFailedRecord(
                downloadDao = downloadDao,
                anime = anime,
                episode = episode,
                quality = resolved.quality,
                reason = reason
            )
            EnqueueResult(false, "Gagal memulai unduhan: $reason")
        }
    }

    /**
     * Queues multiple episodes as QUEUED and drains them with MAX_CONCURRENT_DOWNLOADS = 2,
     * resolving each episode's fresh Filedon MP4 URL right before it starts downloading.
     */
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
        val appContext = context.applicationContext

        for (ep in episodes.sortedBy { it.episodeNumber }) {
            val existing = downloadDao.getDownload(ep.id)
            if (existing != null &&
                (existing.status == STATUS_DOWNLOADING ||
                    existing.status == STATUS_QUEUED ||
                    (existing.status == STATUS_COMPLETED && isLocalFileAccessible(appContext, existing.fileUri)))
            ) {
                skipped++
                continue
            }

            val hasSupportedServer = ep.streams.any { StreamExtractor.isDownloadableServer(it) }
            if (!hasSupportedServer) {
                saveFailedRecord(
                    downloadDao = downloadDao,
                    anime = anime,
                    episode = ep,
                    quality = preferredQuality ?: "HD",
                    reason = "Hanya tersedia server Mega"
                )
                failed++
                continue
            }

            val safeAnimeTitle = sanitizeFileName(anime.displayTitle).take(48).ifBlank { "Anime" }
            val qualityLabel = preferredQuality?.ifBlank { "HD" } ?: "HD"
            val fileName = "$safeAnimeTitle - Ep ${ep.formattedNumber} ($qualityLabel).mp4"

            pendingMetaMap[ep.id] = QueuedMeta(anime, ep, preferredQuality)
            downloadDao.upsertDownload(
                DownloadedEpisodeEntity(
                    episodeId = ep.id,
                    animeSlug = anime.slug,
                    animeTitle = anime.displayTitle,
                    animePoster = anime.poster,
                    episodeNumber = ep.episodeNumber,
                    episodeTitle = ep.title.ifBlank { "Episode ${ep.formattedNumber}" },
                    quality = qualityLabel,
                    fileName = fileName,
                    fileUri = "",
                    systemDownloadId = -1L,
                    status = STATUS_QUEUED,
                    downloadedBytes = 0L,
                    totalBytes = 0L,
                    downloadedAt = System.currentTimeMillis(),
                    errorMessage = ""
                )
            )
            queued++
        }

        if (queued > 0) {
            queueScope.launch {
                drainQueue(appContext, downloadDao)
            }
        }

        BatchEnqueueResult(
            queuedCount = queued,
            skippedCount = skipped,
            failedCount = failed
        )
    }

    private suspend fun drainQueue(context: Context, downloadDao: DownloadDao) {
        queueMutex.withLock {
            val activeCount = downloadDao.getActiveDownloads().size
            val slotsAvailable = (MAX_CONCURRENT_DOWNLOADS - activeCount).coerceAtLeast(0)
            if (slotsAvailable <= 0) return

            val queuedItems = downloadDao.getQueuedDownloads().take(slotsAvailable)
            for (item in queuedItems) {
                val meta = pendingMetaMap.remove(item.episodeId)
                if (meta != null) {
                    enqueueEpisodeDownload(
                        context = context,
                        downloadDao = downloadDao,
                        anime = meta.anime,
                        episode = meta.episode,
                        preferredQuality = meta.preferredQuality,
                        allowQueued = true
                    )
                    delay(400L)
                } else {
                    // App was restarted while item was queued; mark failed so user can tap retry
                    downloadDao.updateDownloadState(
                        episodeId = item.episodeId,
                        status = STATUS_FAILED,
                        downloadedBytes = 0L,
                        totalBytes = 0L,
                        fileUri = "",
                        errorMessage = "Antrian terhenti • ketuk ulangi"
                    )
                }
            }
        }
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
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

        for (item in active) {
            if (item.systemDownloadId == -2L) {
                // HLS download: if app restarted and coroutine is no longer active, mark failed
                if (!activeHlsJobs.containsKey(item.episodeId)) {
                    downloadDao.updateDownloadState(
                        episodeId = item.episodeId,
                        status = STATUS_FAILED,
                        downloadedBytes = item.downloadedBytes,
                        totalBytes = item.totalBytes,
                        fileUri = item.fileUri,
                        errorMessage = "Unduhan HLS terhenti • ketuk ulangi"
                    )
                }
                continue
            }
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
                            fileUri = item.fileUri,
                            errorMessage = "Unduhan dibatalkan dari sistem"
                        )
                        return@use
                    }

                    val statusCol = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                    val reasonCol = cursor.getColumnIndex(DownloadManager.COLUMN_REASON)
                    val downloadedCol = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                    val totalCol = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                    val localUriCol = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)

                    val dmStatus = if (statusCol >= 0) cursor.getInt(statusCol) else DownloadManager.STATUS_RUNNING
                    val dmReason = if (reasonCol >= 0) cursor.getInt(reasonCol) else 0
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

                    val errorText = if (mappedStatus == STATUS_FAILED) {
                        mapDownloadFailureReason(dmReason)
                    } else {
                        ""
                    }

                    downloadDao.updateDownloadState(
                        episodeId = item.episodeId,
                        status = mappedStatus,
                        downloadedBytes = downloaded,
                        totalBytes = total,
                        fileUri = resolvedUri,
                        errorMessage = errorText
                    )
                }
            }
        }

        // Start next queued episodes if slots freed up
        if (downloadDao.getQueuedDownloads().isNotEmpty()) {
            drainQueue(context.applicationContext, downloadDao)
        }
    }

    suspend fun deleteDownload(
        context: Context,
        downloadDao: DownloadDao,
        item: DownloadedEpisodeEntity
    ) = withContext(Dispatchers.IO) {
        pendingMetaMap.remove(item.episodeId)
        activeHlsJobs.remove(item.episodeId)?.cancel()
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

    fun resolvePlayableUri(context: Context, item: DownloadedEpisodeEntity): Uri? {
        if (item.systemDownloadId > 0L) {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val dmUri = runCatching { dm.getUriForDownloadedFile(item.systemDownloadId) }.getOrNull()
            if (dmUri != null) return dmUri
        }
        if (item.fileUri.isNotBlank()) {
            return runCatching { Uri.parse(item.fileUri) }.getOrNull()
        }
        return null
    }

    /**
     * Resolves a verified, readable local URI (`content://` or `file://`) for a completed download.
     * Returns null if the file no longer exists or cannot be read from storage.
     */
    fun resolveAccessibleLocalUri(context: Context, item: DownloadedEpisodeEntity): String? {
        if (item.systemDownloadId > 0L) {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val dmUri = runCatching { dm.getUriForDownloadedFile(item.systemDownloadId) }.getOrNull()
            if (dmUri != null && isLocalFileAccessible(context, dmUri.toString())) {
                return dmUri.toString()
            }
        }
        if (item.fileUri.isNotBlank() && isLocalFileAccessible(context, item.fileUri)) {
            return item.fileUri
        }
        if (item.fileName.isNotBlank()) {
            val publicFile = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "FreeStream/${item.fileName}"
            )
            if (publicFile.exists() && publicFile.length() > 0L) {
                val fallbackUri = publicFile.toURI().toString()
                if (isLocalFileAccessible(context, fallbackUri)) {
                    return fallbackUri
                }
            }
        }
        return null
    }

    data class LocalPlaybackMatch(
        val entity: DownloadedEpisodeEntity,
        val playableUri: String? // null means DB says COMPLETED, but file is missing/inaccessible
    )

    /**
     * Strictly resolves whether an episode is already downloaded locally so playback NEVER
     * accidentally falls back to online streaming and consumes mobile data.
     *
     * 1. Syncs active DownloadManager tasks first (catches downloads finished while app was closed).
     * 2. Checks exact episodeId match.
     * 3. Falls back to matching imported local files by (animeSlug / normalized title + episodeNumber).
     */
    suspend fun findLocalDownloadForPlayback(
        context: Context,
        downloadDao: DownloadDao,
        episodeId: String,
        animeSlug: String? = null,
        animeTitle: String? = null,
        episodeNumber: Double? = null
    ): LocalPlaybackMatch? = withContext(Dispatchers.IO) {
        if (downloadDao.getActiveDownloads().isNotEmpty()) {
            runCatching { syncActiveDownloads(context.applicationContext, downloadDao) }
        }

        val direct = downloadDao.getDownload(episodeId)
        if (direct != null && direct.status == STATUS_COMPLETED) {
            val uri = resolveAccessibleLocalUri(context, direct)
            return@withContext LocalPlaybackMatch(entity = direct, playableUri = uri)
        }

        if (episodeNumber != null && (!animeSlug.isNullOrBlank() || !animeTitle.isNullOrBlank())) {
            val targetSlugNorm = normalizeMatchKey(animeSlug.orEmpty())
            val targetTitleNorm = normalizeMatchKey(animeTitle.orEmpty())
            val completed = downloadDao.getAllCompletedDownloads()
            val matched = completed.firstOrNull { item ->
                kotlin.math.abs(item.episodeNumber - episodeNumber) < 0.001 &&
                    isSameAnime(item, targetSlugNorm, targetTitleNorm)
            }
            if (matched != null) {
                val uri = resolveAccessibleLocalUri(context, matched)
                return@withContext LocalPlaybackMatch(entity = matched, playableUri = uri)
            }
        }

        null
    }

    private fun normalizeMatchKey(raw: String): String {
        return raw.lowercase().replace(Regex("""[^a-z0-9]+"""), "")
    }

    private fun isSameAnime(
        item: DownloadedEpisodeEntity,
        targetSlugNorm: String,
        targetTitleNorm: String
    ): Boolean {
        val itemSlugNorm = normalizeMatchKey(item.animeSlug)
        val itemTitleNorm = normalizeMatchKey(item.animeTitle)
        if (targetSlugNorm.isNotEmpty() && (itemSlugNorm == targetSlugNorm || itemTitleNorm == targetSlugNorm)) {
            return true
        }
        if (targetTitleNorm.isNotEmpty() && (itemTitleNorm == targetTitleNorm || itemSlugNorm == targetTitleNorm)) {
            return true
        }
        return false
    }

    fun openInExternalPlayer(context: Context, item: DownloadedEpisodeEntity) {
        val uri = resolvePlayableUri(context, item)
        if (uri == null) {
            Toast.makeText(context, "File video tidak ditemukan", Toast.LENGTH_SHORT).show()
            return
        }
        val mimeType = if (item.fileName.lowercase().endsWith(".ts")) "video/mp2t" else "video/mp4"
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Putar video dengan"))
        }.onFailure {
            Toast.makeText(context, "Tidak ada pemutar video eksternal ditemukan", Toast.LENGTH_SHORT).show()
        }
    }

    private val scannedFileRegex = Regex(
        """^(.+?)\s*-\s*Ep\s*([0-9]+(?:\.[0-9]+)?)\s*\(([^)]+)\)\.(mp4|ts)$""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Imports user-selected local `.mp4` / `.ts` videos via Android's Storage Access Framework
     * (OpenMultipleDocuments), requiring zero storage/media read permissions on all Android versions.
     */
    suspend fun importLocalVideosFromUris(
        context: Context,
        downloadDao: DownloadDao,
        uris: List<Uri>
    ): Int = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext 0

        val existingList = downloadDao.getAllDownloadsOnce()
        val existingFileNames = existingList.map { it.fileName.lowercase() }.toMutableSet()
        val existingUris = existingList.map { it.fileUri }.toMutableSet()
        var importedCount = 0

        for (uri in uris) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }

            var displayName = ""
            var fileSize = 0L
            runCatching {
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) displayName = cursor.getString(nameIdx).orEmpty()
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            fileSize = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                        }
                    }
                }
            }

            if (displayName.isBlank()) {
                displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Video.mp4"
            }
            val uriString = uri.toString()
            val lowerName = displayName.lowercase()
            if (lowerName in existingFileNames || uriString in existingUris) continue

            val entity = buildScannedEntity(
                fileName = displayName,
                fileUri = uriString,
                fileSize = fileSize,
                timestampMs = System.currentTimeMillis()
            )
            downloadDao.upsertDownload(entity)
            existingFileNames.add(lowerName)
            existingUris.add(uriString)
            importedCount++
        }

        importedCount
    }

    private fun buildScannedEntity(
        fileName: String,
        fileUri: String,
        fileSize: Long,
        timestampMs: Long
    ): DownloadedEpisodeEntity {
        val match = scannedFileRegex.find(fileName)
        val animeTitle = match?.groupValues?.getOrNull(1)?.trim()?.ifBlank { "Unduhan Lokal" }
            ?: fileName.substringBeforeLast('.')
        val epNum = match?.groupValues?.getOrNull(2)?.toDoubleOrNull() ?: 1.0
        val quality = match?.groupValues?.getOrNull(3)?.trim()?.ifBlank { "Lokal" } ?: "Lokal"
        val slug = animeTitle.lowercase()
            .replace(Regex("""[^a-z0-9]+"""), "-")
            .trim('-')
            .ifBlank { "local-downloads" }
        val episodeId = "local_${fileName.lowercase().hashCode()}"

        return DownloadedEpisodeEntity(
            episodeId = episodeId,
            animeSlug = slug,
            animeTitle = animeTitle,
            animePoster = "",
            episodeNumber = epNum,
            episodeTitle = "Episode ${if (epNum % 1.0 == 0.0) epNum.toInt() else epNum}",
            quality = quality,
            fileName = fileName,
            fileUri = fileUri,
            systemDownloadId = -3L,
            status = STATUS_COMPLETED,
            downloadedBytes = fileSize,
            totalBytes = fileSize,
            downloadedAt = timestampMs,
            errorMessage = ""
        )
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

    private suspend fun saveFailedRecord(
        downloadDao: DownloadDao,
        anime: AnimeDetail,
        episode: EpisodeSummary,
        quality: String,
        reason: String
    ) {
        val safeAnimeTitle = sanitizeFileName(anime.displayTitle).take(48).ifBlank { "Anime" }
        val safeQ = sanitizeFileName(quality).ifBlank { "HD" }
        downloadDao.upsertDownload(
            DownloadedEpisodeEntity(
                episodeId = episode.id,
                animeSlug = anime.slug,
                animeTitle = anime.displayTitle,
                animePoster = anime.poster,
                episodeNumber = episode.episodeNumber,
                episodeTitle = episode.title.ifBlank { "Episode ${episode.formattedNumber}" },
                quality = safeQ,
                fileName = "$safeAnimeTitle - Ep ${episode.formattedNumber} ($safeQ).mp4",
                fileUri = "",
                systemDownloadId = -1L,
                status = STATUS_FAILED,
                downloadedBytes = 0L,
                totalBytes = 0L,
                downloadedAt = System.currentTimeMillis(),
                errorMessage = reason
            )
        )
    }

    private fun mapDownloadFailureReason(reason: Int): String = when (reason) {
        403 -> "HTTP 403 • Akses ditolak / link kadaluarsa"
        404 -> "HTTP 404 • File tidak ditemukan di server"
        429 -> "HTTP 429 • Terlalu banyak permintaan (rate limit)"
        in 400..499 -> "HTTP $reason • Permintaan ditolak server"
        in 500..599 -> "HTTP $reason • Server sedang bermasalah"
        DownloadManager.ERROR_HTTP_DATA_ERROR -> "Koneksi jaringan terputus"
        DownloadManager.ERROR_TOO_MANY_REDIRECTS -> "Terlalu banyak pengalihan URL"
        DownloadManager.ERROR_INSUFFICIENT_SPACE -> "Penyimpanan perangkat penuh"
        DownloadManager.ERROR_FILE_ALREADY_EXISTS -> "File dengan nama sama sudah ada"
        DownloadManager.ERROR_CANNOT_RESUME -> "Unduhan tidak dapat dilanjutkan"
        DownloadManager.ERROR_FILE_ERROR -> "Gagal menulis file ke penyimpanan"
        else -> "Unduhan gagal (kode $reason)"
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.replace(Regex("""[\\/:*?"<>|]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}
