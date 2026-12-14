/*
 * PlayTube Project Original (2026)
 * realmanojpundir-hub (GitHub.com/realmanojpundir-hub)
 * Licenced Under GPL-3.0+
*/
package com.realmanojpundir.youtubepro.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

import com.realmanojpundir.youtubepro.domain.model.VideoItem

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val thumbnailUrl: String,
    val uploaderName: String,
    val filePath: String,
    val totalSize: Long,
    val downloadedSize: Long,
    val status: DownloadStatus,
    val quality: String?,
    val format: String?,
    val videoUrl: String?,
    val audioUrl: String? = null,
    val playlistId: String? = null,
    val playlistTitle: String? = null,
    val subtitlePath: String? = null,
    val subtitleLanguage: String? = null
) {
    fun toVideoItem(): VideoItem {
        val file = java.io.File(filePath)
        val localThumb = if (file.exists()) {
            val companionJpg = java.io.File(file.parentFile, "${file.nameWithoutExtension}.jpg")
            if (companionJpg.exists() && companionJpg.length() > 0L) {
                "file://${companionJpg.absolutePath}"
            } else {
                thumbnailUrl
            }
        } else {
            thumbnailUrl
        }
        return VideoItem(
            id = videoId,
            title = title,
            thumbnailUrl = localThumb,
            uploaderName = uploaderName,
            uploaderUrl = null,
            viewCount = 0,
            uploadDate = null,
            rawUploadDate = null,
            duration = 0,
            isShort = false
        )
    }
}

enum class DownloadStatus {
    WAITING, DOWNLOADING, COMPLETED, FAILED, PAUSED, PENDING
}
