/*
 * PlayTube Project Original (2026)
 * realmanojpundir-hub (GitHub.com/realmanojpundir-hub)
 * Licenced Under GPL-3.0+
*/
package com.realmanojpundir.youtubepro.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

import com.realmanojpundir.youtubepro.domain.model.VideoItem

@Entity(
    tableName = "favorites",
    indices = [Index(value = ["timestamp"])]
)
data class FavoriteEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val thumbnailUrl: String,
    val uploaderName: String,
    val timestamp: Long = System.currentTimeMillis()
) {
    fun toVideoItem() = VideoItem(
        id = videoId,
        title = title,
        thumbnailUrl = thumbnailUrl,
        uploaderName = uploaderName,
        uploaderUrl = null,
        viewCount = 0,
        uploadDate = null,
        rawUploadDate = null,
        duration = 0,
        isShort = false
    )
}
