/*
 * PlayTube Project Original (2026)
 * realmanojpundir-hub (GitHub.com/realmanojpundir-hub)
 * Licenced Under GPL-3.0+
*/
package com.realmanojpundir.youtubepro.workers

import com.realmanojpundir.youtubepro.data.local.DownloadDao
import com.realmanojpundir.youtubepro.data.local.DownloadStatus
import com.realmanojpundir.youtubepro.utils.PTLog
import kotlinx.coroutines.*
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VideoDownloadManager @Inject constructor(
    private val downloadDao: DownloadDao
) {
    private val missionScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeMissions = ConcurrentHashMap<String, Job>()

    fun isMissionActive(videoId: String): Boolean = activeMissions.containsKey(videoId)

    suspend fun runMission(videoId: String, block: suspend () -> Unit) {
        val job = kotlin.coroutines.coroutineContext[Job] ?: return
        activeMissions[videoId] = job
        try {
            block()
        } finally {
            activeMissions.remove(videoId)
        }
    }

    fun pauseMission(videoId: String) {
        PTLog.d("VideoDownloadManager", "Pausing mission $videoId")
        activeMissions[videoId]?.cancel()
        activeMissions.remove(videoId)
        missionScope.launch {
            downloadDao.setDownloadStatus(videoId, DownloadStatus.PAUSED)
        }
    }
}
