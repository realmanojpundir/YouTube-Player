/*
 * PlayTube Project Original (2026)
 * realmanojpundir-hub (GitHub.com/realmanojpundir-hub)
 * Licenced Under GPL-3.0+
*/
package com.realmanojpundir.youtubepro.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.realmanojpundir.youtubepro.domain.model.VideoItem

@Entity(tableName = "feed_cache")
data class FeedCacheEntity(
    @PrimaryKey val feedKey: String, // e.g., "home_trending", "subs_all", "subs_channel_<id>"
    val videos: List<VideoItem>,
    val timestamp: Long = System.currentTimeMillis()
)
