/*
 * PlayTube Project Original (2026)
 * realmanojpundir-hub (GitHub.com/realmanojpundir-hub)
 * Licenced Under GPL-3.0+
*/
package com.realmanojpundir.youtubepro.domain.usecase

import com.realmanojpundir.youtubepro.domain.model.PlaylistDetails
import com.realmanojpundir.youtubepro.domain.repository.VideoRepository
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

class GetPlaylistDetailsUseCase @Inject constructor(
    private val repository: VideoRepository
) {
    suspend operator fun invoke(playlistUrl: String): Result<PlaylistDetails> {
        return try {
            Result.success(repository.getPlaylistDetails(playlistUrl))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }
}
