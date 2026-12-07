/*
 * PlayTube Project Original (2026)
 * realmanojpundir-hub (GitHub.com/realmanojpundir-hub)
 * Licenced Under GPL-3.0+
*/
package com.realmanojpundir.youtubepro.domain.model

import org.schabi.newpipe.extractor.Page
import androidx.compose.runtime.Stable
import androidx.annotation.Keep

@Keep
@Stable
data class ChannelDetails(
    val id: String,
    val name: String,
    val description: String?,
    val bannerUrl: String?,
    val avatarUrl: String?,
    val subscriberCount: Long?,
    val videos: List<VideoItem>,
    val nextVideosPage: Page? = null,
    val playlists: List<PlaylistItem> = emptyList()
)

@Keep
@Stable
data class ChannelInfoBasic(
    val id: String,
    val name: String,
    val avatarUrl: String?,
    val subscriberCount: Long?
)
