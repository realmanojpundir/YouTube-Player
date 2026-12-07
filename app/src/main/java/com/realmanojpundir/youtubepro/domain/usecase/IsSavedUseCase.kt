/*
 * PlayTube Project Original (2026)
 * realmanojpundir-hub (GitHub.com/realmanojpundir-hub)
 * Licenced Under GPL-3.0+
*/
package com.realmanojpundir.youtubepro.domain.usecase

import com.realmanojpundir.youtubepro.domain.repository.LibraryRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class IsSavedUseCase @Inject constructor(
    private val repository: LibraryRepository
) {
    operator fun invoke(videoId: String): Flow<Boolean> = repository.isVideoInAnyLocalPlaylist(videoId)
}
