/*
 * YouTube Pro Project Original (2026)
 * realmanojpundir (GitHub.com/realmanojpundir)
 * Licenced Under GPL-3.0+
*/
package com.realmanojpundir.youtubepro.ui.screens.dj

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.rememberLazyListState
import com.realmanojpundir.youtubepro.ui.components.InfiniteScrollEffect
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.realmanojpundir.youtubepro.domain.model.VideoItem
import com.realmanojpundir.youtubepro.ui.components.GlassSurface
import kotlinx.coroutines.launch

data class TrackOptionTarget(
    val deckNumber: Int,
    val index: Int,
    val video: VideoItem
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeDjScreen(
    onBackClick: () -> Unit,
    viewModel: YouTubeDjViewModel = hiltViewModel()
) {
    MaterialTheme(colorScheme = darkColorScheme()) {
        val snackbarHostState = remember { SnackbarHostState() }
        var showTrackPickerSheet by remember { mutableStateOf(false) }
        var showExitConfirmationDialog by remember { mutableStateOf(false) }
        val pagerState = rememberPagerState(initialPage = 1, pageCount = { 3 })
        val coroutineScope = rememberCoroutineScope()
        val keyboardController = LocalSoftwareKeyboardController.current
        val focusManager = LocalFocusManager.current
        var selectedTrackForOptions by remember { mutableStateOf<TrackOptionTarget?>(null) }

        LaunchedEffect(pagerState.currentPage) {
            if (pagerState.currentPage != 0) {
                keyboardController?.hide()
                focusManager.clearFocus()
            }
        }

        val context = LocalContext.current

        val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

        var hasAudioPermission by remember {
            mutableStateOf(
                ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
            )
        }

        val permissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            hasAudioPermission = granted
            if (granted) {
                viewModel.scanDeviceTracks()
            } else {
                viewModel.snackbarMessage.value = "Storage permission required to scan local songs."
            }
        }

        LaunchedEffect(hasAudioPermission) {
            if (hasAudioPermission) {
                viewModel.scanDeviceTracks()
            }
        }

        // Keep Screen Always On while DJ Studio is open
        DisposableEffect(Unit) {
            val activity = context.findActivity()
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            onDispose {
                activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }

        val audioPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetContent()
        ) { uri ->
            uri?.let { viewModel.addCustomFx(context, it) }
        }

        // Intercept back gesture (swipe back or system back button)
        BackHandler(enabled = true) {
            showExitConfirmationDialog = true
        }

        val snackbarMessage by viewModel.snackbarMessage

        LaunchedEffect(snackbarMessage) {
            snackbarMessage?.let { msg ->
                snackbarHostState.showSnackbar(msg)
                viewModel.clearSnackbar()
            }
        }

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surface,
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            )
                        )
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Sleek & Compact DJ Studio Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(30.dp)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "YouTube DJ Studio",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.5).sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                // FIXED Section 1: Dual Decks (Deck 1 & Deck 2) ALWAYS VISIBLE AT TOP (Hidden when Main Track Playlist is active)
                if (pagerState.currentPage != 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        DiskDeckCard(
                            deckNumber = 1,
                            queue = viewModel.disk1Queue,
                            currentIndex = viewModel.currentDisk1Index.intValue,
                            isPlaying = viewModel.isPlayingDisk1.value,
                            isLoading = viewModel.isLoadingDisk1.value,
                            currentPosition = viewModel.currentPositionDisk1.longValue,
                            duration = viewModel.durationDisk1.longValue,
                            cueA = viewModel.cueADisk1.value,
                            cueB = viewModel.cueBDisk1.value,
                            peakLevel = viewModel.audioPeakDisk1.floatValue * viewModel.volume1.floatValue,
                            volume = viewModel.volume1.floatValue,
                            onVolumeChange = { viewModel.setVolume1(it) },
                            bass = viewModel.bassDisk1.floatValue,
                            onBassChange = { viewModel.setEqDisk1(it, viewModel.midDisk1.floatValue, viewModel.trebleDisk1.floatValue) },
                            mid = viewModel.midDisk1.floatValue,
                            onMidChange = { viewModel.setEqDisk1(viewModel.bassDisk1.floatValue, it, viewModel.trebleDisk1.floatValue) },
                            treble = viewModel.trebleDisk1.floatValue,
                            onTrebleChange = { viewModel.setEqDisk1(viewModel.bassDisk1.floatValue, viewModel.midDisk1.floatValue, it) },
                            filter = viewModel.filterDisk1.floatValue,
                            onFilterChange = { viewModel.setFilterDisk1(it) },
                            pitch = viewModel.pitchDisk1.floatValue,
                            onPitchChange = { viewModel.setPitchDisk1(it) },
                            bpm = viewModel.getBpmDisk1(),
                            onSyncDeck = { viewModel.syncDeck1ToDeck2() },
                            onBeatJump = { beats -> viewModel.beatJumpDisk1(beats) },
                            onTogglePlay = { viewModel.togglePlayDisk1() },
                            onSeekTo = { pos -> viewModel.seekToDisk1(pos) },
                            onSetCueA = { viewModel.setHotCueA(1) },
                            onSetCueB = { viewModel.setHotCueB(1) },
                            onJumpCueA = { viewModel.jumpToCueA(1) },
                            onJumpCueB = { viewModel.jumpToCueA(1) },
                            onResetCueA = { viewModel.resetHotCueA(1) },
                            onResetCueB = { viewModel.resetHotCueB(1) },
                            onPitchSpinDown = { viewModel.applyPitchSpinDown(1) },
                            onPitchSpinUp = { viewModel.applyPitchSpinUp(1) },
                            accentColor = Color(0xFF00E676),
                            modifier = Modifier.weight(1f)
                        )

                        DiskDeckCard(
                            deckNumber = 2,
                            queue = viewModel.disk2Queue,
                            currentIndex = viewModel.currentDisk2Index.intValue,
                            isPlaying = viewModel.isPlayingDisk2.value,
                            isLoading = viewModel.isLoadingDisk2.value,
                            currentPosition = viewModel.currentPositionDisk2.longValue,
                            duration = viewModel.durationDisk2.longValue,
                            cueA = viewModel.cueADisk2.value,
                            cueB = viewModel.cueBDisk2.value,
                            peakLevel = viewModel.audioPeakDisk2.floatValue * viewModel.volume2.floatValue,
                            volume = viewModel.volume2.floatValue,
                            onVolumeChange = { viewModel.setVolume2(it) },
                            bass = viewModel.bassDisk2.floatValue,
                            onBassChange = { viewModel.setEqDisk2(it, viewModel.midDisk2.floatValue, viewModel.trebleDisk2.floatValue) },
                            mid = viewModel.midDisk2.floatValue,
                            onMidChange = { viewModel.setEqDisk2(viewModel.bassDisk2.floatValue, it, viewModel.trebleDisk2.floatValue) },
                            treble = viewModel.trebleDisk2.floatValue,
                            onTrebleChange = { viewModel.setEqDisk2(viewModel.bassDisk2.floatValue, viewModel.midDisk2.floatValue, it) },
                            filter = viewModel.filterDisk2.floatValue,
                            onFilterChange = { viewModel.setFilterDisk2(it) },
                            pitch = viewModel.pitchDisk2.floatValue,
                            onPitchChange = { viewModel.setPitchDisk2(it) },
                            bpm = viewModel.getBpmDisk2(),
                            onSyncDeck = { viewModel.syncDeck2ToDeck1() },
                            onBeatJump = { beats -> viewModel.beatJumpDisk2(beats) },
                            onTogglePlay = { viewModel.togglePlayDisk2() },
                            onSeekTo = { pos -> viewModel.seekToDisk2(pos) },
                            onSetCueA = { viewModel.setHotCueA(2) },
                            onSetCueB = { viewModel.setHotCueB(2) },
                            onJumpCueA = { viewModel.jumpToCueA(2) },
                            onJumpCueB = { viewModel.jumpToCueA(2) },
                            onResetCueA = { viewModel.resetHotCueA(2) },
                            onResetCueB = { viewModel.resetHotCueB(2) },
                            onPitchSpinDown = { viewModel.applyPitchSpinDown(2) },
                            onPitchSpinUp = { viewModel.applyPitchSpinUp(2) },
                            accentColor = Color(0xFF2979FF),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // FIXED Section 2: Master Volume & Crossfader Console Card (ALWAYS FIXED DIRECTLY BELOW BOTH DECKS)
                    MasterCrossfaderConsoleCard(
                        masterVolume = viewModel.masterVolume.floatValue,
                        crossfader = viewModel.crossfader.floatValue,
                        masterPeak = viewModel.masterAudioPeak.floatValue,
                        onMasterVolumeChange = { viewModel.setMasterVolume(it) },
                        onCrossfaderChange = { viewModel.setCrossfader(it) },
                        isMasterMuted = viewModel.isMasterMuted.value,
                        onToggleMasterMute = { viewModel.toggleMasterMute() },
                        isAutomixActive = viewModel.isAutomixActive.value,
                        onToggleAutomix = { viewModel.toggleAutomix() },
                        isAutoCrossfading = viewModel.isAutoCrossfading.value,
                        onTriggerAutoCrossfade = { viewModel.triggerManualAutoCrossfade() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }



                // SWIPEABLE Section 3: HorizontalPager occupying bottom area below Crossfader
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) { page ->
                    when (page) {
                        0 -> {
                            // Page 0: Main Track Playlist (Full screen with Online YouTube & Local Storage toggle)
                            MainTrackPickerCard(
                                searchQuery = viewModel.searchQuery.value,
                                searchResults = viewModel.searchResults,
                                isLoading = viewModel.isLoadingSearch.value,
                                isLoadingMore = viewModel.isLoadingMoreSearch.value,
                                hasMore = viewModel.hasMoreSearchResults,
                                localSearchQuery = viewModel.localSearchQuery.value,
                                localTracks = viewModel.localTracks,
                                isLoadingLocal = viewModel.isLoadingLocalTracks.value,
                                hasPermission = hasAudioPermission,
                                onRequestPermission = { permissionLauncher.launch(audioPermission) },
                                disk1Queue = viewModel.disk1Queue,
                                disk2Queue = viewModel.disk2Queue,
                                onQueryChange = { viewModel.onSearchQueryChanged(it) },
                                onLoadMore = { viewModel.loadMoreSearch() },
                                onLocalQueryChange = { viewModel.onLocalSearchQueryChanged(it) },
                                onScanDevice = { viewModel.scanDeviceTracks() },
                                onToggleDisk1 = { video -> viewModel.toggleDisk1(video) },
                                onToggleDisk2 = { video -> viewModel.toggleDisk2(video) },
                                onPlayToPausedDeck = { video ->
                                    viewModel.loadAndPlayTrackToDeck(video)
                                    keyboardController?.hide()
                                    focusManager.clearFocus()
                                    coroutineScope.launch { pagerState.animateScrollToPage(1) }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        1 -> {
                            // Page 1: Deck 1 Queue List & Deck 2 Queue List (DEFAULT INITIAL PAGE)
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                DeckQueueCard(
                                    deckNumber = 1,
                                    queue = viewModel.disk1Queue,
                                    currentIndex = viewModel.currentDisk1Index.intValue,
                                    isTrackDownloading = { id -> viewModel.isTrackDownloading(id) },
                                    onPlayTrack = { index -> viewModel.loadAndPlayDisk1(index) },
                                    onLongClickTrack = { index ->
                                        selectedTrackForOptions = TrackOptionTarget(1, index, viewModel.disk1Queue[index])
                                    },
                                    onClearQueue = { viewModel.clearQueue(1) },
                                    accentColor = Color(0xFF00E676),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )

                                DeckQueueCard(
                                    deckNumber = 2,
                                    queue = viewModel.disk2Queue,
                                    currentIndex = viewModel.currentDisk2Index.intValue,
                                    isTrackDownloading = { id -> viewModel.isTrackDownloading(id) },
                                    onPlayTrack = { index -> viewModel.loadAndPlayDisk2(index) },
                                    onLongClickTrack = { index ->
                                        selectedTrackForOptions = TrackOptionTarget(2, index, viewModel.disk2Queue[index])
                                    },
                                    onClearQueue = { viewModel.clearQueue(2) },
                                    accentColor = Color(0xFF2979FF),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                        }
                        2 -> {
                            // Page 2: Presets & FX (EQ Presets, Trending Presets, FX Vol, Upload FX & Custom FX Sampler Pads)
                            PresetsAndFxCard(
                                fxVolume = viewModel.fxVolume.floatValue,
                                onFxVolumeChange = { viewModel.setFxVolume(it) },
                                selectedTrendingPreset = viewModel.selectedTrendingPreset.value,
                                onApplyTrendingPreset = { viewModel.applyTrendingPreset(it) },
                                selectedEqPreset = viewModel.selectedEqPreset.value,
                                onApplyEqPreset = { name, b, m, t -> viewModel.applyEqPreset(name, b, m, t) },
                                customFxList = viewModel.customFxList,
                                onAddCustomFx = { audioPickerLauncher.launch("audio/*") },
                                onPlayCustomFx = { customFx -> viewModel.playCustomFx(context, customFx) },
                                onDeleteCustomFx = { id -> viewModel.deleteCustomFx(id) },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }

        // Exit DJ Studio Confirmation Dialog
        if (showExitConfirmationDialog) {
            AlertDialog(
                onDismissRequest = { showExitConfirmationDialog = false },
                icon = {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(32.dp)
                    )
                },
                title = {
                    Text(
                        text = "Exit DJ Studio?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = "Live DJ session chal raha hai. Kya aap DJ Studio se bahar jana chahte hain?",
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showExitConfirmationDialog = false
                            onBackClick()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Yes, Exit", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    OutlinedButton(
                        onClick = { showExitConfirmationDialog = false },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("No, Keep Playing", fontWeight = FontWeight.Bold)
                    }
                },
                shape = RoundedCornerShape(20.dp)
            )
        }

        // Main Track Picker Modal Bottom Sheet
        if (showTrackPickerSheet) {
            MainTrackPickerBottomSheet(
                searchQuery = viewModel.searchQuery.value,
                searchResults = viewModel.searchResults,
                isLoading = viewModel.isLoadingSearch.value,
                disk1Queue = viewModel.disk1Queue,
                disk2Queue = viewModel.disk2Queue,
                onQueryChange = { viewModel.onSearchQueryChanged(it) },
                onToggleDisk1 = { video -> viewModel.toggleDisk1(video) },
                onToggleDisk2 = { video -> viewModel.toggleDisk2(video) },
                onPlayToPausedDeck = { video ->
                    viewModel.loadAndPlayTrackToDeck(video)
                    keyboardController?.hide()
                    focusManager.clearFocus()
                    showTrackPickerSheet = false
                    coroutineScope.launch { pagerState.animateScrollToPage(1) }
                },
                onDismiss = { showTrackPickerSheet = false }
            )
        }

        // Track Options Bottom Sheet
        selectedTrackForOptions?.let { target ->
            TrackOptionsMenuBottomSheet(
                deckNumber = target.deckNumber,
                index = target.index,
                queueSize = if (target.deckNumber == 1) viewModel.disk1Queue.size else viewModel.disk2Queue.size,
                video = target.video,
                onPlay = {
                    if (target.deckNumber == 1) viewModel.loadAndPlayDisk1(target.index)
                    else viewModel.loadAndPlayDisk2(target.index)
                },
                onMoveUp = {
                    if (target.deckNumber == 1) viewModel.moveUpDisk1(target.index)
                    else viewModel.moveUpDisk2(target.index)
                },
                onMoveDown = {
                    if (target.deckNumber == 1) viewModel.moveDownDisk1(target.index)
                    else viewModel.moveDownDisk2(target.index)
                },
                onSendToOtherDeck = {
                    if (target.deckNumber == 1) viewModel.moveTrackFromDeck1ToDeck2(target.index)
                    else viewModel.moveTrackFromDeck2ToDeck1(target.index)
                },
                onDelete = {
                    if (target.deckNumber == 1) viewModel.removeFromDisk1(target.index)
                    else viewModel.removeFromDisk2(target.index)
                },
                onDownloadAudio = {
                    viewModel.triggerPermanentDownload(target.video)
                },
                onDismiss = { selectedTrackForOptions = null }
            )
        }
    }
}
}

@Composable
fun DiskDeckCard(
    deckNumber: Int,
    queue: List<VideoItem>,
    currentIndex: Int,
    isPlaying: Boolean,
    isLoading: Boolean,
    currentPosition: Long,
    duration: Long,
    cueA: Long?,
    cueB: Long?,
    peakLevel: Float,
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    bass: Float,
    onBassChange: (Float) -> Unit,
    mid: Float,
    onMidChange: (Float) -> Unit,
    treble: Float,
    onTrebleChange: (Float) -> Unit,
    filter: Float = 0.5f,
    onFilterChange: (Float) -> Unit = {},
    pitch: Float,
    onPitchChange: (Float) -> Unit,
    bpm: Int = 128,
    onSyncDeck: () -> Unit = {},
    onBeatJump: (Int) -> Unit = {},
    onTogglePlay: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSetCueA: () -> Unit,
    onSetCueB: () -> Unit,
    onJumpCueA: () -> Unit,
    onJumpCueB: () -> Unit,
    onResetCueA: () -> Unit,
    onResetCueB: () -> Unit,
    onPitchSpinDown: () -> Unit,
    onPitchSpinUp: () -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val currentTrack = queue.getOrNull(currentIndex)
    val infiniteTransition = rememberInfiniteTransition(label = "diskRotation")
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    val blinkTransition = rememberInfiniteTransition(label = "blinkAnimation")
    val blinkAlpha by blinkTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "blink"
    )

    var activeDeckTab by remember { mutableStateOf("Volume") }

    val currentSliderValue = when (activeDeckTab) {
        "Volume" -> volume
        "Bass" -> bass
        "Vocal" -> mid
        "Treble" -> treble
        "Filter" -> filter
        "Pitch" -> ((pitch - 0.84f) / (1.16f - 0.84f)).coerceIn(0f, 1f)
        else -> volume
    }

    val onSliderValueChange: (Float) -> Unit = { newVal ->
        when (activeDeckTab) {
            "Volume" -> onVolumeChange(newVal)
            "Bass" -> onBassChange(newVal)
            "Vocal" -> onMidChange(newVal)
            "Treble" -> onTrebleChange(newVal)
            "Filter" -> onFilterChange(newVal)
            "Pitch" -> {
                val mappedPitch = 0.84f + newVal * (1.16f - 0.84f)
                onPitchChange(mappedPitch)
            }
        }
    }

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        ),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, accentColor.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp, start = 8.dp, end = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Deck Header Tabs (Volume, Bass, Vocal, Treble, Filter, Pitch)
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val deckTabs = listOf("Volume", "Bass", "Vocal", "Treble", "Filter", "Pitch")
                items(deckTabs) { tab ->
                    val isSelected = activeDeckTab == tab
                    val isModified = when (tab) {
                        "Volume" -> Math.abs(volume - 0.65f) > 0.01f
                        "Bass" -> Math.abs(bass - 0.5f) > 0.01f
                        "Vocal" -> Math.abs(mid - 0.5f) > 0.01f
                        "Treble" -> Math.abs(treble - 0.5f) > 0.01f
                        "Filter" -> Math.abs(filter - 0.5f) > 0.01f
                        "Pitch" -> Math.abs(pitch - 1.0f) > 0.01f
                        else -> false
                    }
                    val textColor = if (isModified) {
                        Color.Yellow.copy(alpha = if (isSelected) 1.0f else blinkAlpha)
                    } else {
                        if (isSelected) Color.Black else Color.White
                    }

                    Surface(
                        onClick = {
                            if (activeDeckTab == tab) {
                                when (tab) {
                                    "Volume" -> onVolumeChange(0.65f)
                                    "Bass" -> onBassChange(0.5f)
                                    "Vocal" -> onMidChange(0.5f)
                                    "Treble" -> onTrebleChange(0.5f)
                                    "Filter" -> onFilterChange(0.5f)
                                    "Pitch" -> onPitchChange(1.0f)
                                }
                            } else {
                                activeDeckTab = tab
                            }
                        },
                        color = if (isSelected) accentColor else Color.Black.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.height(24.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            var dragAccumulator by remember { mutableFloatStateOf(0f) }
            var startScrubPos by remember { mutableLongStateOf(0L) }

            val beatJumpScale = if (isPlaying && peakLevel > 0.40f) {
                val peakRatio = ((peakLevel - 0.40f) / 0.80f).coerceIn(0f, 1f)
                1.0f + (peakRatio * 0.075f)
            } else {
                1.0f
            }

            val turntableBorderColor = if (isPlaying && peakLevel > 0.60f) {
                lerp(accentColor, Color.White, ((peakLevel - 0.60f) / 0.50f).coerceIn(0f, 0.85f))
            } else {
                accentColor
            }

            // Turntable & Vertical VU Meter & Volume Fader Row
            Row(
                modifier = Modifier
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (deckNumber == 2) {
                    VerticalPilotLedIndicator(
                        peakLevel = peakLevel,
                        segmentCount = 24,
                        modifier = Modifier
                            .width(18.dp)
                            .height(115.dp)
                    )
                } else {
                    VerticalVolumeSlider(
                        value = currentSliderValue,
                        onValueChange = onSliderValueChange,
                        accentColor = accentColor,
                        modifier = Modifier
                            .width(18.dp)
                            .height(115.dp)
                    )
                }

                // Interactive Jog Wheel Turntable (Perfect Center with Bass Boom Jump)
                Box(
                    modifier = Modifier
                        .size(115.dp)
                        .graphicsLayer(scaleX = beatJumpScale, scaleY = beatJumpScale)
                        .clip(CircleShape)
                        .background(Color.Black)
                        .border(4.dp, Brush.sweepGradient(listOf(turntableBorderColor, Color.DarkGray, turntableBorderColor)), CircleShape)
                        .pointerInput(duration) {
                            detectTapGestures(
                                onTap = {
                                    if (queue.isNotEmpty()) {
                                        onTogglePlay()
                                    }
                                }
                            )
                        }
                        .pointerInput(duration + 1L) {
                            detectHorizontalDragGestures(
                                onDragStart = { 
                                    dragAccumulator = 0f
                                    startScrubPos = currentPosition
                                },
                                onDragEnd = { dragAccumulator = 0f }
                            ) { change, dragAmount ->
                                change.consume()
                                dragAccumulator += dragAmount
                                if (duration > 0L) {
                                    val seekDelta = (dragAccumulator * 120L).toLong()
                                    val newPos = (startScrubPos + seekDelta).coerceIn(0L, duration)
                                    onSeekTo(newPos)
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (currentTrack?.thumbnailUrl != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(currentTrack.thumbnailUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .rotate(if (isPlaying) rotationAngle else 0f)
                        )
                    }

                    // Vinyl Grooves effect & Center Spindle
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.85f))
                            .border(2.dp, Color.LightGray, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                    }

                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(32.dp),
                            color = accentColor,
                            strokeWidth = 3.dp
                        )
                    }
                }

                if (deckNumber == 1) {
                    VerticalPilotLedIndicator(
                        peakLevel = peakLevel,
                        segmentCount = 24,
                        modifier = Modifier
                            .width(18.dp)
                            .height(115.dp)
                    )
                } else {
                    VerticalVolumeSlider(
                        value = currentSliderValue,
                        onValueChange = onSliderValueChange,
                        accentColor = accentColor,
                        modifier = Modifier
                            .width(18.dp)
                            .height(115.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // BPM Counter, 4-Beat LED Pulse Visualizer & SYNC Button Header Row
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, Color(0xFFFFD600).copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "$bpm BPM",
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFFFD600)
                    )
                }

                // 4-Beat LED Pulse Counter (1 - 2 - 3 - 4 Rhythmic Beat LEDs)
                val beatMs = (60000.0 / bpm.coerceAtLeast(1)).coerceAtLeast(100.0)
                val currentBeat = if (isPlaying && duration > 0L) (((currentPosition / beatMs) % 4) + 1).toInt() else 0

                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 3.dp, vertical = 2.dp)
                ) {
                    (1..4).forEach { beat ->
                        val isActive = currentBeat == beat
                        Box(
                            modifier = Modifier
                                .size(width = 14.dp, height = 13.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (isActive) accentColor
                                    else accentColor.copy(alpha = 0.15f)
                                )
                                .border(
                                    width = 0.5.dp,
                                    color = if (isActive) Color.White else accentColor.copy(alpha = 0.3f),
                                    shape = RoundedCornerShape(2.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = beat.toString(),
                                fontSize = 8.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center,
                                style = TextStyle(
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                color = if (isActive) Color.Black else accentColor.copy(alpha = 0.7f)
                            )
                        }
                    }
                }

                Surface(
                    onClick = onSyncDeck,
                    color = accentColor.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, accentColor)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FlashOn,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(10.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "SYNC",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = accentColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Track Title & Artist
            Text(
                text = currentTrack?.title ?: "No Track Loaded",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = currentTrack?.uploaderName ?: "Select from Main Playlist",
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Audio Spectrum Waveform Seek Bar & Timers
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                WaveformSeekBar(
                    trackId = currentTrack?.id,
                    currentPosition = currentPosition,
                    duration = duration,
                    isPlaying = isPlaying,
                    peakLevel = peakLevel,
                    accentColor = accentColor,
                    onSeekTo = onSeekTo
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatTimeMs(currentPosition),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                    Text(
                        text = formatTimeMs(duration),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            var lastClickA by remember { mutableLongStateOf(0L) }
            var lastClickB by remember { mutableLongStateOf(0L) }

            // Hot Cues, Beat Jump & Pitch Effect Buttons Row (Spacious Pro UI)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Beat Jump Back -4B
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onBeatJump(-4) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "-4B", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                }

                // Beat Jump Forward +4B
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onBeatJump(4) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "+4B", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                }

                // CUE A Button
                Surface(
                    onClick = {
                        val now = System.currentTimeMillis()
                        if (now - lastClickA < 350L) {
                            onResetCueA()
                            lastClickA = 0L
                        } else {
                            if (cueA != null) onJumpCueA() else onSetCueA()
                            lastClickA = now
                        }
                    },
                    shape = RoundedCornerShape(6.dp),
                    color = if (cueA != null) accentColor.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (cueA != null) accentColor else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.weight(1.1f).height(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (cueA != null) "C A" else "+C A",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (cueA != null) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // CUE B Button
                Surface(
                    onClick = {
                        val now = System.currentTimeMillis()
                        if (now - lastClickB < 350L) {
                            onResetCueB()
                            lastClickB = 0L
                        } else {
                            if (cueB != null) onJumpCueB() else onSetCueB()
                            lastClickB = now
                        }
                    },
                    shape = RoundedCornerShape(6.dp),
                    color = if (cueB != null) Color(0xFFFF9100).copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (cueB != null) Color(0xFFFF9100) else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.weight(1.1f).height(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (cueB != null) "C B" else "+C B",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (cueB != null) Color(0xFFFF9100) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // P- Button (Spin-Down)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onPitchSpinDown() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "P-", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                }

                // P+ Button (Spin-Up)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onPitchSpinUp() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "P+", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

private fun formatTimeMs(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
}

@Composable
fun WaveformSeekBar(
    trackId: String?,
    currentPosition: Long,
    duration: Long,
    isPlaying: Boolean = false,
    peakLevel: Float = 0.5f,
    accentColor: Color,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val barCount = 36
    val heights = remember(trackId) {
        if (trackId == null) {
            FloatArray(barCount) { 0.25f }
        } else {
            val seed = trackId.hashCode()
            val rnd = java.util.Random(seed.toLong())
            FloatArray(barCount) { i ->
                val posRatio = i.toFloat() / barCount
                val baseEnergy = when {
                    posRatio < 0.15f -> 0.25f + rnd.nextFloat() * 0.35f
                    posRatio in 0.35f..0.65f -> 0.65f + rnd.nextFloat() * 0.35f
                    posRatio > 0.85f -> 0.2f + rnd.nextFloat() * 0.3f
                    else -> 0.4f + rnd.nextFloat() * 0.45f
                }
                baseEnergy.coerceIn(0.18f, 1.0f)
            }
        }
    }

    val progress = if (duration > 0L) (currentPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
    val peakGlow = (peakLevel.coerceIn(0f, 1.2f) / 1.0f).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(30.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.65f))
            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
            .pointerInput(duration) {
                detectTapGestures { offset ->
                    if (duration > 0L) {
                        val tapRatio = (offset.x / size.width).coerceIn(0f, 1f)
                        onSeekTo((tapRatio * duration.toFloat()).toLong())
                    }
                }
            }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 3.dp)
        ) {
            val width = size.width
            val height = size.height
            val barWidth = (width / barCount) * 0.65f
            val spacing = (width / barCount) * 0.35f
            val activeWidth = progress * width

            // Draw Pro DJ Beat-Grid Overlay Lines across Waveform
            val gridCount = 16
            for (g in 1 until gridCount) {
                val gx = g * (width / gridCount)
                val isMajorBeat = (g % 4 == 0)
                drawLine(
                    color = Color.White.copy(alpha = if (isMajorBeat) 0.30f else 0.12f),
                    start = Offset(gx, 0f),
                    end = Offset(gx, height),
                    strokeWidth = if (isMajorBeat) 1.5f else 0.75f
                )
            }

            for (i in 0 until barCount) {
                val x = i * (barWidth + spacing)
                val isPlayed = (x + barWidth / 2f) <= activeWidth

                // Exact 100% authentic track spectrum bar height (NO motion/height distortion)
                val barHeight = height * heights[i]
                val top = (height - barHeight) / 2f

                // High beat peak light glow intensity exclusively on spectrum bars (Green for Deck 1, Blue for Deck 2)
                val color = if (isPlayed) {
                    if (isPlaying) {
                        if (peakGlow > 0.40f) {
                            val flashRatio = ((peakGlow - 0.40f) / 0.60f).coerceIn(0f, 1f)
                            // Bright vibrant glow burst in deck's accent color (Green/Blue) on beat peak
                            lerp(accentColor.copy(alpha = 0.85f), accentColor, flashRatio)
                        } else {
                            accentColor.copy(alpha = (0.75f + 0.25f * (peakGlow / 0.40f)).coerceIn(0.75f, 1.0f))
                        }
                    } else {
                        accentColor
                    }
                } else {
                    val unplayedAlpha = if (isPlaying) (0.20f + 0.15f * peakGlow).coerceIn(0.20f, 0.35f) else 0.22f
                    accentColor.copy(alpha = unplayedAlpha)
                }

                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(2.5f, 2.5f)
                )
            }

            if (duration > 0L) {
                val playheadX = activeWidth.coerceIn(0f, width)
                drawLine(
                    color = Color.White,
                    start = Offset(playheadX, 0f),
                    end = Offset(playheadX, height),
                    strokeWidth = 2.5.dp.toPx()
                )
            }
        }
    }
}

@Composable
fun PilotLedIndicator(
    peakLevel: Float,
    segmentCount: Int = 24,
    modifier: Modifier = Modifier
) {
    val segmentColors = remember(segmentCount) {
        List(segmentCount) { idx ->
            val ratio = (idx + 1).toFloat() / segmentCount.toFloat()
            when {
                ratio <= 0.32f -> Color(0xFFFFD600) // Low (Yellow)
                ratio <= 0.75f -> Color(0xFF00E676) // Normal (Green)
                ratio <= 0.90f -> Color(0xFFFF9100) // Warning (Orange)
                else -> Color(0xFFFF1744)           // Danger / Clip Peak (Red)
            }
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = 0.55f))
            .padding(horizontal = 4.dp, vertical = 3.dp)
    ) {
        segmentColors.forEachIndexed { idx, segmentColor ->
            val threshold = (idx + 1).toFloat() / segmentCount.toFloat()
            val isLit = peakLevel >= threshold
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(11.dp)
                    .padding(horizontal = 0.3.dp)
                    .clip(RoundedCornerShape(0.6.dp))
                    .background(
                        if (isLit) segmentColor 
                        else segmentColor.copy(alpha = 0.18f)
                    )
            )
        }
    }
}

@Composable
fun VerticalPilotLedIndicator(
    peakLevel: Float,
    segmentCount: Int = 24,
    modifier: Modifier = Modifier
) {
    val segmentColors = remember(segmentCount) {
        List(segmentCount) { idx ->
            val ratio = (idx + 1).toFloat() / segmentCount.toFloat()
            when {
                ratio <= 0.35f -> Color(0xFFFFD600) // Low (Yellow)
                ratio <= 0.75f -> Color(0xFF00E676) // Normal (Green)
                ratio <= 0.90f -> Color(0xFFFF9100) // Warning (Orange)
                else -> Color(0xFFFF1744)           // Danger / Clip Peak (Red)
            }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(1.0.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.8f))
            .padding(horizontal = 3.dp, vertical = 4.dp)
    ) {
        segmentColors.reversed().forEachIndexed { reversedIdx, segmentColor ->
            val idx = segmentCount - 1 - reversedIdx
            val threshold = (idx + 1).toFloat() / segmentCount.toFloat()
            val isLit = peakLevel >= threshold
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(0.8.dp))
                    .background(
                        if (isLit) segmentColor 
                        else segmentColor.copy(alpha = 0.15f)
                    )
            )
        }
    }
}

@Composable
fun VerticalVolumeSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val currentVal by rememberUpdatedState(value)
    val currentOnValChange by rememberUpdatedState(onValueChange)

    Box(
        modifier = modifier
            .width(22.dp)
            .height(115.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black.copy(alpha = 0.75f))
            .border(1.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val tapRatio = (1.0f - (offset.y / size.height)).coerceIn(0f, 1f)
                    currentOnValChange(tapRatio)
                }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures { change, dragAmount ->
                    change.consume()
                    val heightPx = size.height.toFloat()
                    if (heightPx > 0f) {
                        val delta = -dragAmount / heightPx
                        val updated = (currentVal + delta).coerceIn(0f, 1f)
                        currentOnValChange(updated)
                    }
                }
            },
        contentAlignment = Alignment.BottomCenter
    ) {
        // Track background groove
        Box(
            modifier = Modifier
                .width(5.dp)
                .fillMaxHeight(0.85f)
                .clip(CircleShape)
                .background(Color.DarkGray.copy(alpha = 0.6f)),
            contentAlignment = Alignment.BottomCenter
        ) {
            // Active level fill gradient
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight(value.coerceIn(0f, 1f))
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(accentColor.copy(alpha = 0.5f), accentColor)
                        )
                    )
            )
        }

        // Fader Thumb / Knob (Pro DJ Style - Top is High, Bottom is Low)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 2.dp, top = 2.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            val totalH = constraints.maxHeight.toFloat()
            val thumbH = 20.dp
            val thumbHPx = with(LocalDensity.current) { thumbH.toPx() }
            val thumbOffsetY = (1.0f - value.coerceIn(0f, 1f)) * maxOf(0f, totalH - thumbHPx)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(thumbH)
                    .offset(y = with(LocalDensity.current) { thumbOffsetY.toDp() })
                    .clip(RoundedCornerShape(4.dp))
                    .background(accentColor)
                    .border(1.5.dp, Color.White, RoundedCornerShape(4.dp)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(12.dp)
                        .height(2.5.dp)
                        .background(Color.Black)
                )
            }
        }
    }
}

@Composable
fun ProHorizontalSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    activeBrush: Brush,
    modifier: Modifier = Modifier
) {
    val currentVal by rememberUpdatedState(value)
    val currentOnValChange by rememberUpdatedState(onValueChange)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black.copy(alpha = 0.7f))
            .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val tapRatio = (offset.x / size.width).coerceIn(0f, 1f)
                    currentOnValChange(tapRatio)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, dragAmount ->
                    change.consume()
                    val widthPx = size.width.toFloat()
                    if (widthPx > 0f) {
                        val delta = dragAmount / widthPx
                        val updated = (currentVal + delta).coerceIn(0f, 1f)
                        currentOnValChange(updated)
                    }
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        // Track Background Groove with Full Active Brush
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .height(8.dp)
                .align(Alignment.Center)
                .clip(CircleShape)
                .background(activeBrush)
        )

        // Tactile Knob Thumb
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            val totalW = constraints.maxWidth.toFloat()
            val thumbW = 22.dp
            val thumbWPx = with(LocalDensity.current) { thumbW.toPx() }
            val thumbOffsetX = value.coerceIn(0f, 1f) * maxOf(0f, totalW - thumbWPx)

            Box(
                modifier = Modifier
                    .width(thumbW)
                    .fillMaxHeight(0.8f)
                    .offset(x = with(LocalDensity.current) { thumbOffsetX.toDp() })
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White)
                    .border(1.dp, Color.DarkGray, RoundedCornerShape(4.dp)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(12.dp)
                        .background(Color.Black)
                )
            }
        }
    }
}

data class DjEqPreset(
    val name: String,
    val bass: Float,
    val mid: Float,
    val treble: Float
)

val DJ_EQ_PRESETS = listOf(
    DjEqPreset("Flat", 0.5f, 0.5f, 0.5f),
    DjEqPreset("Bass Boost", 0.95f, 0.5f, 0.6f),
    DjEqPreset("Vocal Cut", 0.1f, 0.95f, 0.45f),
    DjEqPreset("Bass Kill", 0.0f, 0.75f, 0.75f),
    DjEqPreset("Club Mix", 0.85f, 0.4f, 0.85f),
    DjEqPreset("Treble Boost", 0.4f, 0.5f, 0.90f)
)

val TRENDING_PRESETS = listOf(
    "Normal",
    "Flanger / Phaser",
    "Slowed + Reverb",
    "Nightcore",
    "Lo-Fi",
    "8D Audio",
    "Echo Effect",
    "Delay",
    "Reverb"
)

@Composable
fun MasterCrossfaderConsoleCard(
    masterVolume: Float,
    crossfader: Float,
    masterPeak: Float,
    onMasterVolumeChange: (Float) -> Unit,
    onCrossfaderChange: (Float) -> Unit,
    isMasterMuted: Boolean,
    onToggleMasterMute: () -> Unit,
    isAutomixActive: Boolean = false,
    onToggleAutomix: () -> Unit = {},
    isAutoCrossfading: Boolean = false,
    onTriggerAutoCrossfade: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Master Volume Header Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
            ) {
                // Clickable Speaker Icon & "Master" Text for Mute/Unmute
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onToggleMasterMute() }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = if (isMasterMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                        contentDescription = "Mute/Unmute Master",
                        tint = if (isMasterMuted) Color.Red else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Master",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isMasterMuted) Color.Red else MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                PilotLedIndicator(
                    peakLevel = if (isMasterMuted) 0f else masterPeak,
                    segmentCount = 52,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = "${(masterVolume * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            ProHorizontalSlider(
                value = masterVolume,
                onValueChange = onMasterVolumeChange,
                activeBrush = Brush.horizontalGradient(
                    listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), MaterialTheme.colorScheme.primary)
                )
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Gradient Crossfader (A <-> 0 <-> B) + AI Automix Controls
            val disk1Color = Color(0xFF00E676)
            val disk2Color = Color(0xFF2979FF)
            val crossfaderColor = lerp(disk1Color, disk2Color, crossfader)
            val gain1 = kotlin.math.cos(crossfader * Math.PI / 2.0).toFloat()
            val gain2 = kotlin.math.sin(crossfader * Math.PI / 2.0).toFloat()
            val pct1 = (gain1 * 100).toInt()
            val pct2 = (gain2 * 100).toInt()

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DECK 1 ($pct1%)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = disk1Color
                    )

                    // AI Automix & Crossfade Controls Row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = isAutomixActive,
                            onClick = onToggleAutomix,
                            label = {
                                Text(
                                    text = if (isAutomixActive) "🤖 Automix ON" else "🤖 Automix OFF",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.height(24.dp)
                        )

                        Button(
                            onClick = onTriggerAutoCrossfade,
                            enabled = !isAutoCrossfading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFF9800),
                                contentColor = Color.Black
                            ),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.height(24.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (isAutoCrossfading) "Fading..." else "⚡ Auto-Fade",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Text(
                        text = "DECK 2 ($pct2%)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = disk2Color
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                ProHorizontalSlider(
                    value = crossfader,
                    onValueChange = onCrossfaderChange,
                    activeBrush = SolidColor(crossfaderColor)
                )
            }
        }
    }
}

@Composable
fun PresetsAndFxCard(
    fxVolume: Float,
    onFxVolumeChange: (Float) -> Unit,
    selectedTrendingPreset: String,
    onApplyTrendingPreset: (String) -> Unit,
    selectedEqPreset: String,
    onApplyEqPreset: (String, Float, Float, Float) -> Unit,
    customFxList: List<CustomDjFx>,
    onAddCustomFx: () -> Unit,
    onPlayCustomFx: (CustomDjFx) -> Unit,
    onDeleteCustomFx: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {


            // Section C: EQ Presets Bar
            Text("EQ Presets", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(DJ_EQ_PRESETS) { preset ->
                    val isSelected = selectedEqPreset == preset.name
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            onApplyEqPreset(preset.name, preset.bass, preset.mid, preset.treble)
                        },
                        label = { Text(preset.name, fontSize = 10.5.sp, fontWeight = FontWeight.Bold) },
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            // Section D: Trending Presets Bar
            Text("Trending Presets", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(TRENDING_PRESETS) { preset ->
                    val isSelected = selectedTrendingPreset == preset
                    FilterChip(
                        selected = isSelected,
                        onClick = { onApplyTrendingPreset(preset) },
                        label = { Text(preset, fontSize = 10.5.sp, fontWeight = FontWeight.Bold) },
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            // Sound FX Section (Volume Control Slider + Upload FX Button Row)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Volume Icon & Label & Slider
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (fxVolume == 0f) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "FX Vol: ${(fxVolume * 100).toInt()}%",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    ProHorizontalSlider(
                        value = fxVolume,
                        onValueChange = onFxVolumeChange,
                        activeBrush = Brush.horizontalGradient(
                            listOf(
                                Color(0xFFFF9800),
                                Color(0xFFFF5722)
                            )
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Upload FX Button
                Button(
                    onClick = onAddCustomFx,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Upload FX", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (customFxList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No custom FX added yet. Tap '+ Upload FX' to add .mp3 / .wav files!",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                // Display 4 Custom FX Pads per Row in a fixed-width grid
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    customFxList.chunked(4).forEach { rowFxList ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowFxList.forEach { customFx ->
                                Card(
                                    onClick = { onPlayCustomFx(customFx) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        // Small delete button at top-right
                                        IconButton(
                                            onClick = { onDeleteCustomFx(customFx.id) },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(18.dp)
                                                .padding(2.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Delete FX",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }

                                        // Center Content: Play Icon + Name
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 4.dp, vertical = 2.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PlayArrow,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = customFx.name,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            // Fill remaining columns in incomplete row to maintain exact 1/4th fixed width
                            repeat(4 - rowFxList.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MainTrackPickerCard(
    searchQuery: String,
    searchResults: List<VideoItem>,
    isLoading: Boolean,
    isLoadingMore: Boolean = false,
    hasMore: Boolean = false,
    localSearchQuery: String,
    localTracks: List<VideoItem>,
    isLoadingLocal: Boolean,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    disk1Queue: List<VideoItem>,
    disk2Queue: List<VideoItem>,
    onQueryChange: (String) -> Unit,
    onLoadMore: () -> Unit = {},
    onLocalQueryChange: (String) -> Unit,
    onScanDevice: () -> Unit,
    onToggleDisk1: (VideoItem) -> Unit,
    onToggleDisk2: (VideoItem) -> Unit,
    onPlayToPausedDeck: (VideoItem) -> Unit,
    modifier: Modifier = Modifier
) {
    var isLocalMode by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val filteredLocalTracks = remember(localSearchQuery, localTracks) {
        if (localSearchQuery.isBlank()) localTracks
        else localTracks.filter {
            it.title.contains(localSearchQuery, ignoreCase = true) ||
            it.uploaderName.contains(localSearchQuery, ignoreCase = true)
        }
    }

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isLocalMode) "🎵 Local Playlist (.mp3, .m4a)" else "🎵 Main Track Playlist",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { isLocalMode = false },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (!isLocalMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            contentColor = if (!isLocalMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(28.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("🌐 YouTube", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = { isLocalMode = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLocalMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            contentColor = if (isLocalMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(28.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("📱 Local", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    if (isLocalMode) {
                        IconButton(
                            onClick = onScanDevice,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Scan",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (!isLocalMode) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Search YouTube songs for DJ mix...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
            } else {
                OutlinedTextField(
                    value = localSearchQuery,
                    onValueChange = onLocalQueryChange,
                    placeholder = { Text("Search local music (.mp3, .m4a)...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (localSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { onLocalQueryChange("") }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
            }

            if (!isLocalMode) {
                if (isLoading) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (searchResults.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text("No tracks found. Search songs above!", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                } else {
                    Box(modifier = Modifier.weight(1f)) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(searchResults, key = { index, video -> "${video.id}_$index" }) { _, video ->
                                val inDisk1 = disk1Queue.any { it.id == video.id }
                                val inDisk2 = disk2Queue.any { it.id == video.id }
                                TrackRowItem(
                                    video = video,
                                    inDisk1 = inDisk1,
                                    inDisk2 = inDisk2,
                                    onToggleDisk1 = { onToggleDisk1(video) },
                                    onToggleDisk2 = { onToggleDisk2(video) },
                                    onPlayToPausedDeck = { onPlayToPausedDeck(video) }
                                )
                            }
                        }

                        InfiniteScrollEffect(
                            listState = listState,
                            buffer = 5,
                            enabled = !isLoading && !isLoadingMore && hasMore,
                            onLoadMore = onLoadMore
                        )
                    }
                }
            } else {
                if (!hasPermission) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Icon(imageVector = Icons.Default.FolderOpen, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
                            Text("Storage Permission Required", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Device aur memory card se .mp3 aur .m4a gano ko scan karne ke liye permission chahiye.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                            Button(onClick = onRequestPermission, shape = RoundedCornerShape(12.dp)) {
                                Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Grant Permission & Scan", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else if (isLoadingLocal) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator()
                            Text("Scanning memory card & device (.mp3, .m4a)...", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else if (filteredLocalTracks.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Icon(imageVector = Icons.Default.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(40.dp))
                            Text(if (localTracks.isEmpty()) "No local audio (.mp3, .m4a) found." else "No matching local tracks found.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, textAlign = TextAlign.Center)
                            Button(onClick = onScanDevice, shape = RoundedCornerShape(10.dp)) {
                                Text("Scan Storage Now", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    Box(modifier = Modifier.weight(1f)) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(filteredLocalTracks, key = { index, video -> "${video.id}_$index" }) { _, video ->
                                val inDisk1 = disk1Queue.any { it.id == video.id }
                                val inDisk2 = disk2Queue.any { it.id == video.id }
                                TrackRowItem(
                                    video = video,
                                    inDisk1 = inDisk1,
                                    inDisk2 = inDisk2,
                                    onToggleDisk1 = { onToggleDisk1(video) },
                                    onToggleDisk2 = { onToggleDisk2(video) },
                                    onPlayToPausedDeck = { onPlayToPausedDeck(video) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TrackRowItem(
    video: VideoItem,
    inDisk1: Boolean,
    inDisk2: Boolean,
    onToggleDisk1: () -> Unit,
    onToggleDisk2: () -> Unit,
    onPlayToPausedDeck: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onPlayToPausedDeck),
                contentAlignment = Alignment.Center
            ) {
                if (video.thumbnailUrl.isNotEmpty()) {
                    AsyncImage(
                        model = video.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .background(Color.Black.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Play",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = video.uploaderName.ifEmpty { "Unknown Artist" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onToggleDisk1,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (inDisk1) Color(0xFF00E676).copy(alpha = 0.25f) else Color(0xFF00E676),
                        contentColor = if (inDisk1) MaterialTheme.colorScheme.onSurfaceVariant else Color.Black
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(28.dp),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (inDisk1) "✓ D1" else "+ D1",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = onToggleDisk2,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (inDisk2) Color(0xFF2979FF).copy(alpha = 0.25f) else Color(0xFF2979FF),
                        contentColor = if (inDisk2) MaterialTheme.colorScheme.onSurfaceVariant else Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(28.dp),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (inDisk2) "✓ D2" else "+ D2",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun MainTrackPickerCard(
    searchQuery: String,
    searchResults: List<VideoItem>,
    isLoading: Boolean,
    isLoadingMore: Boolean = false,
    hasMore: Boolean = false,
    disk1Queue: List<VideoItem>,
    disk2Queue: List<VideoItem>,
    onQueryChange: (String) -> Unit,
    onLoadMore: () -> Unit = {},
    onToggleDisk1: (VideoItem) -> Unit,
    onToggleDisk2: (VideoItem) -> Unit,
    onPlayToPausedDeck: (VideoItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "🎵 Main Track Playlist / Search",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onQueryChange,
                placeholder = { Text("Search songs for DJ mix...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (searchResults.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No tracks found. Search songs above!",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
            } else {
                Box(modifier = Modifier.weight(1f)) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(searchResults, key = { index, video -> "${video.id}_$index" }) { _, video ->
                            val inDisk1 = disk1Queue.any { it.id == video.id }
                            val inDisk2 = disk2Queue.any { it.id == video.id }

                            TrackRowItem(
                                video = video,
                                inDisk1 = inDisk1,
                                inDisk2 = inDisk2,
                                onToggleDisk1 = { onToggleDisk1(video) },
                                onToggleDisk2 = { onToggleDisk2(video) },
                                onPlayToPausedDeck = { onPlayToPausedDeck(video) }
                            )
                        }

                        if (isLoadingMore) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.5.dp
                                    )
                                }
                            }
                        }
                    }

                    InfiniteScrollEffect(
                        listState = listState,
                        buffer = 5,
                        enabled = !isLoading && !isLoadingMore && hasMore,
                        onLoadMore = onLoadMore
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DeckQueueCard(
    deckNumber: Int,
    queue: List<VideoItem>,
    currentIndex: Int,
    isTrackDownloading: (String) -> Boolean = { false },
    onPlayTrack: (Int) -> Unit,
    onLongClickTrack: (Int) -> Unit,
    onClearQueue: () -> Unit = {},
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "BlinkTransition")
    val blinkAlpha by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 0.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 450, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "BlinkAlpha"
    )

    var lastTapTime by remember { mutableStateOf(0L) }
    var tapCount by remember { mutableStateOf(0) }

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        ),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, accentColor.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Deck $deckNumber Queue",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    modifier = Modifier.pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                val now = System.currentTimeMillis()
                                if (now - lastTapTime < 500) {
                                    tapCount++
                                    if (tapCount >= 3) {
                                        tapCount = 0
                                        onClearQueue()
                                    }
                                } else {
                                    tapCount = 1
                                }
                                lastTapTime = now
                            }
                        )
                    }
                )
                Surface(
                    color = accentColor.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "${queue.size} Tracks",
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                }
            }

            if (queue.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Queue Empty\nAdd from Main Playlist",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(queue) { index, video ->
                        val isCurrent = index == currentIndex
                        val isDownloading = isTrackDownloading(video.id)
                        val currentAlpha = if (isDownloading) blinkAlpha else 1.0f
                        val playingLightColor = if (accentColor == Color(0xFF00E676)) Color(0xFF69F0AE) else Color(0xFF82B1FF)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isCurrent) accentColor.copy(alpha = 0.28f)
                                    else MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
                                )
                                .combinedClickable(
                                    onClick = { onPlayTrack(index) },
                                    onLongClick = { onLongClickTrack(index) }
                                )
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${index + 1}.",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isCurrent || isDownloading) FontWeight.ExtraBold else FontWeight.Bold,
                                color = Color(0xFFFFD600).copy(alpha = currentAlpha)
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = video.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (isCurrent) playingLightColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                                )
                                if (!video.uploaderName.isNullOrBlank()) {
                                    Text(
                                        text = video.uploaderName,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 9.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainTrackPickerBottomSheet(
    searchQuery: String,
    searchResults: List<VideoItem>,
    isLoading: Boolean,
    disk1Queue: List<VideoItem>,
    disk2Queue: List<VideoItem>,
    onQueryChange: (String) -> Unit,
    onToggleDisk1: (VideoItem) -> Unit,
    onToggleDisk2: (VideoItem) -> Unit,
    onPlayToPausedDeck: (VideoItem) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "🎵 Main Track Playlist / Search",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onQueryChange,
                placeholder = { Text("Search songs for DJ mix...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (searchResults.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No tracks found",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(searchResults) { _, video ->
                        val inDisk1 = disk1Queue.any { it.id == video.id }
                        val inDisk2 = disk2Queue.any { it.id == video.id }

                        TrackRowItem(
                            video = video,
                            inDisk1 = inDisk1,
                            inDisk2 = inDisk2,
                            onToggleDisk1 = { onToggleDisk1(video) },
                            onToggleDisk2 = { onToggleDisk2(video) },
                            onPlayToPausedDeck = { onPlayToPausedDeck(video) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackOptionsMenuBottomSheet(
    deckNumber: Int,
    index: Int,
    queueSize: Int,
    video: VideoItem,
    onPlay: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onSendToOtherDeck: () -> Unit,
    onDelete: () -> Unit,
    onDownloadAudio: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val otherDeckNumber = if (deckNumber == 1) 2 else 1
    val targetColor = if (deckNumber == 1) Color(0xFF2979FF) else Color(0xFF00E676)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Track Header Preview
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Deck $deckNumber Queue • Track #${index + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            // Option 1: Play Track
            ListItem(
                headlineContent = { Text("Play Track Now", fontWeight = FontWeight.Bold) },
                leadingContent = {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        onPlay()
                        onDismiss()
                    }
            )

            // Option 2: Move Up
            if (index > 0) {
                ListItem(
                    headlineContent = { Text("Move Up in Queue", fontWeight = FontWeight.Bold) },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Default.ArrowDropUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            onMoveUp()
                            onDismiss()
                        }
                )
            }

            // Option 3: Move Down
            if (index < queueSize - 1) {
                ListItem(
                    headlineContent = { Text("Move Down in Queue", fontWeight = FontWeight.Bold) },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            onMoveDown()
                            onDismiss()
                        }
                )
            }

            // Option 4: Send to Deck X
            ListItem(
                headlineContent = {
                    Text(
                        "Send to Deck $otherDeckNumber Queue",
                        fontWeight = FontWeight.Bold,
                        color = targetColor
                    )
                },
                leadingContent = {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = null,
                        tint = targetColor
                    )
                },
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        onSendToOtherDeck()
                        onDismiss()
                    }
            )

            // Option 5: Save 128kbps M4A Audio (With Photo)
            if (!video.id.startsWith("local_")) {
                ListItem(
                    headlineContent = { Text("Save 128kbps M4A Audio (With Photo)", fontWeight = FontWeight.Bold) },
                    supportingContent = { Text("Download M4A track with cover photo to Music/YouTubePro") },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            onDownloadAudio()
                            onDismiss()
                        }
                )
            }

            // Option 5: Delete / Remove
            ListItem(
                headlineContent = {
                    Text(
                        "Delete from Deck $deckNumber Queue",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                },
                leadingContent = {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                },
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        onDelete()
                        onDismiss()
                    }
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

// Helper extension modifier for scale
private fun Modifier.scale(scale: Float): Modifier = this.then(
    Modifier.graphicsLayer(scaleX = scale, scaleY = scale)
)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
