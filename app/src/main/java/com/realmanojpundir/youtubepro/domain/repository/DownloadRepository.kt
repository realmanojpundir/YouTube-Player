/*
 * PlayTube Project Original (2026)
 * realmanojpundir-hub (GitHub.com/realmanojpundir-hub)
 * Licenced Under GPL-3.0+
*/
package com.realmanojpundir.youtubepro.domain.repository

import com.realmanojpundir.youtubepro.data.local.DownloadEntity
import kotlinx.coroutines.flow.Flow

interface DownloadRepository {
    fun getAllDownloads(): Flow<List<DownloadEntity>>
    suspend fun getDownloadByVideoId(videoId: String): DownloadEntity?
    suspend fun getDownloadByVideoIdResilient(videoId: String): DownloadEntity?
    suspend fun startDownload(
        videoId: String,
        url: String?,
        title: String,
        thumbnailUrl: String,
        uploaderName: String,
        quality: String?,
        format: String?,
        audioUrl: String? = null,
        playlistId: String? = null,
        playlistTitle: String? = null,
        subtitleUrl: String? = null,
        subtitleLanguage: String? = null
    )
    suspend fun cancelDownload(videoId: String)
    suspend fun pauseDownload(videoId: String)
    suspend fun resumeDownload(videoId: String)
    suspend fun pauseAllActiveDownloads()
    suspend fun resumeAllPausedDownloads()
    suspend fun deleteDownload(videoId: String)
    suspend fun clearAllDownloads()
    suspend fun saveToPublicStorage(videoId: String): Result<Unit>
}
