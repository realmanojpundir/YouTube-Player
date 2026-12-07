/*
 * PlayTube Project Original (2026)
 * realmanojpundir-hub (GitHub.com/realmanojpundir-hub)
 * Licenced Under GPL-3.0+
*/
package com.realmanojpundir.youtubepro.data.repository

import com.realmanojpundir.youtubepro.BuildConfig
import com.realmanojpundir.youtubepro.data.network.GitHubRelease
import com.realmanojpundir.youtubepro.domain.repository.UpdateInfo
import com.realmanojpundir.youtubepro.domain.repository.UpdateRepository
import com.realmanojpundir.youtubepro.utils.PTLog
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

import io.ktor.client.request.headers

@Singleton
class UpdateRepositoryImpl @Inject constructor(
    private val client: HttpClient
) : UpdateRepository {

    private val _updateInfo = MutableStateFlow(UpdateInfo())
    override val updateInfo: StateFlow<UpdateInfo> = _updateInfo.asStateFlow()

    override suspend fun checkForUpdates() {
        try {
            val release: GitHubRelease = try {
                client.get("https://api.github.com/repos/realmanojpundir/YouTube-Player/releases/latest") {
                    headers {
                        append("Cache-Control", "no-cache")
                    }
                }.body()
            } catch (e: Exception) {
                PTLog.w("UpdateRepository", "Failed to fetch from YouTube-Player, trying YouTube-Pro", e)
                client.get("https://api.github.com/repos/realmanojpundir/YouTube-Pro/releases/latest") {
                    headers {
                        append("Cache-Control", "no-cache")
                    }
                }.body()
            }

            val latestVersion = release.tagName.removePrefix("v")
            val currentVersion = BuildConfig.VERSION_NAME

            val hasUpdate = isVersionNewer(currentVersion, latestVersion)

            val apkAsset = release.assets.find { it.name.endsWith(".apk", ignoreCase = true) }
            val apkDownloadUrl = apkAsset?.downloadUrl
                ?: "https://raw.githubusercontent.com/realmanojpundir/YouTube-Player/refs/heads/main/app/release/app-release.apk"

            _updateInfo.value = UpdateInfo(
                hasUpdate = hasUpdate,
                latestVersion = latestVersion,
                releaseNotes = release.body,
                updateUrl = release.htmlUrl,
                apkDownloadUrl = apkDownloadUrl
            )
            PTLog.d("UpdateRepository", "Check update complete. Current: $currentVersion, Latest: $latestVersion, HasUpdate: $hasUpdate")
        } catch (e: Exception) {
            PTLog.e("UpdateRepository", "Failed to check for updates", e)
        }
    }

    private fun isVersionNewer(current: String, latest: String): Boolean {
        val currentParts = current.split(".").mapNotNull { it.toIntOrNull() }
        val latestParts = latest.split(".").mapNotNull { it.toIntOrNull() }

        val size = maxOf(currentParts.size, latestParts.size)
        for (i in 0 until size) {
            val currentPart = currentParts.getOrElse(i) { 0 }
            val latestPart = latestParts.getOrElse(i) { 0 }
            if (latestPart > currentPart) return true
            if (latestPart < currentPart) return false
        }
        return false
    }
}
