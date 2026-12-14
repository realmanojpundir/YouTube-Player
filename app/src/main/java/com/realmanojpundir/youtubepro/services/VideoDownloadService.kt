/*
 * PlayTube Project Original (2026)
 * realmanojpundir-hub (GitHub.com/realmanojpundir-hub)
 * Licenced Under GPL-3.0+
*/
package com.realmanojpundir.youtubepro.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Environment
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.realmanojpundir.youtubepro.data.local.MissionDao
import com.realmanojpundir.youtubepro.data.local.MissionStatus
import com.realmanojpundir.youtubepro.data.local.ChunkType
import com.realmanojpundir.youtubepro.data.local.DownloadDao
import com.realmanojpundir.youtubepro.data.local.DownloadStatus
import com.realmanojpundir.youtubepro.data.network.ParallelDownloader
import com.realmanojpundir.youtubepro.domain.repository.VideoRepository
import com.realmanojpundir.youtubepro.utils.Constants
import com.realmanojpundir.youtubepro.utils.NativeMediaMuxer
import com.realmanojpundir.youtubepro.utils.PTLog
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import okhttp3.OkHttpClient
import java.io.File
import java.net.URL
import javax.inject.Inject

@AndroidEntryPoint
class VideoDownloadService : Service() {

    @Inject lateinit var missionDao: MissionDao
    @Inject lateinit var downloadDao: DownloadDao
    @Inject lateinit var okHttpClient: OkHttpClient
    @Inject lateinit var videoRepository: VideoRepository
    
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var downloader: ParallelDownloader
    private val muxer = NativeMediaMuxer()
    
    private val activeMissions = java.util.concurrent.ConcurrentHashMap<Long, Job>()
    private var foregroundMissionId: Long = -1L

    private val notificationManager by lazy {
        getSystemService(NOTIFICATION_SERVICE) as NotificationManager
    }

    override fun onCreate() {
        super.onCreate()
        downloader = ParallelDownloader(okHttpClient, missionDao)
        createNotificationChannel()
        registerNetworkCallback()
        
        // Recover from stale states (app crash/kill)
        serviceScope.launch {
            try {
                missionDao.getAllMissions().first().forEach { mission ->
                    if (!activeMissions.containsKey(mission.id) &&
                        (mission.status == MissionStatus.DOWNLOADING || mission.status == MissionStatus.MUXING)
                    ) {
                        PTLog.d("VideoDownloadService", "Recovering stale mission ${mission.videoId}")
                        missionDao.updateStatus(mission.id, MissionStatus.PAUSED)
                        downloadDao.setDownloadStatus(mission.videoId, DownloadStatus.PAUSED)
                    }
                }
            } catch (e: Exception) {
                PTLog.e("VideoDownloadService", "Stale recovery failed", e)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val missionId = intent?.getLongExtra("missionId", -1L) ?: -1L
        
        when (action) {
            ACTION_START -> if (missionId != -1L) startMission(missionId)
            ACTION_STOP -> if (missionId != -1L) stopMission(missionId)
        }
        
        return START_REDELIVER_INTENT
    }

    private fun startMission(missionId: Long) {
        if (activeMissions.containsKey(missionId)) return

        val job = serviceScope.launch {
            try {
                var mission = missionDao.getMissionById(missionId) ?: return@launch
                
                updateNotification(missionId, "Preparing...", 0)
                
                val isAudioOnlyMission = mission.format?.contains("m4a", ignoreCase = true) == true ||
                        mission.format?.contains("aac", ignoreCase = true) == true ||
                        mission.format?.contains("mp3", ignoreCase = true) == true ||
                        mission.format?.contains("audio", ignoreCase = true) == true ||
                        mission.quality?.contains("kbps", ignoreCase = true) == true ||
                        mission.quality?.equals("audio", ignoreCase = true) == true

                val needsResolution = if (isAudioOnlyMission) {
                    mission.audioUrl.isNullOrBlank()
                } else {
                    mission.videoUrl.isNullOrBlank() || (!mission.subtitleLanguage.isNullOrBlank() && mission.subtitleUrl.isNullOrBlank())
                }

                // Resolve Metadata if URLs are missing (common for playlist downloads or retries)
                if (needsResolution) {
                    PTLog.d("VideoDownloadService", "Mission ${mission.videoId} missing URLs, resolving (isAudio: $isAudioOnlyMission)...")
                    val metadata = if (isAudioOnlyMission) {
                        fetchAudioStreamMetadata(mission.videoId, forceRefresh = false)
                            ?: fetchAudioStreamMetadata(mission.videoId, forceRefresh = true)
                    } else {
                        fetchStreamMetadata(mission.videoId, mission.quality, mission.subtitleLanguage, forceRefresh = false)
                            ?: fetchStreamMetadata(mission.videoId, mission.quality, mission.subtitleLanguage, forceRefresh = true)
                    }

                    if (metadata != null) {
                        val resolvedExtension = if (isAudioOnlyMission) "m4a" else if (metadata.format.contains("webm", ignoreCase = true)) "webm" else "mp4"
                        
                        val defaultMusicDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "YouTubePro").apply { if (!exists()) mkdirs() }
                        val cleanTitle = mission.title.replace(Regex("[\\\\/:*?\"<>|]"), "").trim().ifEmpty { mission.videoId }
                        val newFilePath = if (isAudioOnlyMission) {
                            File(defaultMusicDir, "$cleanTitle.$resolvedExtension").absolutePath
                        } else {
                            mission.outputFilePath ?: File(getExternalFilesDir(null), "${mission.videoId}.$resolvedExtension").absolutePath
                        }

                        val resolvedSubtitleUrl = metadata.subtitleUrl ?: mission.subtitleUrl
                        val resolvedSubtitleLang = metadata.subtitleLanguage ?: mission.subtitleLanguage
                        val resolvedSubtitlePath = if (!resolvedSubtitleUrl.isNullOrBlank()) {
                            mission.subtitlePath ?: File(defaultMusicDir, "${mission.videoId}_${resolvedSubtitleLang ?: "en"}.vtt").absolutePath
                        } else mission.subtitlePath

                        mission = mission.copy(
                            videoUrl = if (isAudioOnlyMission) "" else metadata.videoUrl,
                            audioUrl = metadata.audioUrl,
                            format = metadata.format,
                            quality = metadata.quality,
                            outputFilePath = newFilePath,
                            subtitleUrl = resolvedSubtitleUrl,
                            subtitlePath = resolvedSubtitlePath,
                            subtitleLanguage = resolvedSubtitleLang
                        )
                        missionDao.updateMission(mission)
                        
                        // Sync with main download table for UI consistency and offline playback
                        downloadDao.getDownloadById(mission.videoId)?.let { download ->
                            downloadDao.updateDownload(download.copy(
                                videoUrl = if (isAudioOnlyMission) "" else metadata.videoUrl,
                                audioUrl = metadata.audioUrl,
                                format = metadata.format,
                                quality = metadata.quality,
                                filePath = newFilePath,
                                subtitlePath = resolvedSubtitlePath,
                                subtitleLanguage = resolvedSubtitleLang
                            ))
                        }
                    } else if (if (isAudioOnlyMission) mission.audioUrl.isNullOrBlank() else mission.videoUrl.isNullOrBlank()) {
                        throw java.io.IOException("Failed to resolve stream metadata")
                    }
                }

                executeDownload(missionId, mission)
            } catch (e: Exception) {
                if (e is CancellationException) {
                    PTLog.d("VideoDownloadService", "Mission $missionId cancelled/paused")
                    missionDao.updateStatus(missionId, MissionStatus.PAUSED)
                    missionDao.getMissionById(missionId)?.let {
                        downloadDao.setDownloadStatus(it.videoId, DownloadStatus.PAUSED)
                    }
                    return@launch
                }

                PTLog.e("VideoDownloadService", "Mission $missionId encountered error", e)
                var finalException: Exception = e

                if (e is ExpiredUrlException) {
                    // Try to re-resolve with forced cache refresh and retry once
                    try {
                        PTLog.w("VideoDownloadService", "URL expired for mission $missionId, forcing refresh and retrying...")
                        val mission = missionDao.getMissionById(missionId) ?: throw e
                        val isAudioMission = mission.videoUrl.isNullOrBlank() || 
                                mission.format?.contains("m4a", true) == true || 
                                mission.format?.contains("aac", true) == true || 
                                mission.format?.contains("mp3", true) == true || 
                                mission.format?.contains("audio", true) == true || 
                                mission.quality?.contains("kbps", true) == true ||
                                mission.quality?.equals("audio", true) == true

                        val metadata = if (isAudioMission) {
                            fetchAudioStreamMetadata(mission.videoId, forceRefresh = true) ?: throw e
                        } else {
                            fetchStreamMetadata(mission.videoId, mission.quality, mission.subtitleLanguage, forceRefresh = true) ?: throw e
                        }
                        
                        val resolvedExtension = if (metadata.format.contains("webm", ignoreCase = true)) "webm" else if (isAudioMission) "m4a" else "mp4"
                        val defaultMusicDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "YouTubePro").apply { if (!exists()) mkdirs() }
                        val cleanTitle = mission.title.replace(Regex("[\\\\/:*?\"<>|]"), "").trim().ifEmpty { mission.videoId }
                        val newFilePath = mission.outputFilePath ?: File(defaultMusicDir, "$cleanTitle.$resolvedExtension").absolutePath
                        
                        val resolvedSubtitleUrl = metadata.subtitleUrl ?: mission.subtitleUrl
                        val resolvedSubtitleLang = metadata.subtitleLanguage ?: mission.subtitleLanguage
                        val resolvedSubtitlePath = if (!resolvedSubtitleUrl.isNullOrBlank()) {
                            mission.subtitlePath ?: File(defaultMusicDir, "${mission.videoId}_${resolvedSubtitleLang ?: "en"}.vtt").absolutePath
                        } else mission.subtitlePath

                        if (mission.format != metadata.format) {
                            missionDao.deleteChunksForMission(missionId)
                        }

                        val updatedMission = mission.copy(
                            videoUrl = metadata.videoUrl,
                            audioUrl = metadata.audioUrl,
                            format = metadata.format,
                            quality = metadata.quality,
                            outputFilePath = newFilePath,
                            subtitleUrl = resolvedSubtitleUrl,
                            subtitlePath = resolvedSubtitlePath,
                            subtitleLanguage = resolvedSubtitleLang
                        )
                        missionDao.updateMission(updatedMission)

                        downloadDao.getDownloadById(mission.videoId)?.let { download ->
                            downloadDao.updateDownload(download.copy(
                                videoUrl = metadata.videoUrl,
                                audioUrl = metadata.audioUrl,
                                format = metadata.format,
                                quality = metadata.quality,
                                filePath = newFilePath,
                                subtitlePath = resolvedSubtitlePath,
                                subtitleLanguage = resolvedSubtitleLang
                            ))
                        }

                        executeDownload(missionId, updatedMission)
                        return@launch
                    } catch (retryEx: Exception) {
                        if (retryEx is CancellationException) throw retryEx
                        PTLog.e("VideoDownloadService", "Retry failed for $missionId", retryEx)
                        finalException = retryEx
                    }
                }

                if (isTransientNetworkError(finalException)) {
                    PTLog.w("VideoDownloadService", "Transient network issue for mission $missionId; queuing for auto-resume on reconnect")
                    missionDao.updateStatus(missionId, MissionStatus.QUEUED)
                    missionDao.getMissionById(missionId)?.let {
                        downloadDao.setDownloadStatus(it.videoId, DownloadStatus.WAITING)
                    }
                    updateNotification(missionId, "Waiting for network...", 0, false)
                } else {
                    missionDao.updateStatus(missionId, MissionStatus.FAILED)
                    missionDao.getMissionById(missionId)?.let {
                        downloadDao.setDownloadStatus(it.videoId, DownloadStatus.FAILED)
                    }
                    val failureMsg = if (finalException.message?.contains("Insufficient storage", ignoreCase = true) == true) {
                        "Download failed: Insufficient storage"
                    } else {
                        "Download failed"
                    }
                    updateNotification(missionId, failureMsg, 0, true)
                }
            } finally {
                activeMissions.remove(missionId)
                val finalStatus = runCatching { missionDao.getMissionById(missionId)?.status }.getOrNull()
                val keepTerminalNotification = finalStatus == MissionStatus.COMPLETED || finalStatus == MissionStatus.FAILED
                val hasQueuedForNetwork = runCatching {
                    missionDao.getAllMissions().first().any { it.status == MissionStatus.QUEUED }
                }.getOrDefault(false)

                if (foregroundMissionId == missionId) {
                    val nextMissionId = activeMissions.keys.firstOrNull()
                    if (nextMissionId != null) {
                        promoteToForeground(nextMissionId)
                    } else if (!hasQueuedForNetwork) {
                        foregroundMissionId = -1L
                        if (keepTerminalNotification) {
                            stopForeground(STOP_FOREGROUND_DETACH)
                        } else {
                            stopForeground(STOP_FOREGROUND_REMOVE)
                        }
                        stopSelf()
                    }
                } else if (!hasQueuedForNetwork && !keepTerminalNotification) {
                    notificationManager.cancel(NOTIFICATION_ID_BASE + missionId.toInt())
                }
            }
        }
        
        activeMissions[missionId] = job
        if (foregroundMissionId == -1L) {
            foregroundMissionId = missionId
            startForeground(NOTIFICATION_ID_BASE + missionId.toInt(), createInitialNotification())
        } else {
            notificationManager.notify(NOTIFICATION_ID_BASE + missionId.toInt(), createInitialNotification())
        }
    }

    private val lastUpdateMap = mutableMapOf<Long, Long>()

    private suspend fun executeDownload(missionId: Long, mission: com.realmanojpundir.youtubepro.data.local.DownloadMissionEntity) {
        updateNotification(missionId, "Fetching size...", 0)
        
        val isAudioOnly = mission.videoUrl.isNullOrBlank() || 
                mission.format?.contains("mp3", ignoreCase = true) == true || 
                mission.format?.contains("m4a", ignoreCase = true) == true || 
                mission.format?.contains("aac", ignoreCase = true) == true || 
                mission.format?.contains("audio", ignoreCase = true) == true || 
                mission.quality?.contains("kbps", ignoreCase = true) == true ||
                mission.quality?.equals("audio", ignoreCase = true) == true

        val videoUrl = mission.videoUrl
        val downloadAudioUrl = mission.audioUrl ?: if (isAudioOnly) videoUrl else null

        if (videoUrl.isNullOrBlank() && downloadAudioUrl.isNullOrBlank()) {
            throw Exception("No valid download URL available for video or audio")
        }
        
        // Fetch sizes upfront
        val totalVideoSizeRemote = if (!isAudioOnly && !videoUrl.isNullOrBlank()) {
            val size = downloader.getFileSize(videoUrl)
            if (size == -403L) throw ExpiredUrlException()
            if (size <= 0) throw Exception("Failed to probe video size")
            size
        } else 0L
        
        val totalAudioSizeRemote = if (downloadAudioUrl != null) {
            val size = downloader.getFileSize(downloadAudioUrl)
            if (size == -403L) throw ExpiredUrlException()
            if (size <= 0) throw Exception("Failed to probe audio size")
            size
        } else 0L
        
        val combinedTotalSize = totalVideoSizeRemote + totalAudioSizeRemote
        
        missionDao.updateMission(mission.copy(totalBytes = combinedTotalSize, status = MissionStatus.DOWNLOADING))
        downloadDao.updateProgress(mission.videoId, DownloadStatus.DOWNLOADING, mission.downloadedBytes, combinedTotalSize)
        
        val videoFile = File(cacheDir, "${mission.videoId}_video.tmp")
        val audioFile = File(cacheDir, "${mission.videoId}_audio.tmp")
        
        // 1. Download Video
        val videoSize = try {
            if (!isAudioOnly && !videoUrl.isNullOrBlank()) {
                downloader.download(videoUrl, videoFile, missionId, ChunkType.VIDEO) { progress ->
                    val currentTime = System.currentTimeMillis()
                    val lastUpdate = lastUpdateMap[missionId] ?: 0L
                    
                    if (currentTime - lastUpdate >= 1000L || progress == combinedTotalSize) {
                        lastUpdateMap[missionId] = currentTime
                        val percent = if (combinedTotalSize > 0) (progress * 100 / combinedTotalSize).toInt() else 0
                        updateNotification(missionId, "Downloading video...", if (mission.audioUrl != null) percent / 2 else percent)
                        serviceScope.launch(Dispatchers.IO) {
                            missionDao.updateProgress(missionId, progress)
                            downloadDao.updateProgress(mission.videoId, DownloadStatus.DOWNLOADING, progress, combinedTotalSize)
                        }
                    }
                }
            } else 0L
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (e.message?.contains("403") == true) throw ExpiredUrlException()
            throw e
        }

        // 2. Download Audio if available
        var audioSize = 0L
        if (downloadAudioUrl != null) {
            audioSize = try {
                downloader.download(downloadAudioUrl, audioFile, missionId, ChunkType.AUDIO) { progress ->
                    val currentTotal = videoSize + progress
                    val currentTime = System.currentTimeMillis()
                    val lastUpdate = lastUpdateMap[missionId] ?: 0L

                    if (currentTime - lastUpdate >= 1000L || currentTotal == combinedTotalSize) {
                        lastUpdateMap[missionId] = currentTime
                        val percent = if (combinedTotalSize > 0) (currentTotal * 100 / combinedTotalSize).toInt() else 50
                        updateNotification(missionId, "Downloading audio...", percent)
                        serviceScope.launch(Dispatchers.IO) {
                            missionDao.updateProgress(missionId, currentTotal)
                            downloadDao.updateProgress(mission.videoId, DownloadStatus.DOWNLOADING, currentTotal, combinedTotalSize)
                        }
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (e.message?.contains("403") == true) throw ExpiredUrlException()
                throw e
            }
        }
        
        val finalTotal = videoSize + audioSize
        missionDao.updateMission(mission.copy(totalBytes = finalTotal))

        // 3. Muxing
        missionDao.updateStatus(missionId, MissionStatus.MUXING)
        updateNotification(missionId, "Processing...", 95)
        
        val finalFile = File(mission.outputFilePath ?: File(getExternalFilesDir(null), "${mission.videoId}.${if (isAudioOnly) "m4a" else if (mission.format?.contains("webm", true) == true) "webm" else "mp4"}").absolutePath)
        
        if (isAudioOnly) {
            if (finalFile.exists()) finalFile.delete()
            if (!audioFile.renameTo(finalFile)) {
                audioFile.copyTo(finalFile, overwrite = true)
            }
        } else if (mission.audioUrl != null) {
            muxer.mux(videoFile, audioFile, finalFile)
        } else {
            if (finalFile.exists()) finalFile.delete()
            if (!videoFile.renameTo(finalFile)) {
                videoFile.copyTo(finalFile, overwrite = true)
                videoFile.delete()
            }
        }
        
        if (videoFile.exists()) videoFile.delete()
        if (audioFile.exists()) audioFile.delete()

        // 4. Download Subtitles if present
        if (!mission.subtitleUrl.isNullOrBlank() && !mission.subtitlePath.isNullOrBlank()) {
            try {
                updateNotification(missionId, "Downloading subtitles...", 98)
                downloadSubtitleFile(mission.subtitleUrl, File(mission.subtitlePath))
                downloadDao.updateSubtitlePath(mission.videoId, mission.subtitlePath, mission.subtitleLanguage ?: "en")
            } catch (e: Exception) {
                PTLog.e("VideoDownloadService", "Failed to download subtitle for ${mission.videoId}", e)
            }
        }

        // 5. Download & Embed Thumbnail Artwork for Audio Files
        val isAudioFile = isAudioOnly || finalFile.extension.lowercase() in listOf("m4a", "mp3", "aac", "flac", "webm", "ogg", "opus")
        if (isAudioFile) {
            try {
                val downloadEntity = downloadDao.getDownloadById(mission.videoId)
                val thumbUrl = downloadEntity?.thumbnailUrl?.ifBlank { null }
                    ?: com.realmanojpundir.youtubepro.utils.VideoUtils.getBestThumbnailUrl(mission.videoId)
                if (thumbUrl.isNotBlank()) {
                    val imageBytes = withContext(Dispatchers.IO) {
                        try {
                            val request = okhttp3.Request.Builder().url(thumbUrl).build()
                            val resp = okHttpClient.newCall(request).execute()
                            if (resp.isSuccessful) resp.body.bytes() else null
                        } catch (_: Exception) {
                            try { URL(thumbUrl).readBytes() } catch (_: Exception) { null }
                        }
                    }

                    val artist = downloadEntity?.uploaderName?.ifBlank { null } ?: "YouTube Pro"
                    val localArtUri = com.realmanojpundir.youtubepro.utils.AudioMetadataTagger.embedAudioMetadata(
                        context = applicationContext,
                        audioFile = finalFile,
                        title = mission.title,
                        artist = artist,
                        rawImageBytes = imageBytes
                    )

                    if (localArtUri.isNotBlank() && downloadEntity != null) {
                        downloadDao.updateDownload(downloadEntity.copy(thumbnailUrl = localArtUri))
                    }
                }
            } catch (e: Exception) {
                PTLog.e("VideoDownloadService", "Error processing thumbnail embedding for audio file", e)
            }
        }

        missionDao.updateMission(mission.copy(totalBytes = finalTotal, status = MissionStatus.COMPLETED))
        downloadDao.updateProgress(mission.videoId, DownloadStatus.COMPLETED, finalTotal, finalTotal)

        android.media.MediaScannerConnection.scanFile(
            applicationContext,
            arrayOf(mission.outputFilePath),
            null
        ) { path, uri ->
            PTLog.d("VideoDownloadService", "Scanned completed download into MediaStore: $path -> $uri")
        }

        updateNotification(missionId, "Download complete", 100, true)
    }

    private suspend fun downloadSubtitleFile(url: String, outputFile: File) = withContext(Dispatchers.IO) {
        val (finalUrl, _) = com.realmanojpundir.youtubepro.utils.CaptionTrackResolver.normalizeSubtitleUrl(url)
        val request = okhttp3.Request.Builder()
            .url(finalUrl)
            .header("User-Agent", com.realmanojpundir.youtubepro.utils.Constants.DEFAULT_USER_AGENT)
            .build()
        val response = okHttpClient.newCall(request).execute()
        if (response.isSuccessful) {
            val rawBody = response.body.string()
            val cleanBody = if (rawBody.isNotBlank()) {
                com.realmanojpundir.youtubepro.utils.SubtitleSanitizer.sanitizeWebVtt(rawBody)
            } else "WEBVTT\n\n"
            outputFile.writeText(cleanBody, Charsets.UTF_8)
        } else {
            PTLog.e("VideoDownloadService", "Subtitle download failed with HTTP ${response.code}")
        }
    }

    private data class StreamMetadata(
        val videoUrl: String,
        val audioUrl: String?,
        val format: String,
        val quality: String,
        val subtitleUrl: String? = null,
        val subtitleLanguage: String? = null
    )

    private suspend fun fetchAudioStreamMetadata(
        videoId: String,
        forceRefresh: Boolean = false
    ): StreamMetadata? {
        return try {
            val bundle = videoRepository.getStreamBundle(videoId, forceRefresh = forceRefresh)
            val m4aStream = bundle.audioStreams.find { 
                it.format.contains("m4a", ignoreCase = true) || it.format.contains("aac", ignoreCase = true)
            } ?: bundle.audioStreams.find { 
                it.quality.contains("128", ignoreCase = true) 
            } ?: bundle.audioStreams.firstOrNull()

            val audioUrl = m4aStream?.url ?: bundle.bestAudioStreamUrl ?: return null
            StreamMetadata(
                videoUrl = "",
                audioUrl = audioUrl,
                format = "m4a",
                quality = m4aStream?.quality?.takeIf { it.isNotBlank() } ?: "128 kbps (M4A)"
            )
        } catch (e: Exception) {
            PTLog.e("VideoDownloadService", "Failed to fetch audio metadata for $videoId", e)
            null
        }
    }

    private suspend fun fetchStreamMetadata(
        videoId: String,
        preferredQuality: String?,
        preferredSubtitleLang: String? = null,
        forceRefresh: Boolean = false
    ): StreamMetadata? {
        return try {
            val bundle = videoRepository.getStreamBundle(videoId, forceRefresh = forceRefresh)
            val matchedSubtitle = if (!preferredSubtitleLang.isNullOrBlank() && bundle.subtitles.isNotEmpty()) {
                bundle.subtitles.find { it.id.equals(preferredSubtitleLang, ignoreCase = true) }
                    ?: bundle.subtitles.find { it.languageTag.equals(preferredSubtitleLang, ignoreCase = true) && !it.isAutoGenerated }
                    ?: bundle.subtitles.find { it.languageTag.equals(preferredSubtitleLang, ignoreCase = true) }
                    ?: bundle.subtitles.find { it.languageTag.startsWith(preferredSubtitleLang, ignoreCase = true) && !it.isAutoGenerated }
                    ?: bundle.subtitles.find { it.languageTag.startsWith(preferredSubtitleLang, ignoreCase = true) }
                    ?: bundle.subtitles.firstOrNull { !it.isAutoGenerated }
                    ?: bundle.subtitles.firstOrNull()
            } else null
            
            val videoStream = if (!preferredQuality.isNullOrBlank()) {
                bundle.videoStreams.find { it.quality.contains(preferredQuality, ignoreCase = true) }
                    ?: bundle.videoStreams.find { 
                        val res = it.quality.filter { c -> c.isDigit() }.toIntOrNull() ?: 0
                        val prefRes = preferredQuality.filter { c -> c.isDigit() }.toIntOrNull() ?: 0
                        res <= prefRes 
                    } ?: bundle.videoStreams.firstOrNull()
            } else {
                bundle.videoStreams.find { it.quality.contains("360") }
                    ?: bundle.videoStreams.find { it.quality.contains("480") }
                    ?: bundle.videoStreams.firstOrNull()
            }

            if (videoStream == null) return null

            val videoUrl = videoStream.url
            val format = videoStream.format
            val isWebm = format.contains("webm", ignoreCase = true)
            val audioUrl = if (videoStream.isAdaptive) {
                val compatibleStreams = bundle.audioStreams.filter { audio ->
                    if (isWebm) {
                        audio.format.contains("webm", ignoreCase = true) || 
                        audio.format.contains("opus", ignoreCase = true)
                    } else {
                        audio.format.contains("m4a", ignoreCase = true) || 
                        audio.format.contains("aac", ignoreCase = true)
                    }
                }

                val bestAudio = compatibleStreams.filter { it.trackType == "ORIGINAL" }
                    .maxByOrNull { it.quality.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 }
                    ?: compatibleStreams.maxByOrNull { it.quality.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 }
                
                bestAudio?.url
            } else null

            if (videoStream.isAdaptive && audioUrl == null) {
                val progressiveStream = bundle.videoStreams.find { !it.isAdaptive }
                if (progressiveStream != null) {
                    return StreamMetadata(
                        progressiveStream.url,
                        null,
                        progressiveStream.format,
                        progressiveStream.quality,
                        matchedSubtitle?.url,
                        matchedSubtitle?.languageTag ?: preferredSubtitleLang
                    )
                }
                return null
            }

            StreamMetadata(
                videoUrl,
                audioUrl,
                format,
                videoStream.quality,
                matchedSubtitle?.url,
                matchedSubtitle?.languageTag ?: preferredSubtitleLang
            )
        } catch (e: Exception) {
            PTLog.e("VideoDownloadService", "Failed to fetch metadata for $videoId", e)
            null
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val connectivityManager = getSystemService(CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun isTransientNetworkError(e: Throwable): Boolean {
        if (!isNetworkAvailable()) return true
        var current: Throwable? = e
        while (current != null) {
            if (current is java.net.UnknownHostException ||
                current is java.net.SocketTimeoutException ||
                current is java.net.ConnectException ||
                current is java.net.NoRouteToHostException ||
                current is java.net.SocketException ||
                current is javax.net.ssl.SSLException ||
                current is java.io.EOFException
            ) {
                return true
            }
            if (current is java.io.IOException &&
                current.message?.contains("Insufficient storage", ignoreCase = true) != true
            ) {
                return true
            }
            current = current.cause
        }
        return false
    }

    private class ExpiredUrlException : Exception("URL expired")

    private fun promoteToForeground(missionId: Long) {
        foregroundMissionId = missionId
        // Update notification to be ongoing and promoted
        val notification = createInitialNotification() // Or get current state if we cached it
        startForeground(NOTIFICATION_ID_BASE + missionId.toInt(), notification)
    }

    private fun stopMission(missionId: Long) {
        activeMissions[missionId]?.cancel()
        activeMissions.remove(missionId)
        notificationManager.cancel(NOTIFICATION_ID_BASE + missionId.toInt())
        
        serviceScope.launch {
            missionDao.updateStatus(missionId, MissionStatus.PAUSED)
        }
        
        if (foregroundMissionId == missionId) {
            foregroundMissionId = -1L
            val nextMissionId = activeMissions.keys.firstOrNull()
            if (nextMissionId != null) {
                promoteToForeground(nextMissionId)
            } else {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun updateNotification(missionId: Long, content: String, progress: Int, finished: Boolean = false) {
        val builder = NotificationCompat.Builder(this, Constants.DOWNLOAD_CHANNEL_ID)
            .setContentTitle("YouTube Pro Downloader")
            .setContentText(content)
            .setSmallIcon(if (finished) android.R.drawable.stat_sys_download_done else android.R.drawable.stat_sys_download)
            .setProgress(if (finished) 0 else 100, if (finished) 0 else progress, false)
            .setOngoing(!finished)
            .setAutoCancel(finished)
            
        notificationManager.notify(NOTIFICATION_ID_BASE + missionId.toInt(), builder.build())
    }

    private fun createInitialNotification(): Notification {
        return NotificationCompat.Builder(this, Constants.DOWNLOAD_CHANNEL_ID)
            .setContentTitle("YouTube Pro Downloader")
            .setContentText("Initializing mission...")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                Constants.DOWNLOAD_CHANNEL_ID,
                "Video Downloads",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private fun registerNetworkCallback() {
        val connectivityManager = getSystemService(CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                PTLog.d("VideoDownloadService", "Network restored! Checking for pending missions to auto-resume...")
                serviceScope.launch {
                    try {
                        val missions = missionDao.getAllMissions().first()
                        missions.forEach { mission ->
                            if (mission.status == MissionStatus.DOWNLOADING || mission.status == MissionStatus.QUEUED) {
                                if (!activeMissions.containsKey(mission.id)) {
                                    PTLog.d("VideoDownloadService", "Auto-resuming mission ${mission.id} for ${mission.videoId}")
                                    startMission(mission.id)
                                }
                            }
                        }
                    } catch (e: Exception) {
                        PTLog.e("VideoDownloadService", "Failed auto-resume on network available", e)
                    }
                }
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        try {
            connectivityManager.registerNetworkCallback(request, networkCallback!!)
        } catch (e: Exception) {
            PTLog.w("VideoDownloadService", "Failed to register network callback: ${e.message}")
        }
    }

    private fun unregisterNetworkCallback() {
        try {
            val connectivityManager = getSystemService(CONNECTIVITY_SERVICE) as? ConnectivityManager
            networkCallback?.let { connectivityManager?.unregisterNetworkCallback(it) }
        } catch (e: Exception) {
            PTLog.w("VideoDownloadService", "Error unregistering network callback: ${e.message}")
        } finally {
            networkCallback = null
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        unregisterNetworkCallback()
        serviceScope.cancel()
    }

    companion object {
        const val ACTION_START = "com.realmanojpundir.youtubepro.action.START_DOWNLOAD"
        const val ACTION_STOP = "com.realmanojpundir.youtubepro.action.STOP_DOWNLOAD"
        const val NOTIFICATION_ID_BASE = 1000
    }
}
