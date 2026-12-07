/*
 * PlayTube Project Original (2026)
 * realmanojpundir-hub (GitHub.com/realmanojpundir-hub)
 * Licenced Under GPL-3.0+
*/
package com.realmanojpundir.youtubepro.domain.model

import androidx.compose.runtime.Stable
import androidx.annotation.Keep

@Keep
@Stable
data class CommentItem(
    val authorName: String,
    val authorThumbnailUrl: String?,
    val authorUrl: String?,
    val commentText: String,
    val publishedTime: String?,
    val likeCount: Int = 0,
    val isHeartedByUploader: Boolean = false,
    val replyCount: Int = 0,
    val commentId: String
)
