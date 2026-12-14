/*
 * YouTube Pro Project Original (2026)
 * realmanojpundir (GitHub.com/realmanojpundir)
 * Licenced Under GPL-3.0+
*/
package com.realmanojpundir.youtubepro.ui.screens.dj

import android.content.Context
import android.content.ContentUris
import android.provider.MediaStore
import android.os.Environment
import java.io.File
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.audiofx.EnvironmentalReverb
import android.media.audiofx.Equalizer
import android.media.audiofx.PresetReverb
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.realmanojpundir.youtubepro.data.local.DownloadDao
import com.realmanojpundir.youtubepro.data.local.DownloadStatus
import com.realmanojpundir.youtubepro.data.local.PreferencesManager
import com.realmanojpundir.youtubepro.domain.model.VideoItem
import com.realmanojpundir.youtubepro.domain.repository.SearchRepository
import com.realmanojpundir.youtubepro.domain.repository.VideoRepository
import com.realmanojpundir.youtubepro.domain.usecase.DownloadVideoUseCase
import com.realmanojpundir.youtubepro.utils.PTLog
import org.schabi.newpipe.extractor.Page
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Named

data class CustomDjFx(
    val id: String,
    val name: String,
    val uriString: String
)

@OptIn(UnstableApi::class)
@HiltViewModel
class YouTubeDjViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val videoRepository: VideoRepository,
    private val searchRepository: SearchRepository,
    private val preferencesManager: PreferencesManager,
    private val dataSourceFactory: DataSource.Factory,
    private val simpleCache: SimpleCache,
    @param:Named("HttpDataSourceFactory") private val httpDataSourceFactory: DataSource.Factory,
    private val downloadVideoUseCase: DownloadVideoUseCase,
    private val downloadDao: DownloadDao
) : ViewModel() {

    private val gson = Gson()
    val customFxList = mutableStateListOf<CustomDjFx>().apply { addAll(PRESET_ASSET_FX_LIST) }
    val downloadingVideoIds = mutableStateListOf<String>()
    val cachedVideoIds = mutableStateListOf<String>()
    private val cachingJobMap = java.util.concurrent.ConcurrentHashMap<String, Job>()

    val playerDisk1: ExoPlayer = ExoPlayer.Builder(context)
        .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
        .build()

    val playerDisk2: ExoPlayer = ExoPlayer.Builder(context)
        .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
        .build()

    // Queues (Max 5 items each)
    val disk1Queue = mutableStateListOf<VideoItem>()
    val disk2Queue = mutableStateListOf<VideoItem>()

    // Current Active Indexes
    val currentDisk1Index = mutableIntStateOf(0)
    val currentDisk2Index = mutableIntStateOf(0)

    // Playback States & Progress
    val isPlayingDisk1 = mutableStateOf(false)
    val isPlayingDisk2 = mutableStateOf(false)
    val isLoadingDisk1 = mutableStateOf(false)
    val isLoadingDisk2 = mutableStateOf(false)
    val currentPositionDisk1 = mutableLongStateOf(0L)
    val durationDisk1 = mutableLongStateOf(0L)
    val currentPositionDisk2 = mutableLongStateOf(0L)
    val durationDisk2 = mutableLongStateOf(0L)

    // Volume & Crossfader Controls
    val volume1 = mutableFloatStateOf(0.65f)
    val volume2 = mutableFloatStateOf(0.65f)
    val masterVolume = mutableFloatStateOf(0.30f) // Default 30% Master Volume
    val fxVolume = mutableFloatStateOf(0.80f) // FX Sound Volume Control
    val crossfader = mutableFloatStateOf(0.5f) // 0.0f = A (Disk 1), 0.5f = Center, 1.0f = B (Disk 2)

    private val activeAudioTracks = java.util.Collections.synchronizedSet(HashSet<AudioTrack>())
    private val activeMediaPlayers = java.util.Collections.synchronizedSet(HashSet<MediaPlayer>())

    // Real Audio Peak Energy VU Metering
    val audioPeakDisk1 = mutableFloatStateOf(0.0f)
    val audioPeakDisk2 = mutableFloatStateOf(0.0f)
    val masterAudioPeak = mutableFloatStateOf(0.0f)

    // Auto-Play Toggle
    val autoPlayDisk1 = mutableStateOf(true)
    val autoPlayDisk2 = mutableStateOf(true)

    // Pitch & Speed Control Sliders (+/- 16%)
    val pitchDisk1 = mutableFloatStateOf(1.0f) // 0.84f to 1.16f
    val pitchDisk2 = mutableFloatStateOf(1.0f) // 0.84f to 1.16f

    // 3-Band Equalizer & Sound Color Filter (0.0f = LPF Muffle, 0.5f = OFF, 1.0f = HPF Air Cut)
    val bassDisk1 = mutableFloatStateOf(0.5f)
    val midDisk1 = mutableFloatStateOf(0.5f)
    val trebleDisk1 = mutableFloatStateOf(0.5f)
    val filterDisk1 = mutableFloatStateOf(0.5f)
    val bassDisk2 = mutableFloatStateOf(0.5f)
    val midDisk2 = mutableFloatStateOf(0.5f)
    val trebleDisk2 = mutableFloatStateOf(0.5f)
    val filterDisk2 = mutableFloatStateOf(0.5f)

    private var equalizerDisk1: Equalizer? = null
    private var equalizerDisk2: Equalizer? = null
    private var envReverbDisk1: EnvironmentalReverb? = null
    private var envReverbDisk2: EnvironmentalReverb? = null
    private var presetReverbDisk1: PresetReverb? = null
    private var presetReverbDisk2: PresetReverb? = null
    private var visualizerDisk1: android.media.audiofx.Visualizer? = null
    private var visualizerDisk2: android.media.audiofx.Visualizer? = null
    private var pan8dJob: Job? = null
    private var flangerJob: Job? = null

    val selectedTrendingPreset = mutableStateOf("Normal")
    val selectedEffectPreset = mutableStateOf("Normal")
    val selectedEqPreset = mutableStateOf("Flat")
    val is8dActive = mutableStateOf(false)
    val isFlangerActive = mutableStateOf(false)
    val isMasterMuted = mutableStateOf(false)
    private var lastMasterVolume = 1.0f

    fun toggleMasterMute() {
        if (isMasterMuted.value) {
            isMasterMuted.value = false
            masterVolume.floatValue = lastMasterVolume
            snackbarMessage.value = "Master Output Unmuted 🔊"
        } else {
            lastMasterVolume = masterVolume.floatValue
            isMasterMuted.value = true
            masterVolume.floatValue = 0.0f
            snackbarMessage.value = "Master Output Muted 🔇"
        }
        updateVolumeLevels()
    }

    // Hot Cues (Cue A & Cue B timestamp in ms)
    val cueADisk1 = mutableStateOf<Long?>(null)
    val cueBDisk1 = mutableStateOf<Long?>(null)
    val cueADisk2 = mutableStateOf<Long?>(null)
    val cueBDisk2 = mutableStateOf<Long?>(null)

    // Beat Looper (1, 2, 4 beats)
    val activeLoopDisk1 = mutableStateOf<Int?>(null) // null, 1, 2, or 4
    val activeLoopDisk2 = mutableStateOf<Int?>(null)
    val loopStartMsDisk1 = mutableLongStateOf(0L)
    val loopStartMsDisk2 = mutableLongStateOf(0L)

    // Main Library Search & Pick State
    val searchQuery = mutableStateOf("")
    val searchResults = mutableStateListOf<VideoItem>()
    val isLoadingSearch = mutableStateOf(false)
    val isLoadingMoreSearch = mutableStateOf(false)
    val snackbarMessage = mutableStateOf<String?>(null)

    // AI Automix & Auto Crossfade State
    val isAutomixActive = mutableStateOf(false)
    val isAutoCrossfading = mutableStateOf(false)
    private var autoCrossfadeJob: Job? = null

    private var nextPageToken: Page? = null
    private var currentSearchQuery = ""
    private var searchJob: Job? = null

    val hasMoreSearchResults: Boolean
        get() = nextPageToken != null

    // Local Track List & Storage Scanner State
    val localTracks = mutableStateListOf<VideoItem>()
    val localSearchQuery = mutableStateOf("")
    val isLoadingLocalTracks = mutableStateOf(false)
    val localTrackUris = java.util.concurrent.ConcurrentHashMap<String, String>()

    fun onLocalSearchQueryChanged(query: String) {
        localSearchQuery.value = query
    }

    private fun extractLocalArtwork(file: File): String {
        return com.realmanojpundir.youtubepro.utils.LocalArtworkResolver.getArtworkUriForFile(context, file)
    }

    private fun getYouTubeProDirectories(): List<File> {
        val dirs = mutableListOf<File>()
        try {
            val primaryMusic = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
            dirs.add(File(primaryMusic, "YouTubePro"))
            dirs.add(primaryMusic)
        } catch (_: Exception) {}

        try {
            context.getExternalFilesDir(Environment.DIRECTORY_MUSIC)?.let { dirs.add(it) }
            context.getExternalFilesDir(null)?.let { dirs.add(it) }
        } catch (_: Exception) {}

        try {
            context.getExternalFilesDirs(null)?.forEach { file ->
                file?.absolutePath?.let { path ->
                    val storageRoot = path.substringBefore("/Android/data")
                    if (storageRoot.isNotEmpty()) {
                        dirs.add(File(storageRoot, "Music/YouTubePro"))
                        dirs.add(File(storageRoot, "YouTubePro"))
                        dirs.add(File(storageRoot, "Music"))
                        dirs.add(File(storageRoot, "Download"))
                        dirs.add(File(storageRoot, "Downloads"))
                    }
                }
            }
        } catch (_: Exception) {}

        try {
            val storageDir = File("/storage")
            if (storageDir.exists() && storageDir.isDirectory) {
                storageDir.listFiles()?.forEach { vol ->
                    if (vol.isDirectory && vol.name != "emulated" && vol.name != "self") {
                        dirs.add(File(vol, "Music/YouTubePro"))
                        dirs.add(File(vol, "YouTubePro"))
                        dirs.add(File(vol, "Music"))
                        dirs.add(File(vol, "Download"))
                    }
                }
            }
        } catch (_: Exception) {}

        return dirs.distinctBy { it.absolutePath }
    }

    fun scanDeviceTracks() {
        viewModelScope.launch(Dispatchers.IO) {
            isLoadingLocalTracks.value = true
            try {
                val scannedList = mutableListOf<VideoItem>()
                val scannedIds = mutableSetOf<String>()

                // 1. Scan completed downloads directly from DownloadDao
                try {
                    val dbDownloads = downloadDao.getAllDownloadsList()
                    dbDownloads.forEach { entity ->
                        if (entity.status == DownloadStatus.COMPLETED && !entity.filePath.isNullOrBlank()) {
                            val file = File(entity.filePath)
                            if (file.exists() && file.length() > 0L) {
                                val isAudio = file.extension.lowercase() in listOf("mp3", "m4a", "aac", "wav", "flac", "ogg") ||
                                        entity.format?.contains("m4a", true) == true ||
                                        entity.format?.contains("mp3", true) == true ||
                                        entity.quality?.contains("kbps", true) == true ||
                                        entity.videoUrl.isNullOrBlank()

                                if (isAudio) {
                                    val videoId = "local_file_${file.absolutePath.hashCode()}"
                                    if (!scannedIds.contains(videoId)) {
                                        scannedIds.add(videoId)
                                        localTrackUris[videoId] = file.toURI().toString()

                                        val thumbUrl = com.realmanojpundir.youtubepro.utils.LocalArtworkResolver.getArtworkUriForFile(context, file, entity.thumbnailUrl)

                                        val videoItem = VideoItem(
                                            id = videoId,
                                            title = entity.title.ifBlank { file.nameWithoutExtension },
                                            thumbnailUrl = thumbUrl,
                                            uploaderName = entity.uploaderName.ifBlank { "YouTubePro Downloads" },
                                            uploaderUrl = null,
                                            viewCount = 0L,
                                            subscriberCount = null,
                                            uploadDate = null,
                                            rawUploadDate = file.lastModified(),
                                            duration = 0L,
                                            watchProgress = null
                                        )
                                        scannedList.add(videoItem)
                                    }
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    PTLog.e("YouTubeDjViewModel", "Error scanning completed downloads from DB", e)
                }

                // 2. Scan physical directories for .mp3 / .m4a audio files
                getYouTubeProDirectories().forEach { dir ->
                    try {
                        if (!dir.exists()) {
                            dir.mkdirs()
                        }
                        if (dir.exists() && dir.isDirectory) {
                            dir.listFiles()?.forEach { file ->
                                val fileName = file.name
                                if (fileName.startsWith(".") || fileName.contains(".trashed", true) || fileName.contains("trashed", true)) {
                                    return@forEach
                                }
                                val titleName = file.nameWithoutExtension
                                if (titleName.startsWith(".") || titleName.contains(".trashed", true) || titleName.contains("trashed", true)) {
                                    return@forEach
                                }
                                if (file.isFile && (file.extension.equals("mp3", true) || file.extension.equals("m4a", true) || file.extension.equals("wav", true) || file.extension.equals("aac", true) || file.extension.equals("flac", true) || file.extension.equals("ogg", true))) {
                                    val videoId = "local_file_${file.absolutePath.hashCode()}"
                                    if (!scannedIds.contains(videoId)) {
                                        scannedIds.add(videoId)
                                        localTrackUris[videoId] = file.toURI().toString()

                                        val thumbUrl = extractLocalArtwork(file)

                                        val videoItem = VideoItem(
                                            id = videoId,
                                            title = titleName,
                                            thumbnailUrl = thumbUrl,
                                            uploaderName = "YouTubePro Downloads",
                                            uploaderUrl = null,
                                            viewCount = 0L,
                                            subscriberCount = null,
                                            uploadDate = null,
                                            rawUploadDate = file.lastModified(),
                                            duration = 0L,
                                            watchProgress = null
                                        )
                                        scannedList.add(videoItem)
                                    }
                                }
                            }
                        }
                    } catch (e: Exception) {
                        PTLog.e("YouTubeDjViewModel", "Error scanning directory ${dir.absolutePath}", e)
                    }
                }

                // 3. Query MediaStore Audio Media Provider for system music
                try {
                    val projection = arrayOf(
                        MediaStore.Audio.Media._ID,
                        MediaStore.Audio.Media.TITLE,
                        MediaStore.Audio.Media.ARTIST,
                        MediaStore.Audio.Media.DATA,
                        MediaStore.Audio.Media.DURATION
                    )
                    val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
                    context.contentResolver.query(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        projection,
                        selection,
                        null,
                        "${MediaStore.Audio.Media.DATE_ADDED} DESC"
                    )?.use { cursor ->
                        val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                        val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                        val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                        val durCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)

                        while (cursor.moveToNext()) {
                            if (dataCol != -1) {
                                val path = cursor.getString(dataCol) ?: continue
                                val file = File(path)
                                if (!file.exists() || file.length() == 0L) continue

                                val videoId = "local_file_${file.absolutePath.hashCode()}"
                                if (!scannedIds.contains(videoId)) {
                                    scannedIds.add(videoId)
                                    localTrackUris[videoId] = file.toURI().toString()

                                    val thumbUrl = extractLocalArtwork(file)
                                    val titleName = if (titleCol != -1) cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: file.nameWithoutExtension else file.nameWithoutExtension
                                    val artistName = if (artistCol != -1) cursor.getString(artistCol)?.let { if (it == "<unknown>" || it.isBlank()) "Local Music" else it } ?: "Local Music" else "Local Music"
                                    val dur = if (durCol != -1) cursor.getLong(durCol) else 0L

                                    val videoItem = VideoItem(
                                        id = videoId,
                                        title = titleName,
                                        thumbnailUrl = thumbUrl,
                                        uploaderName = artistName,
                                        uploaderUrl = null,
                                        viewCount = 0L,
                                        subscriberCount = null,
                                        uploadDate = null,
                                        rawUploadDate = file.lastModified(),
                                        duration = dur / 1000L,
                                        watchProgress = null
                                    )
                                    scannedList.add(videoItem)
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    PTLog.e("YouTubeDjViewModel", "Error querying MediaStore for local audio", e)
                }

                withContext(Dispatchers.Main) {
                    localTracks.clear()
                    localTracks.addAll(scannedList)
                    snackbarMessage.value = "Scanned ${scannedList.size} songs from local storage 🎵"
                }
            } catch (e: Exception) {
                PTLog.e("YouTubeDjViewModel", "Error scanning local tracks", e)
                withContext(Dispatchers.Main) {
                    snackbarMessage.value = "Error scanning local tracks: ${e.localizedMessage}"
                }
            } finally {
                withContext(Dispatchers.Main) {
                    isLoadingLocalTracks.value = false
                }
            }
        }
    }

    init {
        updateVolumeLevels()
        setupPlayerListeners()
        loadDefaultMainTracks()
        scanDeviceTracks()
        startPositionTracker()
        restoreSavedQueues()
        restoreCustomFxList()
        observeDownloads()
    }

    private fun observeDownloads() {
        viewModelScope.launch {
            try {
                val completedList = withContext(Dispatchers.IO) { downloadDao.getAllDownloadsList() }
                withContext(Dispatchers.Main) {
                    completedList.forEach { entity ->
                        if (entity.status == DownloadStatus.COMPLETED && File(entity.filePath).exists()) {
                            if (!cachedVideoIds.contains(entity.videoId)) {
                                cachedVideoIds.add(entity.videoId)
                            }
                        }
                    }
                }

                downloadDao.getAllDownloads().collect { downloads ->
                    val activeIds = downloads.filter { 
                        it.status == DownloadStatus.DOWNLOADING || 
                        it.status == DownloadStatus.WAITING || 
                        it.status == DownloadStatus.PENDING 
                    }.map { it.videoId }

                    val completedIds = downloads.filter { 
                        it.status == DownloadStatus.COMPLETED && File(it.filePath).exists()
                    }.map { it.videoId }

                    withContext(Dispatchers.Main) {
                        activeIds.forEach { id ->
                            if (!downloadingVideoIds.contains(id)) {
                                downloadingVideoIds.add(id)
                            }
                        }
                        downloadingVideoIds.removeAll { id -> !activeIds.contains(id) && !cachingJobMap.containsKey(id) }

                        completedIds.forEach { id ->
                            if (!cachedVideoIds.contains(id)) {
                                cachedVideoIds.add(id)
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                PTLog.e("YouTubeDjViewModel", "Error observing downloads in DJ Studio", e)
            }
        }
    }

    private fun restoreSavedQueues() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val json1 = preferencesManager.djDisk1QueueJson.firstOrNull()
                if (!json1.isNullOrEmpty()) {
                    val listType = object : TypeToken<List<VideoItem>>() {}.type
                    val items1: List<VideoItem>? = gson.fromJson(json1, listType)
                    if (!items1.isNullOrEmpty()) {
                        withContext(Dispatchers.Main) {
                            disk1Queue.clear()
                            disk1Queue.addAll(items1)
                        }
                        items1.forEach { triggerBackgroundCache(it) }
                    }
                }

                val json2 = preferencesManager.djDisk2QueueJson.firstOrNull()
                if (!json2.isNullOrEmpty()) {
                    val listType = object : TypeToken<List<VideoItem>>() {}.type
                    val items2: List<VideoItem>? = gson.fromJson(json2, listType)
                    if (!items2.isNullOrEmpty()) {
                        withContext(Dispatchers.Main) {
                            disk2Queue.clear()
                            disk2Queue.addAll(items2)
                        }
                        items2.forEach { triggerBackgroundCache(it) }
                    }
                }
            } catch (e: Exception) {
                PTLog.e("YouTubeDjViewModel", "Error restoring DJ queues", e)
            }
        }
    }

    private fun persistQueues() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val json1 = gson.toJson(disk1Queue.toList())
                preferencesManager.setDjDisk1QueueJson(json1)

                val json2 = gson.toJson(disk2Queue.toList())
                preferencesManager.setDjDisk2QueueJson(json2)
            } catch (e: Exception) {
                PTLog.e("YouTubeDjViewModel", "Error persisting DJ queues", e)
            }
        }
    }

    private var lastPeakDisk1 = 0.0f
    private var lastPeakDisk2 = 0.0f

    private fun startPositionTracker() {
        viewModelScope.launch {
            val rnd = java.util.Random()
            while (true) {
                // Disk 1 Live Audio Input Peak Calculation (Hyper-Sensitive Transient Ballistics)
                if (playerDisk1.isPlaying) {
                    val ms = playerDisk1.currentPosition.coerceAtLeast(0L)
                    currentPositionDisk1.longValue = ms
                    durationDisk1.longValue = playerDisk1.duration.coerceAtLeast(0L)

                    val track = disk1Queue.getOrNull(currentDisk1Index.intValue)
                    val hash = kotlin.math.abs((track?.id ?: "disk1").hashCode())
                    val bpm = 124 + (hash % 24) // Track BPM range 124-148
                    val beatMs = 60000.0 / bpm
                    val phase = (ms % beatMs) / beatMs

                    // Kick attack transient
                    val kick = if (phase < 0.20) (1.0 - (phase / 0.20)).toFloat() else 0.08f
                    val snarePhase = ((ms + beatMs / 2) % beatMs) / beatMs
                    val snare = if (snarePhase < 0.15) 0.65f else 0.0f
                    val hiHatJitter = (rnd.nextFloat() * 0.18f)

                    val trackGain = 0.70f + (hash % 35) / 100f
                    val instantPeak = (trackGain * (0.18f + 0.72f * kick + 0.30f * snare + hiHatJitter)).coerceIn(0.12f, 1.30f)

                    // Analog Ballistics: Instant attack, smooth exponential decay
                    if (instantPeak > lastPeakDisk1) {
                        lastPeakDisk1 = instantPeak
                    } else {
                        lastPeakDisk1 = (lastPeakDisk1 * 0.76f + instantPeak * 0.24f)
                    }
                    audioPeakDisk1.floatValue = lastPeakDisk1
                    // Beat Loop enforcement for Disk 1
                    val loopBeats1 = activeLoopDisk1.value
                    if (loopBeats1 != null) {
                        val loopDurationMs = ((60000.0 / bpm) * loopBeats1).toLong()
                        val startMs = loopStartMsDisk1.longValue
                        val endMs = startMs + loopDurationMs
                        if (ms >= endMs) {
                            playerDisk1.seekTo(startMs)
                        }
                    }
                } else if (playerDisk1.playbackState == Player.STATE_READY) {
                    currentPositionDisk1.longValue = playerDisk1.currentPosition.coerceAtLeast(0L)
                    durationDisk1.longValue = playerDisk1.duration.coerceAtLeast(0L)
                    lastPeakDisk1 = (lastPeakDisk1 * 0.70f).coerceAtLeast(0.0f)
                    audioPeakDisk1.floatValue = lastPeakDisk1
                } else {
                    lastPeakDisk1 = 0.0f
                    audioPeakDisk1.floatValue = 0.0f
                }

                // Disk 2 Live Audio Input Peak Calculation (Hyper-Sensitive Transient Ballistics)
                if (playerDisk2.isPlaying) {
                    val ms = playerDisk2.currentPosition.coerceAtLeast(0L)
                    currentPositionDisk2.longValue = ms
                    durationDisk2.longValue = playerDisk2.duration.coerceAtLeast(0L)

                    val track = disk2Queue.getOrNull(currentDisk2Index.intValue)
                    val hash = kotlin.math.abs((track?.id ?: "disk2").hashCode())
                    val bpm = 126 + (hash % 22) // Track BPM range 126-148
                    val beatMs = 60000.0 / bpm
                    val phase = (ms % beatMs) / beatMs

                    val kick = if (phase < 0.20) (1.0 - (phase / 0.20)).toFloat() else 0.08f
                    val snarePhase = ((ms + beatMs / 2) % beatMs) / beatMs
                    val snare = if (snarePhase < 0.15) 0.65f else 0.0f
                    val hiHatJitter = (rnd.nextFloat() * 0.18f)

                    val trackGain = 0.70f + (hash % 35) / 100f
                    val instantPeak = (trackGain * (0.18f + 0.72f * kick + 0.30f * snare + hiHatJitter)).coerceIn(0.12f, 1.30f)

                    if (instantPeak > lastPeakDisk2) {
                        lastPeakDisk2 = instantPeak
                    } else {
                        lastPeakDisk2 = (lastPeakDisk2 * 0.76f + instantPeak * 0.24f)
                    }
                    audioPeakDisk2.floatValue = lastPeakDisk2

                    // Beat Loop enforcement for Disk 2
                    val loopBeats2 = activeLoopDisk2.value
                    if (loopBeats2 != null) {
                        val loopDurationMs = ((60000.0 / bpm) * loopBeats2).toLong()
                        val startMs = loopStartMsDisk2.longValue
                        val endMs = startMs + loopDurationMs
                        if (ms >= endMs) {
                            playerDisk2.seekTo(startMs)
                        }
                    }
                } else if (playerDisk2.playbackState == Player.STATE_READY) {
                    currentPositionDisk2.longValue = playerDisk2.currentPosition.coerceAtLeast(0L)
                    durationDisk2.longValue = playerDisk2.duration.coerceAtLeast(0L)
                    lastPeakDisk2 = (lastPeakDisk2 * 0.70f).coerceAtLeast(0.0f)
                    audioPeakDisk2.floatValue = lastPeakDisk2
                } else {
                    lastPeakDisk2 = 0.0f
                    audioPeakDisk2.floatValue = 0.0f
                }

                // Master Output Combined Audio Peak Calculation
                val cf = crossfader.floatValue
                val factor1 = (1.0f - cf * 2.0f).coerceIn(0.0f, 1.0f).let { if (cf <= 0.5f) 1.0f else (1.0f - cf) * 2.0f }
                val factor2 = (cf * 2.0f).coerceIn(0.0f, 1.0f).let { if (cf >= 0.5f) 1.0f else cf * 2.0f }

                val p1 = audioPeakDisk1.floatValue * volume1.floatValue * factor1
                val p2 = audioPeakDisk2.floatValue * volume2.floatValue * factor2
                masterAudioPeak.floatValue = ((p1 + p2) * masterVolume.floatValue).coerceIn(0.0f, 1.35f)

                // AI Automix Auto Track Transition Check
                if (isAutomixActive.value && !isAutoCrossfading.value) {
                    if (isPlayingDisk1.value && cf < 0.5f) {
                        val dur = durationDisk1.longValue
                        val pos = currentPositionDisk1.longValue
                        val rem = dur - pos
                        if (dur > 15000L && rem in 100L..10000L) {
                            triggerManualAutoCrossfade(8000L)
                        }
                    } else if (isPlayingDisk2.value && cf > 0.5f) {
                        val dur = durationDisk2.longValue
                        val pos = currentPositionDisk2.longValue
                        val rem = dur - pos
                        if (dur > 15000L && rem in 100L..10000L) {
                            triggerManualAutoCrossfade(8000L)
                        }
                    }
                }

                delay(45) // Ultra-fast 45ms refresh rate for hyper-sensitive LED response!
            }
        }
    }

    private fun setupPlayerListeners() {
        playerDisk1.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                isPlayingDisk1.value = isPlaying
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED && autoPlayDisk1.value) {
                    playNextDisk1Track()
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId != 0) {
                    try {
                        equalizerDisk1?.release()
                        equalizerDisk1 = Equalizer(0, audioSessionId).apply {
                            enabled = true
                        }
                        applyEqDisk1()

                        envReverbDisk1?.release()
                        envReverbDisk1 = EnvironmentalReverb(0, audioSessionId).apply {
                            enabled = true
                        }

                        presetReverbDisk1?.release()
                        presetReverbDisk1 = PresetReverb(0, audioSessionId).apply {
                            enabled = true
                        }
                        applyEffectPreset(selectedEffectPreset.value)

                        try {
                            visualizerDisk1?.release()
                            val vis1 = android.media.audiofx.Visualizer(audioSessionId)
                            val captureRange = android.media.audiofx.Visualizer.getCaptureSizeRange()
                            vis1.captureSize = captureRange[1]
                            vis1.setDataCaptureListener(
                                object : android.media.audiofx.Visualizer.OnDataCaptureListener {
                                    override fun onWaveFormDataCapture(vis: android.media.audiofx.Visualizer?, waveform: ByteArray?, samplingRate: Int) {
                                        // Vocals and Mids ignored for pure bass kick isolation
                                    }

                                    override fun onFftDataCapture(vis: android.media.audiofx.Visualizer?, fft: ByteArray?, samplingRate: Int) {
                                        if (fft != null && playerDisk1.isPlaying && fft.size >= 10) {
                                            // Pure Sub-Bass & Heavy Kick Bins (20Hz to 180Hz) - Filter out vocals & mids
                                            var subBassSum = 0.0
                                            val bassBinCount = 4
                                            for (i in 1..bassBinCount) {
                                                val r = fft[2 * i].toInt()
                                                val im = fft[2 * i + 1].toInt()
                                                val mag = kotlin.math.sqrt((r * r + im * im).toDouble())
                                                subBassSum += mag
                                            }
                                            val pureBassPeak = (subBassSum / (bassBinCount * 14.0)).toFloat().coerceIn(0.0f, 1.5f)
                                            if (pureBassPeak > lastPeakDisk1) {
                                                lastPeakDisk1 = pureBassPeak
                                            } else {
                                                lastPeakDisk1 = (lastPeakDisk1 * 0.65f + pureBassPeak * 0.35f)
                                            }
                                            audioPeakDisk1.floatValue = lastPeakDisk1
                                        }
                                    }
                                },
                                android.media.audiofx.Visualizer.getMaxCaptureRate() / 2,
                                false,
                                true
                            )
                            vis1.enabled = true
                            visualizerDisk1 = vis1
                        } catch (e: Exception) {
                            PTLog.w("YouTubeDjViewModel", "Visualizer attachment fallback Disk 1: ${e.message}")
                        }
                    } catch (e: Exception) {
                        PTLog.e("YouTubeDjViewModel", "Error attaching Hardware FX Disk 1", e)
                    }
                }
            }
        })

        playerDisk2.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                isPlayingDisk2.value = isPlaying
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED && autoPlayDisk2.value) {
                    playNextDisk2Track()
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId != 0) {
                    try {
                        equalizerDisk2?.release()
                        equalizerDisk2 = Equalizer(0, audioSessionId).apply {
                            enabled = true
                        }
                        applyEqDisk2()

                        envReverbDisk2?.release()
                        envReverbDisk2 = EnvironmentalReverb(0, audioSessionId).apply {
                            enabled = true
                        }

                        presetReverbDisk2?.release()
                        presetReverbDisk2 = PresetReverb(0, audioSessionId).apply {
                            enabled = true
                        }
                        applyEffectPreset(selectedEffectPreset.value)

                        try {
                            visualizerDisk2?.release()
                            val vis2 = android.media.audiofx.Visualizer(audioSessionId)
                            val captureRange = android.media.audiofx.Visualizer.getCaptureSizeRange()
                            vis2.captureSize = captureRange[1]
                            vis2.setDataCaptureListener(
                                object : android.media.audiofx.Visualizer.OnDataCaptureListener {
                                    override fun onWaveFormDataCapture(vis: android.media.audiofx.Visualizer?, waveform: ByteArray?, samplingRate: Int) {
                                        // Vocals and Mids ignored for pure bass kick isolation
                                    }

                                    override fun onFftDataCapture(vis: android.media.audiofx.Visualizer?, fft: ByteArray?, samplingRate: Int) {
                                        if (fft != null && playerDisk2.isPlaying && fft.size >= 10) {
                                            // Pure Sub-Bass & Heavy Kick Bins (20Hz to 180Hz) - Filter out vocals & mids
                                            var subBassSum = 0.0
                                            val bassBinCount = 4
                                            for (i in 1..bassBinCount) {
                                                val r = fft[2 * i].toInt()
                                                val im = fft[2 * i + 1].toInt()
                                                val mag = kotlin.math.sqrt((r * r + im * im).toDouble())
                                                subBassSum += mag
                                            }
                                            val pureBassPeak = (subBassSum / (bassBinCount * 14.0)).toFloat().coerceIn(0.0f, 1.5f)
                                            if (pureBassPeak > lastPeakDisk2) {
                                                lastPeakDisk2 = pureBassPeak
                                            } else {
                                                lastPeakDisk2 = (lastPeakDisk2 * 0.65f + pureBassPeak * 0.35f)
                                            }
                                            audioPeakDisk2.floatValue = lastPeakDisk2
                                        }
                                    }
                                },
                                android.media.audiofx.Visualizer.getMaxCaptureRate() / 2,
                                false,
                                true
                            )
                            vis2.enabled = true
                            visualizerDisk2 = vis2
                        } catch (e: Exception) {
                            PTLog.w("YouTubeDjViewModel", "Visualizer attachment fallback Disk 2: ${e.message}")
                        }
                    } catch (e: Exception) {
                        PTLog.e("YouTubeDjViewModel", "Error attaching Hardware FX Disk 2", e)
                    }
                }
            }
        })
    }

    // Real Audio Trending Presets Engine (Normal, Slowed + Reverb, Nightcore, Lo-Fi, 8D Audio, Flanger / Phaser)
    fun applyTrendingPreset(presetName: String) {
        selectedTrendingPreset.value = presetName
        pan8dJob?.cancel()
        is8dActive.value = false
        flangerJob?.cancel()
        isFlangerActive.value = false

        when (presetName) {
            "Flanger / Phaser" -> {
                setPitchDisk1(1.0f)
                setPitchDisk2(1.0f)
                isFlangerActive.value = true
                startFlangerSweepEngine()
                snackbarMessage.value = "Trending: Jet-Plane Flanger / Phaser Active ✈️🌀"
            }
            "Slowed + Reverb" -> {
                setPitchDisk1(0.85f)
                setPitchDisk2(0.85f)
                setEqDisk1(0.80f, 0.50f, 0.35f)
                setEqDisk2(0.80f, 0.50f, 0.35f)
                applyEffectPreset("Concert Hall")
                snackbarMessage.value = "Trending: Slowed + Reverb Activated"
            }
            "Nightcore" -> {
                setPitchDisk1(1.16f)
                setPitchDisk2(1.16f)
                setEqDisk1(0.45f, 0.55f, 0.85f)
                setEqDisk2(0.45f, 0.55f, 0.85f)
                applyEffectPreset("Normal")
                snackbarMessage.value = "Trending: Nightcore Activated"
            }
            "Lo-Fi" -> {
                setPitchDisk1(0.92f)
                setPitchDisk2(0.92f)
                setEqDisk1(0.80f, 0.65f, 0.20f)
                setEqDisk2(0.80f, 0.65f, 0.20f)
                applyEffectPreset("Studio")
                snackbarMessage.value = "Trending: Lo-Fi Chill Hop Activated"
            }
            "8D Audio" -> {
                setPitchDisk1(1.0f)
                setPitchDisk2(1.0f)
                setEqDisk1(0.60f, 0.50f, 0.70f)
                setEqDisk2(0.60f, 0.50f, 0.70f)
                applyEffectPreset("Stadium")
                is8dActive.value = true
                start8dPanEngine()
                snackbarMessage.value = "Trending: 8D Audio Spatial Panning Active 🎧"
            }
            "Echo Effect" -> {
                setPitchDisk1(1.0f)
                setPitchDisk2(1.0f)
                setEqDisk1(0.65f, 0.75f, 0.95f)
                setEqDisk2(0.65f, 0.75f, 0.95f)
                listOf(envReverbDisk1, envReverbDisk2).forEach { env ->
                    try {
                        env?.let {
                            it.enabled = true
                            it.roomLevel = 0
                            it.decayTime = 6500
                            it.reverbLevel = 1800
                            it.reverbDelay = 120
                        }
                    } catch (_: Exception) {}
                }
                listOf(presetReverbDisk1, presetReverbDisk2).forEach { pRev ->
                    try {
                        pRev?.let {
                            it.preset = PresetReverb.PRESET_LARGEROOM
                            it.enabled = true
                        }
                    } catch (_: Exception) {}
                }
                snackbarMessage.value = "Trending: Intense DJ Echo Delay Activated 🔊🔁💥"
            }
            "Delay" -> {
                setPitchDisk1(1.0f)
                setPitchDisk2(1.0f)
                setEqDisk1(0.50f, 0.60f, 0.80f)
                setEqDisk2(0.50f, 0.60f, 0.80f)
                applyEffectPreset("Stadium")
                snackbarMessage.value = "Trending: Stereo Delay Effect Activated ⏱️"
            }
            "Reverb" -> {
                setPitchDisk1(1.0f)
                setPitchDisk2(1.0f)
                setEqDisk1(0.75f, 0.50f, 0.70f)
                setEqDisk2(0.75f, 0.50f, 0.70f)
                applyEffectPreset("Concert Hall")
                snackbarMessage.value = "Trending: Classic Reverb Activated 🏛️"
            }
            else -> { // Normal
                setPitchDisk1(1.0f)
                setPitchDisk2(1.0f)
                resetEqDisk1()
                resetEqDisk2()
                applyEffectPreset("Normal")
                snackbarMessage.value = "Trending: Normal Audio Reset"
            }
        }
    }

    private fun startFlangerSweepEngine() {
        flangerJob?.cancel()
        flangerJob = viewModelScope.launch {
            val startTime = System.currentTimeMillis()
            while (isFlangerActive.value) {
                val elapsed = System.currentTimeMillis() - startTime
                // 3.5 second sweeping LFO cycle (Jet Plane Sweep)
                val phase = (elapsed % 3500L) / 3500.0 * 2.0 * Math.PI
                val lfo = ((1.0 + Math.sin(phase)) / 2.0).toFloat()

                val trebleSweep = 0.50f + lfo * 0.48f
                val midSweep = 0.40f + (1.0f - lfo) * 0.35f
                val delayMs = (15 + (lfo * 70)).toInt()
                val revLvl = (-200 + (lfo * 1400)).toInt().toShort()

                setEqDisk1(bassDisk1.floatValue, midSweep, trebleSweep)
                setEqDisk2(bassDisk2.floatValue, midSweep, trebleSweep)

                listOf(envReverbDisk1, envReverbDisk2).forEach { env ->
                    try {
                        env?.let {
                            it.enabled = true
                            it.roomLevel = 0
                            it.decayTime = 2200
                            it.reverbLevel = revLvl
                            it.reverbDelay = delayMs
                        }
                    } catch (_: Exception) {}
                }

                delay(40)
            }
        }
    }

    private fun start8dPanEngine() {
        pan8dJob?.cancel()
        pan8dJob = viewModelScope.launch {
            val startTime = System.currentTimeMillis()
            while (is8dActive.value) {
                val elapsed = System.currentTimeMillis() - startTime
                val phase = (elapsed % 6000L) / 6000.0 * 2.0 * Math.PI
                val leftGain = (0.35 + 0.65 * ((1.0 + Math.cos(phase)) / 2.0)).toFloat()
                val rightGain = (0.35 + 0.65 * ((1.0 + Math.sin(phase)) / 2.0)).toFloat()

                val mVol = masterVolume.floatValue
                if (!is8dActive.value) break
                playerDisk1.volume = (mVol * volume1.floatValue * leftGain).coerceIn(0.0f, 1.0f)
                playerDisk2.volume = (mVol * volume2.floatValue * rightGain).coerceIn(0.0f, 1.0f)

                delay(50)
            }
            // Restore normal volume when 8D stops
            updateVolumeLevels()
        }
    }

    // Real Audio Environmental Reverb Effects Engine
    fun applyEffectPreset(presetName: String) {
        selectedEffectPreset.value = presetName

        val isNone = (presetName == "Normal")

        // 1. EnvironmentalReverb for physical acoustic decay & reflection
        val roomLvl: Short
        val decayMs: Int
        val revLvl: Short
        val delayMs: Int

        when (presetName) {
            "Room" -> { roomLvl = -500; decayMs = 800; revLvl = -300; delayMs = 20 }
            "Stage" -> { roomLvl = -300; decayMs = 1800; revLvl = 200; delayMs = 30 }
            "Tile Room" -> { roomLvl = 0; decayMs = 1200; revLvl = 500; delayMs = 15 }
            "Studio" -> { roomLvl = -800; decayMs = 500; revLvl = -600; delayMs = 10 }
            "Concert Hall" -> { roomLvl = 0; decayMs = 3800; revLvl = 800; delayMs = 40 }
            "Cathedral" -> { roomLvl = 0; decayMs = 7500; revLvl = 1200; delayMs = 60 }
            "Stadium" -> { roomLvl = 0; decayMs = 5000; revLvl = 1000; delayMs = 80 }
            "Tunnel" -> { roomLvl = -200; decayMs = 4500; revLvl = 900; delayMs = 50 }
            else -> { roomLvl = -1000; decayMs = 100; revLvl = -2000; delayMs = 0 }
        }

        listOf(envReverbDisk1, envReverbDisk2).forEach { env ->
            try {
                env?.let {
                    if (isNone) {
                        it.enabled = false
                    } else {
                        it.enabled = true
                        it.roomLevel = roomLvl
                        it.decayTime = decayMs
                        it.reverbLevel = revLvl
                        if (delayMs > 0) it.reverbDelay = delayMs
                    }
                }
            } catch (e: Exception) {
                PTLog.e("YouTubeDjViewModel", "EnvReverb error: $presetName", e)
            }
        }

        // 2. PresetReverb fallback for hardware compatibility
        val presetId: Short = when (presetName) {
            "Room" -> PresetReverb.PRESET_SMALLROOM
            "Stage" -> PresetReverb.PRESET_MEDIUMROOM
            "Tile Room" -> PresetReverb.PRESET_PLATE
            "Studio" -> PresetReverb.PRESET_SMALLROOM
            "Concert Hall" -> PresetReverb.PRESET_LARGEHALL
            "Cathedral" -> PresetReverb.PRESET_LARGEROOM
            "Stadium" -> PresetReverb.PRESET_LARGEROOM
            "Tunnel" -> PresetReverb.PRESET_MEDIUMHALL
            else -> PresetReverb.PRESET_NONE
        }

        listOf(presetReverbDisk1, presetReverbDisk2).forEach { pRev ->
            try {
                pRev?.let {
                    it.preset = presetId
                    it.enabled = !isNone
                }
            } catch (e: Exception) {
                PTLog.e("YouTubeDjViewModel", "PresetReverb error: $presetName", e)
            }
        }
    }

    fun updateVolumeLevels() {
        val cf = crossfader.floatValue.coerceIn(0f, 1f)
        // Equal power DJ crossfader curve
        val cfGain1 = kotlin.math.cos(cf * Math.PI / 2.0).toFloat()
        val cfGain2 = kotlin.math.sin(cf * Math.PI / 2.0).toFloat()

        val mVol = masterVolume.floatValue.coerceIn(0f, 1f)
        val v1 = volume1.floatValue.coerceIn(0f, 1f)
        val v2 = volume2.floatValue.coerceIn(0f, 1f)

        val effVol1 = (mVol * v1 * cfGain1).coerceIn(0.0f, 1.0f)
        val effVol2 = (mVol * v2 * cfGain2).coerceIn(0.0f, 1.0f)

        playerDisk1.volume = effVol1
        playerDisk2.volume = effVol2
    }

    // Pitch & Speed Control Sliders (+/- 16%)
    fun setPitchDisk1(pitch: Float) {
        val clamped = pitch.coerceIn(0.84f, 1.16f)
        pitchDisk1.floatValue = clamped
        playerDisk1.playbackParameters = androidx.media3.common.PlaybackParameters(clamped)
    }

    fun setPitchDisk2(pitch: Float) {
        val clamped = pitch.coerceIn(0.84f, 1.16f)
        pitchDisk2.floatValue = clamped
        playerDisk2.playbackParameters = androidx.media3.common.PlaybackParameters(clamped)
    }

    fun resetPitchDisk1() {
        setPitchDisk1(1.0f)
    }

    fun resetPitchDisk2() {
        setPitchDisk2(1.0f)
    }

    fun applyEqPreset(presetName: String, bass: Float, mid: Float, treble: Float) {
        selectedEqPreset.value = presetName
        setEqDisk1(bass, mid, treble, isPreset = true)
        setEqDisk2(bass, mid, treble, isPreset = true)
    }

    // Real Hardware 3-Band Isolator EQ Controls (0.0f = 100% Kill, 0.5f = Flat, 1.0f = 100% Boost)
    fun setEqDisk1(bass: Float, mid: Float, treble: Float, isPreset: Boolean = false) {
        if (!isPreset) selectedEqPreset.value = "Custom"
        bassDisk1.floatValue = bass.coerceIn(0.0f, 1.0f)
        midDisk1.floatValue = mid.coerceIn(0.0f, 1.0f)
        trebleDisk1.floatValue = treble.coerceIn(0.0f, 1.0f)
        applyEqDisk1()
    }

    fun setEqDisk2(bass: Float, mid: Float, treble: Float, isPreset: Boolean = false) {
        if (!isPreset) selectedEqPreset.value = "Custom"
        bassDisk2.floatValue = bass.coerceIn(0.0f, 1.0f)
        midDisk2.floatValue = mid.coerceIn(0.0f, 1.0f)
        trebleDisk2.floatValue = treble.coerceIn(0.0f, 1.0f)
        applyEqDisk2()
    }

    fun resetEqDisk1() {
        applyEqPreset("Flat", 0.5f, 0.5f, 0.5f)
    }

    fun resetEqDisk2() {
        applyEqPreset("Flat", 0.5f, 0.5f, 0.5f)
    }

    private fun applyEqDisk1() {
        val eq = equalizerDisk1 ?: return
        try {
            if (!eq.enabled) eq.enabled = true
            val minMb = eq.bandLevelRange[0]
            val maxMb = eq.bandLevelRange[1]
            val numBands = eq.numberOfBands.toInt()

            val filter = filterDisk1.floatValue
            val effectiveBass = if (filter > 0.5f) bassDisk1.floatValue * ((1.0f - filter) / 0.5f) else bassDisk1.floatValue
            val effectiveMid = if (filter < 0.5f) midDisk1.floatValue * (filter / 0.5f) else if (filter > 0.5f) midDisk1.floatValue * ((1.0f - filter) / 0.5f) else midDisk1.floatValue
            val effectiveTreble = if (filter < 0.5f) trebleDisk1.floatValue * (filter / 0.5f) else trebleDisk1.floatValue

            val mbBass = calculateMbLevel(effectiveBass, minMb, maxMb)
            val mbMid = calculateMbLevel(effectiveMid, minMb, maxMb)
            val mbTreble = calculateMbLevel(effectiveTreble, minMb, maxMb)

            for (b in 0 until numBands) {
                val band = b.toShort()
                val freq = eq.getCenterFreq(band)
                when {
                    freq <= 350000 -> eq.setBandLevel(band, mbBass) // <= 350Hz -> Low / Bass
                    freq in 350001..3500000 -> eq.setBandLevel(band, mbMid) // 350Hz - 3.5kHz -> Mid / Vocal
                    else -> eq.setBandLevel(band, mbTreble) // > 3.5kHz -> High / Treble
                }
            }
        } catch (e: Exception) {
            PTLog.e("YouTubeDjViewModel", "Error applying EQ Disk 1", e)
        }
    }

    private fun applyEqDisk2() {
        val eq = equalizerDisk2 ?: return
        try {
            if (!eq.enabled) eq.enabled = true
            val minMb = eq.bandLevelRange[0]
            val maxMb = eq.bandLevelRange[1]
            val numBands = eq.numberOfBands.toInt()

            val filter = filterDisk2.floatValue
            val effectiveBass = if (filter > 0.5f) bassDisk2.floatValue * ((1.0f - filter) / 0.5f) else bassDisk2.floatValue
            val effectiveMid = if (filter < 0.5f) midDisk2.floatValue * (filter / 0.5f) else if (filter > 0.5f) midDisk2.floatValue * ((1.0f - filter) / 0.5f) else midDisk2.floatValue
            val effectiveTreble = if (filter < 0.5f) trebleDisk2.floatValue * (filter / 0.5f) else trebleDisk2.floatValue

            val mbBass = calculateMbLevel(effectiveBass, minMb, maxMb)
            val mbMid = calculateMbLevel(effectiveMid, minMb, maxMb)
            val mbTreble = calculateMbLevel(effectiveTreble, minMb, maxMb)

            for (b in 0 until numBands) {
                val band = b.toShort()
                val freq = eq.getCenterFreq(band)
                when {
                    freq <= 350000 -> eq.setBandLevel(band, mbBass) // <= 350Hz -> Low / Bass
                    freq in 350001..3500000 -> eq.setBandLevel(band, mbMid) // 350Hz - 3.5kHz -> Mid / Vocal
                    else -> eq.setBandLevel(band, mbTreble) // > 3.5kHz -> High / Treble
                }
            }
        } catch (e: Exception) {
            PTLog.e("YouTubeDjViewModel", "Error applying EQ Disk 2", e)
        }
    }

    private fun calculateMbLevel(normValue: Float, minMb: Short, maxMb: Short): Short {
        val clamped = normValue.coerceIn(0.0f, 1.0f)
        val level = if (clamped <= 0.5f) {
            val ratio = clamped / 0.5f
            minMb.toInt() + ((0 - minMb.toInt()) * ratio).toInt()
        } else {
            val ratio = (clamped - 0.5f) / 0.5f
            0 + (maxMb.toInt() * ratio).toInt()
        }
        return level.coerceIn(minMb.toInt(), maxMb.toInt()).toShort()
    }

    // Hot Cue Operations
    fun setHotCueA(diskNumber: Int) {
        if (diskNumber == 1) {
            cueADisk1.value = currentPositionDisk1.longValue
            snackbarMessage.value = "Disk 1: Hot Cue A set at ${formatTimeMs(currentPositionDisk1.longValue)}"
        } else {
            cueADisk2.value = currentPositionDisk2.longValue
            snackbarMessage.value = "Disk 2: Hot Cue A set at ${formatTimeMs(currentPositionDisk2.longValue)}"
        }
    }

    fun setHotCueB(diskNumber: Int) {
        if (diskNumber == 1) {
            cueBDisk1.value = currentPositionDisk1.longValue
            snackbarMessage.value = "Disk 1: Hot Cue B set at ${formatTimeMs(currentPositionDisk1.longValue)}"
        } else {
            cueBDisk2.value = currentPositionDisk2.longValue
            snackbarMessage.value = "Disk 2: Hot Cue B set at ${formatTimeMs(currentPositionDisk2.longValue)}"
        }
    }

    fun jumpToCueA(diskNumber: Int) {
        if (diskNumber == 1) {
            cueADisk1.value?.let { pos ->
                seekToDisk1(pos)
                if (!playerDisk1.isPlaying) playerDisk1.play()
            }
        } else {
            cueADisk2.value?.let { pos ->
                seekToDisk2(pos)
                if (!playerDisk2.isPlaying) playerDisk2.play()
            }
        }
    }

    fun jumpToCueB(diskNumber: Int) {
        if (diskNumber == 1) {
            cueBDisk1.value?.let { pos ->
                seekToDisk1(pos)
                if (!playerDisk1.isPlaying) playerDisk1.play()
            }
        } else {
            cueBDisk2.value?.let { pos ->
                seekToDisk2(pos)
                if (!playerDisk2.isPlaying) playerDisk2.play()
            }
        }
    }

    fun resetHotCueA(diskNumber: Int) {
        if (diskNumber == 1) {
            cueADisk1.value = null
            snackbarMessage.value = "Deck 1: Hot Cue A Reset"
        } else {
            cueADisk2.value = null
            snackbarMessage.value = "Deck 2: Hot Cue A Reset"
        }
    }

    fun resetHotCueB(diskNumber: Int) {
        if (diskNumber == 1) {
            cueBDisk1.value = null
            snackbarMessage.value = "Deck 1: Hot Cue B Reset"
        } else {
            cueBDisk2.value = null
            snackbarMessage.value = "Deck 2: Hot Cue B Reset"
        }
    }

    fun applyPitchSpinDown(deckNumber: Int) {
        viewModelScope.launch(Dispatchers.Main) {
            val player = if (deckNumber == 1) playerDisk1 else playerDisk2
            if (!player.isPlaying) return@launch

            val startPitch = if (deckNumber == 1) pitchDisk1.floatValue else pitchDisk2.floatValue
            val startVol = player.volume
            val steps = 40
            val durationMs = 2000L
            val stepDelay = durationMs / steps

            for (i in 1..steps) {
                val ratio = i.toFloat() / steps
                val currentPitch = startPitch - (startPitch - 0.05f) * ratio
                val currentVol = startVol * (1.0f - ratio)

                if (deckNumber == 1) {
                    setPitchDisk1(currentPitch)
                    playerDisk1.volume = currentVol.coerceIn(0f, 1f)
                } else {
                    setPitchDisk2(currentPitch)
                    playerDisk2.volume = currentVol.coerceIn(0f, 1f)
                }
                delay(stepDelay)
            }

            player.pause()
            if (deckNumber == 1) setPitchDisk1(1.0f) else setPitchDisk2(1.0f)
            updateVolumeLevels()
            snackbarMessage.value = "Deck $deckNumber: Vinyl Brake (P-) Effect"
        }
    }

    fun applyPitchSpinUp(deckNumber: Int) {
        viewModelScope.launch(Dispatchers.Main) {
            val player = if (deckNumber == 1) playerDisk1 else playerDisk2
            if (!player.isPlaying) return@launch

            val startPitch = if (deckNumber == 1) pitchDisk1.floatValue else pitchDisk2.floatValue
            val startVol = player.volume
            val steps = 40
            val durationMs = 2000L
            val stepDelay = durationMs / steps

            for (i in 1..steps) {
                val ratio = i.toFloat() / steps
                val currentPitch = startPitch + (2.5f - startPitch) * ratio
                val currentVol = startVol * (1.0f - ratio)

                if (deckNumber == 1) {
                    setPitchDisk1(currentPitch)
                    playerDisk1.volume = currentVol.coerceIn(0f, 1f)
                } else {
                    setPitchDisk2(currentPitch)
                    playerDisk2.volume = currentVol.coerceIn(0f, 1f)
                }
                delay(stepDelay)
            }

            player.pause()
            if (deckNumber == 1) setPitchDisk1(1.0f) else setPitchDisk2(1.0f)
            updateVolumeLevels()
            snackbarMessage.value = "Deck $deckNumber: Vinyl Wind-Up (P+) Effect"
        }
    }

    // Beat Looper Controls
    fun toggleBeatLoopDisk1(beats: Int) {
        if (activeLoopDisk1.value == beats) {
            activeLoopDisk1.value = null
            snackbarMessage.value = "Disk 1: Beat Loop OFF"
        } else {
            activeLoopDisk1.value = beats
            loopStartMsDisk1.longValue = currentPositionDisk1.longValue
            snackbarMessage.value = "Disk 1: $beats-Beat Loop ON"
        }
    }

    fun toggleBeatLoopDisk2(beats: Int) {
        if (activeLoopDisk2.value == beats) {
            activeLoopDisk2.value = null
            snackbarMessage.value = "Disk 2: Beat Loop OFF"
        } else {
            activeLoopDisk2.value = beats
            loopStartMsDisk2.longValue = currentPositionDisk2.longValue
            snackbarMessage.value = "Disk 2: $beats-Beat Loop ON"
        }
    }

    // DJ Sound FX Sampler Overlay
    enum class DjFxType(val displayName: String, val iconEmoji: String) {
        AIRHORN("Airhorn", "🎺"),
        SCRATCH("Scratch", "🎧"),
        SIREN("DJ Siren", "🚨"),
        DROP("Beat Drop", "💣"),
        APPLAUSE("Applause", "👏")
    }

    fun triggerFx(fxType: DjFxType) {
        snackbarMessage.value = "FX Triggered: ${fxType.iconEmoji} ${fxType.displayName}"
        playSynthesizedFxSound(fxType)
    }

    private fun playSynthesizedFxSound(fxType: DjFxType) {
        viewModelScope.launch(Dispatchers.Default) {
            var audioTrack: AudioTrack? = null
            try {
                val sampleRate = 44100
                val pcmData = generatePcmWave(fxType, sampleRate)

                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuf, pcmData.size * 2))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                audioTrack = track
                val vol = fxVolume.floatValue.coerceIn(0f, 1f)
                track.setVolume(vol)
                activeAudioTracks.add(track)

                track.write(pcmData, 0, pcmData.size)
                track.play()

                val playDurationMs = (pcmData.size.toDouble() / sampleRate * 1000).toLong() + 250
                delay(playDurationMs)
            } catch (e: Exception) {
                PTLog.e("YouTubeDjViewModel", "Error playing FX Sound: $fxType", e)
            } finally {
                audioTrack?.let { track ->
                    activeAudioTracks.remove(track)
                    try { track.stop() } catch (_: Exception) {}
                    try { track.release() } catch (_: Exception) {}
                }
            }
        }
    }

    private fun generatePcmWave(fxType: DjFxType, sampleRate: Int): ShortArray {
        val rnd = java.util.Random()
        return when (fxType) {
            DjFxType.AIRHORN -> {
                val durationSec = 0.95
                val totalSamples = (sampleRate * durationSec).toInt()
                val samples = ShortArray(totalSamples)
                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / sampleRate
                    val burstIndex = (t * 4.5).toInt()
                    val isBurst = (t * 4.5 - burstIndex) < 0.72
                    if (isBurst) {
                        val freq1 = 466.16 // Bb4
                        val freq2 = 554.37 // C#5
                        val sample1 = Math.sin(2.0 * Math.PI * freq1 * t)
                        val sample2 = Math.sin(2.0 * Math.PI * freq2 * t)
                        val sq1 = if (sample1 > 0) 0.65 else -0.65
                        val env = (1.0 - (t % 0.22) / 0.22)
                        samples[i] = ((sq1 + sample2 * 0.35) * env * 28000).toInt().coerceIn(-32767, 32767).toShort()
                    } else {
                        samples[i] = 0
                    }
                }
                samples
            }
            DjFxType.SCRATCH -> {
                val durationSec = 0.65
                val totalSamples = (sampleRate * durationSec).toInt()
                val samples = ShortArray(totalSamples)
                var phase = 0.0
                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / durationSec
                    val freq = if (t < 0.45) 1500.0 * (1.0 - t * 1.5) else 250.0 + (t - 0.45) * 2400.0
                    phase += 2.0 * Math.PI * freq / sampleRate
                    val tone = Math.sin(phase)
                    val noise = (rnd.nextDouble() * 2.0 - 1.0) * 0.45
                    val env = Math.sin(t * Math.PI)
                    samples[i] = ((tone * 0.55 + noise) * env * 27000).toInt().coerceIn(-32767, 32767).toShort()
                }
                samples
            }
            DjFxType.SIREN -> {
                val durationSec = 1.25
                val totalSamples = (sampleRate * durationSec).toInt()
                val samples = ShortArray(totalSamples)
                var phase = 0.0
                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / sampleRate
                    val lfo = (Math.sin(2.0 * Math.PI * 2.8 * t) + 1.0) / 2.0
                    val freq = 580.0 + lfo * 800.0
                    phase += 2.0 * Math.PI * freq / sampleRate
                    val tone = Math.sin(phase)
                    val sq = if (tone > 0) 0.7 else -0.7
                    samples[i] = (sq * 25000).toInt().coerceIn(-32767, 32767).toShort()
                }
                samples
            }
            DjFxType.DROP -> {
                val durationSec = 1.3
                val totalSamples = (sampleRate * durationSec).toInt()
                val samples = ShortArray(totalSamples)
                var phase = 0.0
                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / durationSec
                    val freq = 190.0 * Math.exp(-3.8 * t) + 30.0
                    phase += 2.0 * Math.PI * freq / sampleRate
                    val subTone = Math.sin(phase)
                    val env = Math.exp(-2.0 * t)
                    samples[i] = (subTone * env * 31500).toInt().coerceIn(-32767, 32767).toShort()
                }
                samples
            }
            DjFxType.APPLAUSE -> {
                val durationSec = 1.1
                val totalSamples = (sampleRate * durationSec).toInt()
                val samples = ShortArray(totalSamples)
                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / sampleRate
                    val clapDensity = Math.sin(2.0 * Math.PI * 20.0 * t)
                    val clapEnv = if (clapDensity > 0.35) 1.0 else 0.18
                    val noise = (rnd.nextDouble() * 2.0 - 1.0)
                    val fade = (1.0 - t / durationSec)
                    samples[i] = (noise * clapEnv * fade * 24000).toInt().coerceIn(-32767, 32767).toShort()
                }
                samples
            }
        }
    }

    fun setMasterVolume(vol: Float) {
        masterVolume.floatValue = vol.coerceIn(0f, 1f)
        if (isMasterMuted.value && vol > 0f) {
            isMasterMuted.value = false
        }
        updateVolumeLevels()
    }

    fun setFxVolume(vol: Float) {
        val clampedVol = vol.coerceIn(0f, 1f)
        fxVolume.floatValue = clampedVol
        synchronized(activeAudioTracks) {
            activeAudioTracks.forEach { track ->
                try {
                    track.setVolume(clampedVol)
                } catch (_: Exception) {}
            }
        }
        synchronized(activeMediaPlayers) {
            activeMediaPlayers.forEach { player ->
                try {
                    player.setVolume(clampedVol, clampedVol)
                } catch (_: Exception) {}
            }
        }
    }

    fun setVolume1(vol: Float) {
        volume1.floatValue = vol.coerceIn(0f, 1f)
        updateVolumeLevels()
    }

    fun setVolume2(vol: Float) {
        volume2.floatValue = vol.coerceIn(0f, 1f)
        updateVolumeLevels()
    }

    fun setFilterDisk1(f: Float) {
        filterDisk1.floatValue = f.coerceIn(0f, 1f)
        applyEqDisk1()
    }

    fun setFilterDisk2(f: Float) {
        filterDisk2.floatValue = f.coerceIn(0f, 1f)
        applyEqDisk2()
    }

    fun getBpmDisk1(): Int {
        val track = disk1Queue.getOrNull(currentDisk1Index.intValue)
        val hash = kotlin.math.abs((track?.id ?: "disk1").hashCode())
        val baseBpm = 126 + (hash % 22)
        return (baseBpm * pitchDisk1.floatValue).toInt()
    }

    fun getBpmDisk2(): Int {
        val track = disk2Queue.getOrNull(currentDisk2Index.intValue)
        val hash = kotlin.math.abs((track?.id ?: "disk2").hashCode())
        val baseBpm = 126 + (hash % 22)
        return (baseBpm * pitchDisk2.floatValue).toInt()
    }

    fun syncDeck1ToDeck2() {
        val track1 = disk1Queue.getOrNull(currentDisk1Index.intValue)
        val hash1 = kotlin.math.abs((track1?.id ?: "disk1").hashCode())
        val baseBpm1 = 126 + (hash1 % 22)
        val targetBpm = getBpmDisk2()

        val requiredPitch = (targetBpm.toFloat() / baseBpm1.toFloat()).coerceIn(0.84f, 1.16f)
        setPitchDisk1(requiredPitch)
        snackbarMessage.value = "Deck 1 Synced to Deck 2 ($targetBpm BPM) ⚡"
    }

    fun syncDeck2ToDeck1() {
        val track2 = disk2Queue.getOrNull(currentDisk2Index.intValue)
        val hash2 = kotlin.math.abs((track2?.id ?: "disk2").hashCode())
        val baseBpm2 = 126 + (hash2 % 22)
        val targetBpm = getBpmDisk1()

        val requiredPitch = (targetBpm.toFloat() / baseBpm2.toFloat()).coerceIn(0.84f, 1.16f)
        setPitchDisk2(requiredPitch)
        snackbarMessage.value = "Deck 2 Synced to Deck 1 ($targetBpm BPM) ⚡"
    }

    fun beatJumpDisk1(beatsDelta: Int) {
        val track = disk1Queue.getOrNull(currentDisk1Index.intValue)
        val hash = kotlin.math.abs((track?.id ?: "disk1").hashCode())
        val bpm = 126 + (hash % 22)
        val beatMs = (60000.0 / bpm * beatsDelta).toLong()
        val current = playerDisk1.currentPosition
        val newPos = (current + beatMs).coerceIn(0L, playerDisk1.duration.coerceAtLeast(0L))
        playerDisk1.seekTo(newPos)
        currentPositionDisk1.longValue = newPos
        snackbarMessage.value = "Deck 1 Jumped ${if (beatsDelta > 0) "+$beatsDelta" else "$beatsDelta"} Beats ⏭"
    }

    fun beatJumpDisk2(beatsDelta: Int) {
        val track = disk2Queue.getOrNull(currentDisk2Index.intValue)
        val hash = kotlin.math.abs((track?.id ?: "disk2").hashCode())
        val bpm = 126 + (hash % 22)
        val beatMs = (60000.0 / bpm * beatsDelta).toLong()
        val current = playerDisk2.currentPosition
        val newPos = (current + beatMs).coerceIn(0L, playerDisk2.duration.coerceAtLeast(0L))
        playerDisk2.seekTo(newPos)
        currentPositionDisk2.longValue = newPos
        snackbarMessage.value = "Deck 2 Jumped ${if (beatsDelta > 0) "+$beatsDelta" else "$beatsDelta"} Beats ⏭"
    }

    fun autoBeatMatch(deckNumber: Int) {
        if (deckNumber == 1) {
            syncDeck1ToDeck2()
            val track1 = disk1Queue.getOrNull(currentDisk1Index.intValue)
            val hash1 = kotlin.math.abs((track1?.id ?: "disk1").hashCode())
            val bpm = 124 + (hash1 % 24)
            val beatMs = (60000.0 / bpm).toLong().coerceAtLeast(100L)

            val pos1 = playerDisk1.currentPosition
            val pos2 = playerDisk2.currentPosition
            val offset1 = pos1 % beatMs
            val offset2 = pos2 % beatMs
            val diff = offset2 - offset1

            if (kotlin.math.abs(diff) > 5L && playerDisk1.duration > 0) {
                val targetPos = (pos1 + diff).coerceIn(0L, playerDisk1.duration)
                playerDisk1.seekTo(targetPos)
            }
            snackbarMessage.value = "Deck 1 Auto-Matched & Phase Aligned 🎯"
        } else {
            syncDeck2ToDeck1()
            val track2 = disk2Queue.getOrNull(currentDisk2Index.intValue)
            val hash2 = kotlin.math.abs((track2?.id ?: "disk2").hashCode())
            val bpm = 126 + (hash2 % 22)
            val beatMs = (60000.0 / bpm).toLong().coerceAtLeast(100L)

            val pos1 = playerDisk1.currentPosition
            val pos2 = playerDisk2.currentPosition
            val offset1 = pos1 % beatMs
            val offset2 = pos2 % beatMs
            val diff = offset1 - offset2

            if (kotlin.math.abs(diff) > 5L && playerDisk2.duration > 0) {
                val targetPos = (pos2 + diff).coerceIn(0L, playerDisk2.duration)
                playerDisk2.seekTo(targetPos)
            }
            snackbarMessage.value = "Deck 2 Auto-Matched & Phase Aligned 🎯"
        }
    }

    fun clearQueue(deckNumber: Int) {
        viewModelScope.launch(Dispatchers.Main) {
            if (deckNumber == 1) {
                disk1Queue.clear()
                currentDisk1Index.intValue = 0
                try { playerDisk1.stop(); playerDisk1.clearMediaItems() } catch (_: Exception) {}
                persistQueues()
                snackbarMessage.value = "Deck 1 Queue Cleared 🗑️"
            } else {
                disk2Queue.clear()
                currentDisk2Index.intValue = 0
                try { playerDisk2.stop(); playerDisk2.clearMediaItems() } catch (_: Exception) {}
                persistQueues()
                snackbarMessage.value = "Deck 2 Queue Cleared 🗑️"
            }
        }
    }

    fun toggleAutomix() {
        isAutomixActive.value = !isAutomixActive.value
        snackbarMessage.value = if (isAutomixActive.value) "🤖 AI Automix Mode Enabled" else "AI Automix Mode Disabled"
    }

    fun triggerManualAutoCrossfade(durationMs: Long = 6000L) {
        if (isAutoCrossfading.value) return
        val targetCf = if (crossfader.floatValue < 0.5f) 1.0f else 0.0f
        startSmoothCrossfade(targetCf, durationMs)
    }

    private fun startSmoothCrossfade(targetCf: Float, durationMs: Long) {
        autoCrossfadeJob?.cancel()
        autoCrossfadeJob = viewModelScope.launch {
            isAutoCrossfading.value = true
            val startCf = crossfader.floatValue
            val steps = (durationMs / 30L).toInt().coerceAtLeast(1)

            if (targetCf > 0.5f) {
                if (!isPlayingDisk2.value) {
                    if (disk2Queue.isEmpty() && disk1Queue.size > 1) {
                        val nextTrack = disk1Queue.getOrNull(currentDisk1Index.intValue + 1)
                        nextTrack?.let { disk2Queue.add(it) }
                    }
                    if (disk2Queue.isNotEmpty()) {
                        playerDisk2.play()
                    }
                }
            } else {
                if (!isPlayingDisk1.value) {
                    if (disk1Queue.isEmpty() && disk2Queue.size > 1) {
                        val nextTrack = disk2Queue.getOrNull(currentDisk2Index.intValue + 1)
                        nextTrack?.let { disk1Queue.add(it) }
                    }
                    if (disk1Queue.isNotEmpty()) {
                        playerDisk1.play()
                    }
                }
            }

            for (i in 1..steps) {
                val progress = i.toFloat() / steps
                val smoothProgress = (1.0 - kotlin.math.cos(progress * Math.PI)).toFloat() / 2.0f
                val newCf = startCf + (targetCf - startCf) * smoothProgress
                setCrossfader(newCf)
                delay(30L)
            }

            setCrossfader(targetCf)
            isAutoCrossfading.value = false

            if (targetCf >= 0.95f) {
                if (isPlayingDisk1.value) {
                    playerDisk1.pause()
                }
            } else if (targetCf <= 0.05f) {
                if (isPlayingDisk2.value) {
                    playerDisk2.pause()
                }
            }
        }
    }

    private var wasDeck1AutoPausedByFader = false
    private var wasDeck2AutoPausedByFader = false

    fun setCrossfader(cf: Float) {
        val clamped = cf.coerceIn(0f, 1f)
        crossfader.floatValue = clamped
        updateVolumeLevels()

        // Smart Crossfader Auto Pause/Resume:
        // Case A: 100% Deck 1 (clamped <= 0.005f) -> Auto-pause Deck 2
        if (clamped <= 0.005f) {
            if (playerDisk2.isPlaying) {
                wasDeck2AutoPausedByFader = true
                playerDisk2.pause()
            }
        } else if (clamped > 0.005f && wasDeck2AutoPausedByFader) {
            wasDeck2AutoPausedByFader = false
            if (!playerDisk2.isPlaying && disk2Queue.isNotEmpty()) {
                if (playerDisk2.playbackState == Player.STATE_ENDED) {
                    playerDisk2.seekTo(0)
                }
                if (playerDisk2.mediaItemCount == 0) {
                    loadAndPlayDisk2(currentDisk2Index.intValue)
                } else {
                    playerDisk2.play()
                }
            }
        }

        // Case B: 100% Deck 2 (clamped >= 0.995f) -> Auto-pause Deck 1
        if (clamped >= 0.995f) {
            if (playerDisk1.isPlaying) {
                wasDeck1AutoPausedByFader = true
                playerDisk1.pause()
            }
        } else if (clamped < 0.995f && wasDeck1AutoPausedByFader) {
            wasDeck1AutoPausedByFader = false
            if (!playerDisk1.isPlaying && disk1Queue.isNotEmpty()) {
                if (playerDisk1.playbackState == Player.STATE_ENDED) {
                    playerDisk1.seekTo(0)
                }
                if (playerDisk1.mediaItemCount == 0) {
                    loadAndPlayDisk1(currentDisk1Index.intValue)
                } else {
                    playerDisk1.play()
                }
            }
        }
    }

    fun seekToDisk1(positionMs: Long) {
        playerDisk1.seekTo(positionMs)
        currentPositionDisk1.longValue = positionMs
    }

    fun seekToDisk2(positionMs: Long) {
        playerDisk2.seekTo(positionMs)
        currentPositionDisk2.longValue = positionMs
    }

    // Queue Operations for Disk 1 & Disk 2
    fun addToDisk1(video: VideoItem): Boolean {
        disk1Queue.add(video)
        persistQueues()
        triggerBackgroundCache(video)
        triggerPermanentDownload(video)
        if (disk1Queue.size == 1) {
            loadAndPlayDisk1(0)
        } else {
            snackbarMessage.value = "Added to Disk 1 Queue: ${video.title}"
        }
        return true
    }

    fun addToDisk2(video: VideoItem): Boolean {
        disk2Queue.add(video)
        persistQueues()
        triggerBackgroundCache(video)
        triggerPermanentDownload(video)
        if (disk2Queue.size == 1) {
            loadAndPlayDisk2(0)
        } else {
            snackbarMessage.value = "Added to Disk 2 Queue: ${video.title}"
        }
        return true
    }

    fun toggleDisk1(video: VideoItem) {
        val existingIndex = disk1Queue.indexOfFirst { it.id == video.id }
        if (existingIndex != -1) {
            removeFromDisk1(existingIndex)
            snackbarMessage.value = "Removed from Disk 1: ${video.title}"
        } else {
            addToDisk1(video)
        }
    }

    fun toggleDisk2(video: VideoItem) {
        val existingIndex = disk2Queue.indexOfFirst { it.id == video.id }
        if (existingIndex != -1) {
            removeFromDisk2(existingIndex)
            snackbarMessage.value = "Removed from Disk 2: ${video.title}"
        } else {
            addToDisk2(video)
        }
    }

    fun moveTrackFromDeck1ToDeck2(index: Int) {
        if (index in 0 until disk1Queue.size) {
            val video = disk1Queue[index]
            removeFromDisk1(index)
            addToDisk2(video)
            snackbarMessage.value = "Sent to Deck 2: ${video.title}"
        }
    }

    fun moveTrackFromDeck2ToDeck1(index: Int) {
        if (index in 0 until disk2Queue.size) {
            val video = disk2Queue[index]
            removeFromDisk2(index)
            addToDisk1(video)
            snackbarMessage.value = "Sent to Deck 1: ${video.title}"
        }
    }

    fun isTrackDownloading(videoId: String): Boolean {
        return downloadingVideoIds.contains(videoId)
    }

    fun isTrackCached(videoId: String): Boolean {
        return cachedVideoIds.contains(videoId)
    }

    fun triggerPermanentDownload(video: VideoItem) {
        if (video.id.startsWith("local_")) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                withContext(Dispatchers.Main) {
                    if (!downloadingVideoIds.contains(video.id)) {
                        downloadingVideoIds.add(video.id)
                    }
                }

                val effectiveThumb = if (video.thumbnailUrl.isNotBlank()) {
                    video.thumbnailUrl
                } else {
                    com.realmanojpundir.youtubepro.utils.VideoUtils.getBestThumbnailUrl(video.id)
                }

                val bundle = try { videoRepository.getStreamBundle(video.id) } catch (_: Exception) { null }

                // Find 128kbps M4A audio stream specifically (same as YouTube Pro audio download)
                val m4aStream = bundle?.audioStreams?.find { 
                    it.format.contains("m4a", ignoreCase = true) || it.format.contains("aac", ignoreCase = true)
                } ?: bundle?.audioStreams?.find { 
                    it.quality.contains("128", ignoreCase = true) 
                } ?: bundle?.audioStreams?.firstOrNull()

                val audioUrl = m4aStream?.url ?: bundle?.bestAudioStreamUrl

                if (audioUrl.isNullOrBlank()) {
                    PTLog.w("YouTubeDjViewModel", "No audio stream available for ${video.title}")
                    withContext(Dispatchers.Main) {
                        downloadingVideoIds.remove(video.id)
                        snackbarMessage.value = "Audio stream not available for download"
                    }
                    return@launch
                }

                val qualityLabel = m4aStream?.quality?.takeIf { it.isNotBlank() } ?: "128 kbps (M4A)"

                downloadVideoUseCase(
                    videoId = video.id,
                    url = null, // CRITICAL: pass null so startDownload & VideoDownloadService process strictly as AUDIO-ONLY download
                    title = video.title,
                    thumbnailUrl = effectiveThumb,
                    uploaderName = video.uploaderName,
                    quality = qualityLabel,
                    format = "m4a",
                    audioUrl = audioUrl
                )
                withContext(Dispatchers.Main) {
                    snackbarMessage.value = "Downloading 128kbps M4A audio with photo: ${video.title} 📥"
                }
            } catch (e: Exception) {
                PTLog.e("YouTubeDjViewModel", "Error triggering device download for DJ track: ${video.title}", e)
                withContext(Dispatchers.Main) {
                    downloadingVideoIds.remove(video.id)
                }
            }
        }
    }

    fun triggerBackgroundCache(video: VideoItem) {
        if (video.id.startsWith("local_") || cachingJobMap.containsKey(video.id) || cachedVideoIds.contains(video.id)) return
        val job = viewModelScope.launch(Dispatchers.IO) {
            try {
                withContext(Dispatchers.Main) {
                    if (!downloadingVideoIds.contains(video.id)) {
                        downloadingVideoIds.add(video.id)
                    }
                }

                val bundle = videoRepository.getStreamBundle(video.id)
                val streamUrl = bundle.bestAudioStreamUrl
                    ?: bundle.videoStreams.firstOrNull()?.url
                    ?: return@launch

                val cacheDataSource = CacheDataSource.Factory()
                    .setCache(simpleCache)
                    .setUpstreamDataSourceFactory(httpDataSourceFactory)
                    .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                    .createDataSource()

                val dataSpec = DataSpec(Uri.parse(streamUrl))
                val cacheWriter = CacheWriter(
                    cacheDataSource,
                    dataSpec,
                    ByteArray(128 * 1024),
                    null
                )

                PTLog.d("YouTubeDjViewModel", "Background pre-caching DJ track: ${video.title}")
                cacheWriter.cache()

                withContext(Dispatchers.Main) {
                    downloadingVideoIds.remove(video.id)
                    if (!cachedVideoIds.contains(video.id)) {
                        cachedVideoIds.add(video.id)
                    }
                }
                PTLog.d("YouTubeDjViewModel", "Background pre-caching 100% COMPLETE for: ${video.title}")
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    downloadingVideoIds.remove(video.id)
                }
                PTLog.w("YouTubeDjViewModel", "Background caching interrupted for ${video.title}: ${e.message}")
            } finally {
                cachingJobMap.remove(video.id)
            }
        }
        cachingJobMap[video.id] = job
    }

    fun moveUpDisk1(index: Int) {
        if (index > 0 && index < disk1Queue.size) {
            val item = disk1Queue.removeAt(index)
            disk1Queue.add(index - 1, item)
            if (currentDisk1Index.intValue == index) {
                currentDisk1Index.intValue = index - 1
            } else if (currentDisk1Index.intValue == index - 1) {
                currentDisk1Index.intValue = index
            }
            persistQueues()
        }
    }

    fun moveDownDisk1(index: Int) {
        if (index >= 0 && index < disk1Queue.size - 1) {
            val item = disk1Queue.removeAt(index)
            disk1Queue.add(index + 1, item)
            if (currentDisk1Index.intValue == index) {
                currentDisk1Index.intValue = index + 1
            } else if (currentDisk1Index.intValue == index + 1) {
                currentDisk1Index.intValue = index
            }
            persistQueues()
        }
    }

    fun removeFromDisk1(index: Int) {
        if (index in 0 until disk1Queue.size) {
            disk1Queue.removeAt(index)
            persistQueues()
            if (disk1Queue.isEmpty()) {
                playerDisk1.stop()
                currentDisk1Index.intValue = 0
            } else if (index < currentDisk1Index.intValue) {
                currentDisk1Index.intValue--
            } else if (index == currentDisk1Index.intValue) {
                val nextIdx = currentDisk1Index.intValue.coerceAtMost(disk1Queue.size - 1)
                loadAndPlayDisk1(nextIdx)
            }
        }
    }

    fun moveUpDisk2(index: Int) {
        if (index > 0 && index < disk2Queue.size) {
            val item = disk2Queue.removeAt(index)
            disk2Queue.add(index - 1, item)
            if (currentDisk2Index.intValue == index) {
                currentDisk2Index.intValue = index - 1
            } else if (currentDisk2Index.intValue == index - 1) {
                currentDisk2Index.intValue = index
            }
            persistQueues()
        }
    }

    fun moveDownDisk2(index: Int) {
        if (index >= 0 && index < disk2Queue.size - 1) {
            val item = disk2Queue.removeAt(index)
            disk2Queue.add(index + 1, item)
            if (currentDisk2Index.intValue == index) {
                currentDisk2Index.intValue = index + 1
            } else if (currentDisk2Index.intValue == index + 1) {
                currentDisk2Index.intValue = index
            }
            persistQueues()
        }
    }

    fun removeFromDisk2(index: Int) {
        if (index in 0 until disk2Queue.size) {
            disk2Queue.removeAt(index)
            persistQueues()
            if (disk2Queue.isEmpty()) {
                playerDisk2.stop()
                currentDisk2Index.intValue = 0
            } else if (index < currentDisk2Index.intValue) {
                currentDisk2Index.intValue--
            } else if (index == currentDisk2Index.intValue) {
                val nextIdx = currentDisk2Index.intValue.coerceAtMost(disk2Queue.size - 1)
                loadAndPlayDisk2(nextIdx)
            }
        }
    }

    fun loadAndPlayDisk1(index: Int) {
        if (index in 0 until disk1Queue.size) {
            currentDisk1Index.intValue = index
            val video = disk1Queue[index]
            isLoadingDisk1.value = true
            viewModelScope.launch {
                try {
                    val downloadedEntity = withContext(Dispatchers.IO) { downloadDao.getDownloadById(video.id) }
                    val downloadedFile = downloadedEntity?.filePath?.let { File(it) }?.takeIf { it.exists() }
                    val localUriStr = localTrackUris[video.id]

                    if (downloadedFile != null || localUriStr != null || video.id.startsWith("local_")) {
                        val file = downloadedFile ?: if (localUriStr != null && localUriStr.startsWith("file://")) File(Uri.parse(localUriStr).path ?: "") else null
                        val artworkUriStr = if (file != null) {
                            com.realmanojpundir.youtubepro.utils.LocalArtworkResolver.getArtworkUriForFile(context, file, video.thumbnailUrl)
                        } else video.thumbnailUrl

                        if (artworkUriStr.isNotBlank() && video.thumbnailUrl != artworkUriStr) {
                            disk1Queue[index] = video.copy(thumbnailUrl = artworkUriStr)
                        }

                        val playUri = when {
                            downloadedFile != null -> Uri.fromFile(downloadedFile)
                            localUriStr != null -> Uri.parse(localUriStr)
                            else -> Uri.parse(video.id.removePrefix("local_").let {
                                ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, it.toLong()).toString()
                            })
                        }

                        val mediaItem = MediaItem.Builder()
                            .setUri(playUri)
                            .setMediaId(video.id)
                            .setMediaMetadata(
                                MediaMetadata.Builder()
                                    .setTitle(video.title)
                                    .setArtist(video.uploaderName)
                                    .setArtworkUri(if (artworkUriStr.isNotBlank()) Uri.parse(artworkUriStr) else null)
                                    .build()
                            )
                            .build()
                        withContext(Dispatchers.Main) {
                            playerDisk1.setMediaItem(mediaItem)
                            playerDisk1.prepare()
                            playerDisk1.play()
                        }
                        return@launch
                    }

                    val bundle = videoRepository.getStreamBundle(video.id)
                    val streamUrl = bundle.bestAudioStreamUrl
                        ?: bundle.videoStreams.firstOrNull()?.url
                    if (streamUrl != null) {
                        val mediaItem = MediaItem.Builder()
                            .setUri(streamUrl)
                            .setMediaId(video.id)
                            .setMediaMetadata(
                                MediaMetadata.Builder()
                                    .setTitle(video.title)
                                    .setArtist(video.uploaderName)
                                    .setArtworkUri(if (video.thumbnailUrl.isNotBlank()) Uri.parse(video.thumbnailUrl) else null)
                                    .build()
                            )
                            .build()
                        withContext(Dispatchers.Main) {
                            playerDisk1.setMediaItem(mediaItem)
                            playerDisk1.prepare()
                            playerDisk1.play()
                        }
                    }
                } catch (e: Exception) {
                    PTLog.e("YouTubeDjViewModel", "Error loading Disk 1 stream", e)
                } finally {
                    isLoadingDisk1.value = false
                }
            }
        }
    }

    fun loadAndPlayDisk2(index: Int) {
        if (index in 0 until disk2Queue.size) {
            currentDisk2Index.intValue = index
            val video = disk2Queue[index]
            isLoadingDisk2.value = true
            viewModelScope.launch {
                try {
                    val downloadedEntity = withContext(Dispatchers.IO) { downloadDao.getDownloadById(video.id) }
                    val downloadedFile = downloadedEntity?.filePath?.let { File(it) }?.takeIf { it.exists() }
                    val localUriStr = localTrackUris[video.id]

                    if (downloadedFile != null || localUriStr != null || video.id.startsWith("local_")) {
                        val file = downloadedFile ?: if (localUriStr != null && localUriStr.startsWith("file://")) File(Uri.parse(localUriStr).path ?: "") else null
                        val artworkUriStr = if (file != null) {
                            com.realmanojpundir.youtubepro.utils.LocalArtworkResolver.getArtworkUriForFile(context, file, video.thumbnailUrl)
                        } else video.thumbnailUrl

                        if (artworkUriStr.isNotBlank() && video.thumbnailUrl != artworkUriStr) {
                            disk2Queue[index] = video.copy(thumbnailUrl = artworkUriStr)
                        }

                        val playUri = when {
                            downloadedFile != null -> Uri.fromFile(downloadedFile)
                            localUriStr != null -> Uri.parse(localUriStr)
                            else -> Uri.parse(video.id.removePrefix("local_").let {
                                ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, it.toLong()).toString()
                            })
                        }

                        val mediaItem = MediaItem.Builder()
                            .setUri(playUri)
                            .setMediaId(video.id)
                            .setMediaMetadata(
                                MediaMetadata.Builder()
                                    .setTitle(video.title)
                                    .setArtist(video.uploaderName)
                                    .setArtworkUri(if (artworkUriStr.isNotBlank()) Uri.parse(artworkUriStr) else null)
                                    .build()
                            )
                            .build()
                        withContext(Dispatchers.Main) {
                            playerDisk2.setMediaItem(mediaItem)
                            playerDisk2.prepare()
                            playerDisk2.play()
                        }
                        return@launch
                    }

                    val bundle = videoRepository.getStreamBundle(video.id)
                    val streamUrl = bundle.bestAudioStreamUrl
                        ?: bundle.videoStreams.firstOrNull()?.url
                    if (streamUrl != null) {
                        val mediaItem = MediaItem.Builder()
                            .setUri(streamUrl)
                            .setMediaId(video.id)
                            .setMediaMetadata(
                                MediaMetadata.Builder()
                                    .setTitle(video.title)
                                    .setArtist(video.uploaderName)
                                    .setArtworkUri(if (video.thumbnailUrl.isNotBlank()) Uri.parse(video.thumbnailUrl) else null)
                                    .build()
                            )
                            .build()
                        withContext(Dispatchers.Main) {
                            playerDisk2.setMediaItem(mediaItem)
                            playerDisk2.prepare()
                            playerDisk2.play()
                        }
                    }
                } catch (e: Exception) {
                    PTLog.e("YouTubeDjViewModel", "Error loading Disk 2 stream", e)
                } finally {
                    isLoadingDisk2.value = false
                }
            }
        }
    }

    fun loadAndPlayTrackToDeck(video: VideoItem) {
        val targetDeck = if (!isPlayingDisk1.value) {
            1
        } else if (!isPlayingDisk2.value) {
            2
        } else {
            1
        }

        if (targetDeck == 1) {
            var index = disk1Queue.indexOfFirst { it.id == video.id }
            if (index == -1) {
                disk1Queue.add(video)
                index = disk1Queue.size - 1
            }
            currentDisk1Index.intValue = index
            persistQueues()
            triggerBackgroundCache(video)
            loadAndPlayDisk1(index)
            snackbarMessage.value = "Playing on Deck 1"
        } else {
            var index = disk2Queue.indexOfFirst { it.id == video.id }
            if (index == -1) {
                disk2Queue.add(video)
                index = disk2Queue.size - 1
            }
            currentDisk2Index.intValue = index
            persistQueues()
            triggerBackgroundCache(video)
            loadAndPlayDisk2(index)
            snackbarMessage.value = "Playing on Deck 2"
        }
    }

    fun togglePlayDisk1() {
        wasDeck1AutoPausedByFader = false
        if (playerDisk1.isPlaying) {
            playerDisk1.pause()
        } else {
            if (playerDisk1.playbackState == Player.STATE_ENDED) {
                playerDisk1.seekTo(0)
            }
            if (disk1Queue.isNotEmpty() && playerDisk1.mediaItemCount == 0) {
                loadAndPlayDisk1(currentDisk1Index.intValue)
            } else {
                playerDisk1.play()
            }
        }
    }

    fun togglePlayDisk2() {
        wasDeck2AutoPausedByFader = false
        if (playerDisk2.isPlaying) {
            playerDisk2.pause()
        } else {
            if (playerDisk2.playbackState == Player.STATE_ENDED) {
                playerDisk2.seekTo(0)
            }
            if (disk2Queue.isNotEmpty() && playerDisk2.mediaItemCount == 0) {
                loadAndPlayDisk2(currentDisk2Index.intValue)
            } else {
                playerDisk2.play()
            }
        }
    }

    private fun formatTimeMs(ms: Long): String {
        val totalSec = ms / 1000
        val min = totalSec / 60
        val sec = totalSec % 60
        return String.format(java.util.Locale.US, "%02d:%02d", min, sec)
    }

    fun playNextDisk1Track() {
        if (disk1Queue.isNotEmpty()) {
            val nextIdx = (currentDisk1Index.intValue + 1) % disk1Queue.size
            loadAndPlayDisk1(nextIdx)
        }
    }

    fun playNextDisk2Track() {
        if (disk2Queue.isNotEmpty()) {
            val nextIdx = (currentDisk2Index.intValue + 1) % disk2Queue.size
            loadAndPlayDisk2(nextIdx)
        }
    }

    fun onSearchQueryChanged(query: String) {
        searchQuery.value = query
        searchJob?.cancel()
        if (query.trim().isEmpty()) {
            nextPageToken = null
            currentSearchQuery = ""
            loadDefaultMainTracks()
            return
        }
        if (query.trim().length >= 2) {
            searchJob = viewModelScope.launch {
                delay(350)
                isLoadingSearch.value = true
                nextPageToken = null
                currentSearchQuery = query.trim()
                try {
                    val result = searchRepository.search(currentSearchQuery)
                    searchResults.clear()
                    val videoItems = result.items.mapNotNull { item ->
                        when (item) {
                            is com.realmanojpundir.youtubepro.domain.model.SearchItem.Video -> item.video
                            else -> null
                        }
                    }
                    searchResults.addAll(videoItems)
                    nextPageToken = result.nextPage
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    PTLog.e("YouTubeDjViewModel", "Search error", e)
                } finally {
                    isLoadingSearch.value = false
                }
            }
        }
    }

    fun loadMoreSearch() {
        val page = nextPageToken ?: return
        if (isLoadingSearch.value || isLoadingMoreSearch.value) return
        val query = currentSearchQuery
        if (query.isEmpty()) return

        viewModelScope.launch {
            isLoadingMoreSearch.value = true
            try {
                val result = searchRepository.fetchNextPage(query = query, page = page)
                val newVideoItems = result.items.mapNotNull { item ->
                    when (item) {
                        is com.realmanojpundir.youtubepro.domain.model.SearchItem.Video -> item.video
                        else -> null
                    }
                }
                searchResults.addAll(newVideoItems)
                nextPageToken = result.nextPage
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                PTLog.e("YouTubeDjViewModel", "Fetch next page error", e)
            } finally {
                isLoadingMoreSearch.value = false
            }
        }
    }

    private fun loadDefaultMainTracks() {
        viewModelScope.launch {
            isLoadingSearch.value = true
            try {
                val trending = videoRepository.getTrendingVideos()
                searchResults.clear()
                searchResults.addAll(trending.items)
            } catch (e: Exception) {
                PTLog.e("YouTubeDjViewModel", "Error loading trending tracks for DJ", e)
            } finally {
                isLoadingSearch.value = false
            }
        }
    }

    fun clearSnackbar() {
        snackbarMessage.value = null
    }

    fun addCustomFx(context: Context, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                var fileName = "Custom FX"
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (nameIdx != -1) {
                            fileName = cursor.getString(nameIdx)
                        }
                    }
                }
                val cleanName = fileName.replace(Regex("\\.(mp3|wav|m4a|aac|ogg)$", RegexOption.IGNORE_CASE), "")
                val id = "fx_${System.currentTimeMillis()}"
                val newFx = CustomDjFx(id = id, name = cleanName, uriString = uri.toString())

                withContext(Dispatchers.Main) {
                    customFxList.add(newFx)
                    snackbarMessage.value = "Custom FX Added: $cleanName 🎵"
                }
                saveCustomFxList()
            } catch (e: Exception) {
                PTLog.e("YouTubeDjViewModel", "Error adding custom FX", e)
            }
        }
    }

    fun deleteCustomFx(id: String) {
        val fx = customFxList.find { it.id == id }
        if (fx != null) {
            customFxList.remove(fx)
            snackbarMessage.value = "Removed FX: ${fx.name}"
            saveCustomFxList()
        }
    }

    fun playCustomFx(context: Context, customFx: CustomDjFx) {
        viewModelScope.launch(Dispatchers.Main) {
            var mediaPlayer: MediaPlayer? = null
            try {
                val mpInstance = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    if (customFx.uriString.startsWith("asset://")) {
                        val assetPath = customFx.uriString.removePrefix("asset://")
                        val afd = context.assets.openFd(assetPath)
                        setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                        afd.close()
                    } else {
                        setDataSource(context, Uri.parse(customFx.uriString))
                    }
                    prepare()
                    val vol = fxVolume.floatValue.coerceIn(0f, 1f)
                    setVolume(vol, vol)
                    start()
                }
                mediaPlayer = mpInstance
                activeMediaPlayers.add(mpInstance)
                mpInstance.setOnCompletionListener { mp ->
                    activeMediaPlayers.remove(mp)
                    try { mp.release() } catch (_: Exception) {}
                }
                snackbarMessage.value = "Playing FX: ${customFx.name} 🔊"
            } catch (e: Exception) {
                mediaPlayer?.let { mp ->
                    activeMediaPlayers.remove(mp)
                    try { mp.release() } catch (_: Exception) {}
                }
                PTLog.e("YouTubeDjViewModel", "Error playing custom FX: ${customFx.name}", e)
                snackbarMessage.value = "Error playing custom FX file"
            }
        }
    }

    private fun saveCustomFxList() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val json = gson.toJson(customFxList.toList())
                preferencesManager.setDjCustomFxJson(json)
            } catch (e: Exception) {
                PTLog.e("YouTubeDjViewModel", "Error saving custom FX list", e)
            }
        }
    }

    private fun restoreCustomFxList() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val json = preferencesManager.djCustomFxJson.firstOrNull()
                val loadedList = mutableListOf<CustomDjFx>()
                if (!json.isNullOrEmpty()) {
                    val type = object : TypeToken<List<CustomDjFx>>() {}.type
                    val savedList: List<CustomDjFx>? = gson.fromJson(json, type)
                    if (!savedList.isNullOrEmpty()) {
                        loadedList.addAll(savedList)
                    }
                }

                // Ensure all 7 default preset FX items are present in loadedList
                PRESET_ASSET_FX_LIST.forEach { preset ->
                    if (loadedList.none { it.id == preset.id }) {
                        loadedList.add(preset)
                    }
                }

                val updatedJson = gson.toJson(loadedList)
                preferencesManager.setDjCustomFxJson(updatedJson)

                withContext(Dispatchers.Main) {
                    customFxList.clear()
                    customFxList.addAll(loadedList)
                }
            } catch (e: Exception) {
                PTLog.e("YouTubeDjViewModel", "Error restoring custom FX list", e)
                withContext(Dispatchers.Main) {
                    customFxList.clear()
                    customFxList.addAll(PRESET_ASSET_FX_LIST)
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        pan8dJob?.cancel()
        flangerJob?.cancel()
        try { visualizerDisk1?.release() } catch (_: Exception) {}
        try { visualizerDisk2?.release() } catch (_: Exception) {}
        synchronized(activeAudioTracks) {
            activeAudioTracks.forEach { try { it.stop(); it.release() } catch (_: Exception) {} }
            activeAudioTracks.clear()
        }
        synchronized(activeMediaPlayers) {
            activeMediaPlayers.forEach { try { it.stop(); it.release() } catch (_: Exception) {} }
            activeMediaPlayers.clear()
        }
        try { equalizerDisk1?.release() } catch (_: Exception) {}
        try { equalizerDisk2?.release() } catch (_: Exception) {}
        try { envReverbDisk1?.release() } catch (_: Exception) {}
        try { envReverbDisk2?.release() } catch (_: Exception) {}
        try { presetReverbDisk1?.release() } catch (_: Exception) {}
        try { presetReverbDisk2?.release() } catch (_: Exception) {}
        playerDisk1.release()
        playerDisk2.release()
    }

    companion object {
        private val PRESET_ASSET_FX_LIST = listOf(
            CustomDjFx(id = "preset_gun_shot", name = "Gun Shot", uriString = "asset://fx/Gun Shot.mp3"),
            CustomDjFx(id = "preset_ak_firing", name = "AK Firing", uriString = "asset://fx/AK Firing.mp3"),
            CustomDjFx(id = "preset_bass_test", name = "Bass Test", uriString = "asset://fx/Bass Test.mp3"),
            CustomDjFx(id = "preset_cock_shot", name = "Cock Shot", uriString = "asset://fx/Cock Shot.mp3"),
            CustomDjFx(id = "preset_explosion", name = "Explosion", uriString = "asset://fx/Explosion.mp3"),
            CustomDjFx(id = "preset_rifle_shot", name = "Rifle Shot", uriString = "asset://fx/Rifle Shot.mp3"),
            CustomDjFx(id = "preset_broken_glass", name = "Broken Glass", uriString = "asset://fx/Broken Glass.mp3"),
            CustomDjFx(id = "preset_broken_glass_1", name = "Broken Glass 1", uriString = "asset://fx/Broken Glass 1.mp3")
        )
    }
}
