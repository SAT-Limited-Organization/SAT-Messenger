package com.example.ui.screens.manual

import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.os.Build
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.media.TutorialChapter
import com.example.media.VideoTutorialCatalog
import com.example.media.VideoTutorialItem
import com.example.ui.theme.SatElectricBlue
import com.example.ui.theme.SatNavyDark
import com.example.ui.theme.SatOnlineGreen
import com.example.ui.theme.SatTeal
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoTutorialsScreen(
    onBack: () -> Unit,
    onOpenManual: (() -> Unit)? = null,
    initialTutorialId: String? = null,
    modifier: Modifier = Modifier
) {
    var selectedTutorial by remember(initialTutorialId) {
        mutableStateOf(
            VideoTutorialCatalog.tutorials.firstOrNull { it.id == initialTutorialId }
                ?: VideoTutorialCatalog.tutorials.first()
        )
    }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var isFullscreen by remember { mutableStateOf(false) }

    // Playback state synced with VideoView
    var isPlaying by remember { mutableStateOf(true) }
    var isPrepared by remember { mutableStateOf(false) }
    var hasPlaybackError by remember { mutableStateOf(false) }
    var currentPosMs by remember { mutableIntStateOf(0) }
    var totalDurationMs by remember(selectedTutorial) {
        mutableIntStateOf(selectedTutorial.durationSeconds * 1000)
    }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var activeChapterIdx by remember(selectedTutorial) { mutableIntStateOf(0) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }

    BackHandler {
        if (isFullscreen) {
            isFullscreen = false
        } else {
            onBack()
        }
    }

    val filteredTutorials = remember(searchQuery, selectedCategory) {
        VideoTutorialCatalog.filter(searchQuery, selectedCategory)
    }

    // Update active chapter index based on playback progress
    LaunchedEffect(currentPosMs, selectedTutorial) {
        val sec = currentPosMs / 1000
        val idx = selectedTutorial.chapters.indexOfLast { sec >= it.timestampSeconds }.coerceAtLeast(0)
        activeChapterIdx = idx
    }

    // Poll VideoView current position while playing
    LaunchedEffect(videoViewRef, isPlaying, isPrepared, selectedTutorial) {
        while (true) {
            val vv = videoViewRef
            if (vv != null && isPrepared && !hasPlaybackError) {
                try {
                    if (vv.isPlaying) {
                        currentPosMs = vv.currentPosition.coerceAtLeast(0)
                        if (vv.duration > 0) {
                            totalDurationMs = vv.duration
                        }
                    }
                } catch (_: Exception) {
                }
            }
            delay(200)
        }
    }

    // Clean release on dispose
    DisposableEffect(Unit) {
        onDispose {
            try {
                videoViewRef?.stopPlayback()
            } catch (_: Exception) {
            }
            mediaPlayerRef = null
            videoViewRef = null
        }
    }

    val seekToSeconds: (Int) -> Unit = { seconds ->
        val targetMs = (seconds * 1000).coerceIn(0, totalDurationMs.coerceAtLeast(1000))
        currentPosMs = targetMs
        try {
            videoViewRef?.let { vv ->
                if (isPrepared && !hasPlaybackError) {
                    vv.seekTo(targetMs)
                    if (!vv.isPlaying) {
                        vv.start()
                        isPlaying = true
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    val togglePlayPause: () -> Unit = {
        val vv = videoViewRef
        if (vv != null && isPrepared && !hasPlaybackError) {
            try {
                if (vv.isPlaying) {
                    vv.pause()
                    isPlaying = false
                } else {
                    vv.start()
                    isPlaying = true
                }
            } catch (_: Exception) {
                isPlaying = !isPlaying
            }
        } else {
            isPlaying = !isPlaying
        }
    }

    val replayTutorial: () -> Unit = {
        currentPosMs = 0
        activeChapterIdx = 0
        isPlaying = true
        try {
            videoViewRef?.let { vv ->
                if (isPrepared && !hasPlaybackError) {
                    vv.seekTo(0)
                    vv.start()
                }
            }
        } catch (_: Exception) {
        }
    }

    val cycleSpeed: () -> Unit = {
        val nextSpeed = when {
            playbackSpeed < 1.15f -> 1.25f
            playbackSpeed < 1.4f -> 1.5f
            else -> 1.0f
        }
        playbackSpeed = nextSpeed
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                mediaPlayerRef?.let { mp ->
                    mp.playbackParams = PlaybackParams().setSpeed(nextSpeed)
                }
            } catch (_: Exception) {
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("tutorials_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(SatElectricBlue, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.OndemandVideo,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.video_tutorials_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${VideoTutorialCatalog.tutorials.size} Offline Walkthroughs",
                                style = MaterialTheme.typography.labelSmall,
                                color = SatTeal
                            )
                        }
                    }
                },
                actions = {
                    if (onOpenManual != null) {
                        TextButton(
                            onClick = onOpenManual,
                            modifier = Modifier.testTag("tutorials_open_manual_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                contentDescription = "Open Manual",
                                tint = SatTeal,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Manual", color = SatTeal, fontWeight = FontWeight.SemiBold)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        modifier = modifier
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            val isWideScreen = maxWidth >= 840.dp

            if (isWideScreen) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 1120.dp)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1.2f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        item {
                            TutorialPlayerCard(
                                tutorial = selectedTutorial,
                                activeChapterIdx = activeChapterIdx,
                                isPlaying = isPlaying,
                                isPrepared = isPrepared,
                                hasPlaybackError = hasPlaybackError,
                                currentPosMs = currentPosMs,
                                totalDurationMs = totalDurationMs,
                                playbackSpeed = playbackSpeed,
                                onTogglePlayPause = togglePlayPause,
                                onReplay = replayTutorial,
                                onSeekSeconds = seekToSeconds,
                                onCycleSpeed = cycleSpeed,
                                onToggleFullscreen = { isFullscreen = true },
                                onVideoReady = { vv, mp ->
                                    videoViewRef = vv
                                    mediaPlayerRef = mp
                                    isPrepared = true
                                    hasPlaybackError = false
                                    if (vv.duration > 0) totalDurationMs = vv.duration
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                        try {
                                            mp.playbackParams = PlaybackParams().setSpeed(playbackSpeed)
                                        } catch (_: Exception) {
                                        }
                                    }
                                    if (isPlaying) vv.start()
                                },
                                onVideoCompleted = {
                                    isPlaying = false
                                    currentPosMs = totalDurationMs
                                },
                                onVideoError = {
                                    hasPlaybackError = true
                                    isPrepared = false
                                    isPlaying = false
                                }
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("tutorials_playlist"),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            TutorialSearchAndFilterHeader(
                                searchQuery = searchQuery,
                                onSearchQueryChange = { searchQuery = it },
                                selectedCategory = selectedCategory,
                                onCategorySelect = { selectedCategory = it }
                            )
                        }
                        if (filteredTutorials.isEmpty()) {
                            item {
                                TutorialEmptyFilterCard(
                                    query = searchQuery,
                                    onReset = {
                                        searchQuery = ""
                                        selectedCategory = "All"
                                    }
                                )
                            }
                        } else {
                            items(filteredTutorials, key = { it.id }) { item ->
                                TutorialPlaylistCard(
                                    item = item,
                                    selected = item.id == selectedTutorial.id,
                                    onClick = {
                                        if (selectedTutorial.id != item.id) {
                                            selectedTutorial = item
                                            currentPosMs = 0
                                            activeChapterIdx = 0
                                            isPrepared = false
                                            hasPlaybackError = false
                                            isPlaying = true
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                        .padding(horizontal = 16.dp)
                        .testTag("tutorials_playlist"),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "player_card") {
                        TutorialPlayerCard(
                            tutorial = selectedTutorial,
                            activeChapterIdx = activeChapterIdx,
                            isPlaying = isPlaying,
                            isPrepared = isPrepared,
                            hasPlaybackError = hasPlaybackError,
                            currentPosMs = currentPosMs,
                            totalDurationMs = totalDurationMs,
                            playbackSpeed = playbackSpeed,
                            onTogglePlayPause = togglePlayPause,
                            onReplay = replayTutorial,
                            onSeekSeconds = seekToSeconds,
                            onCycleSpeed = cycleSpeed,
                            onToggleFullscreen = { isFullscreen = true },
                            onVideoReady = { vv, mp ->
                                videoViewRef = vv
                                mediaPlayerRef = mp
                                isPrepared = true
                                hasPlaybackError = false
                                if (vv.duration > 0) totalDurationMs = vv.duration
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                    try {
                                        mp.playbackParams = PlaybackParams().setSpeed(playbackSpeed)
                                    } catch (_: Exception) {
                                    }
                                }
                                if (isPlaying) vv.start()
                            },
                            onVideoCompleted = {
                                isPlaying = false
                                currentPosMs = totalDurationMs
                            },
                            onVideoError = {
                                hasPlaybackError = true
                                isPrepared = false
                                isPlaying = false
                            }
                        )
                    }

                    item(key = "search_filter") {
                        Spacer(modifier = Modifier.height(4.dp))
                        TutorialSearchAndFilterHeader(
                            searchQuery = searchQuery,
                            onSearchQueryChange = { searchQuery = it },
                            selectedCategory = selectedCategory,
                            onCategorySelect = { selectedCategory = it }
                        )
                    }

                    if (filteredTutorials.isEmpty()) {
                        item(key = "empty_tutorials") {
                            TutorialEmptyFilterCard(
                                query = searchQuery,
                                onReset = {
                                    searchQuery = ""
                                    selectedCategory = "All"
                                }
                            )
                        }
                    } else {
                        items(filteredTutorials, key = { it.id }) { item ->
                            TutorialPlaylistCard(
                                item = item,
                                selected = item.id == selectedTutorial.id,
                                onClick = {
                                    if (selectedTutorial.id != item.id) {
                                        selectedTutorial = item
                                        currentPosMs = 0
                                        activeChapterIdx = 0
                                        isPrepared = false
                                        hasPlaybackError = false
                                        isPlaying = true
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Fullscreen Tutorial Player Dialog
    if (isFullscreen) {
        Dialog(
            onDismissRequest = { isFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            val context = LocalContext.current
            val videoUri = remember(selectedTutorial.rawResId) {
                Uri.parse("android.resource://${context.packageName}/${selectedTutorial.rawResId}")
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("tutorial_fullscreen_dialog"),
                contentAlignment = Alignment.Center
            ) {
                if (!hasPlaybackError) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val controller = android.widget.MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                                setVideoURI(videoUri)
                                setOnPreparedListener { mp ->
                                    if (currentPosMs > 0) seekTo(currentPosMs)
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                        try {
                                            mp.playbackParams = PlaybackParams().setSpeed(playbackSpeed)
                                        } catch (_: Exception) {
                                        }
                                    }
                                    start()
                                }
                                setOnErrorListener { _, _, _ -> true }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    )
                } else {
                    TutorialStoryboardFallback(
                        tutorial = selectedTutorial,
                        chapter = selectedTutorial.chapters[activeChapterIdx]
                    )
                }

                IconButton(
                    onClick = { isFullscreen = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                        .testTag("tutorial_fullscreen_close")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Exit fullscreen",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun TutorialPlayerCard(
    tutorial: VideoTutorialItem,
    activeChapterIdx: Int,
    isPlaying: Boolean,
    isPrepared: Boolean,
    hasPlaybackError: Boolean,
    currentPosMs: Int,
    totalDurationMs: Int,
    playbackSpeed: Float,
    onTogglePlayPause: () -> Unit,
    onReplay: () -> Unit,
    onSeekSeconds: (Int) -> Unit,
    onCycleSpeed: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onVideoReady: (VideoView, MediaPlayer) -> Unit,
    onVideoCompleted: () -> Unit,
    onVideoError: () -> Unit
) {
    val context = LocalContext.current
    val videoUri = remember(tutorial.rawResId) {
        Uri.parse("android.resource://${context.packageName}/${tutorial.rawResId}")
    }
    val activeChapter = tutorial.chapters.getOrElse(activeChapterIdx) { tutorial.chapters.first() }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = SatNavyDark),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tutorial_player_card")
    ) {
        Column {
            // 16:9 Video Viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color(0xFF060B16)),
                contentAlignment = Alignment.Center
            ) {
                if (!hasPlaybackError) {
                    androidx.compose.runtime.key(tutorial.id) {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    setVideoURI(videoUri)
                                    setOnPreparedListener { mp ->
                                        onVideoReady(this, mp)
                                    }
                                    setOnCompletionListener {
                                        onVideoCompleted()
                                    }
                                    setOnErrorListener { _, _, _ ->
                                        onVideoError()
                                        true
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    TutorialStoryboardFallback(
                        tutorial = tutorial,
                        chapter = activeChapter
                    )
                }

                // Subtle top-right Fullscreen button
                IconButton(
                    onClick = onToggleFullscreen,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                        .testTag("tutorial_fullscreen_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Fullscreen,
                        contentDescription = "Fullscreen",
                        tint = Color.White
                    )
                }
            }

            // Playback Scrubber & Controls
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                val safeTotalMs = totalDurationMs.coerceAtLeast(1000)
                val progressFraction = (currentPosMs.toFloat() / safeTotalMs.toFloat()).coerceIn(0f, 1f)

                Slider(
                    value = progressFraction,
                    onValueChange = { fraction ->
                        val targetSec = ((fraction * safeTotalMs) / 1000f).toInt()
                        onSeekSeconds(targetSec)
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = SatTeal,
                        activeTrackColor = SatTeal,
                        inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .testTag("tutorial_seek_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onTogglePlayPause,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("tutorial_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pause tutorial" else "Play tutorial",
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = onReplay,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("tutorial_replay_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Replay,
                                contentDescription = "Replay tutorial",
                                tint = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${formatTutorialTime(currentPosMs / 1000)} / ${formatTutorialTime(safeTotalMs / 1000)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onCycleSpeed)
                            .testTag("tutorial_speed_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = "Playback speed",
                                tint = SatTeal,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (playbackSpeed == 1.0f) "1.0x" else "${playbackSpeed}x",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }

                HorizontalDivider(
                    color = Color.White.copy(alpha = 0.1f),
                    modifier = Modifier.padding(vertical = 8.dp)
                )

                // Active Tutorial Header & Active Chapter Details
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = SatTeal.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = tutorial.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = SatTeal,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = SatElectricBlue.copy(alpha = 0.28f)
                    ) {
                        Text(
                            text = tutorial.badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = tutorial.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.testTag("tutorial_active_title")
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = activeChapter.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.82f),
                    lineHeight = 18.sp
                )
                Spacer(modifier = Modifier.height(8.dp))

                // Interactive Chapter Jump Chips
                Text(
                    text = "Jump to Chapter:",
                    style = MaterialTheme.typography.labelSmall,
                    color = SatTeal,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tutorial.chapters.forEachIndexed { idx, chapter ->
                        val isActive = idx == activeChapterIdx
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isActive) SatElectricBlue else Color.White.copy(alpha = 0.1f),
                            border = if (isActive) BorderStroke(1.dp, SatTeal) else null,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSeekSeconds(chapter.timestampSeconds) }
                                .testTag("tutorial_chapter_$idx")
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                                Text(
                                    text = "${chapter.timeLabel} • ${chapter.stepTitle}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SatTeal.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = SatTeal,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = activeChapter.tip,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TutorialStoryboardFallback(
    tutorial: VideoTutorialItem,
    chapter: TutorialChapter
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF070F1E), Color(0xFF0D2240))
                )
            )
            .padding(16.dp)
            .testTag("tutorial_storyboard_preview")
    ) {
        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = SatElectricBlue
            ) {
                Text(
                    text = "${chapter.timeLabel} • ${chapter.stepTitle}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = tutorial.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = chapter.summary,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TutorialSearchAndFilterHeader(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedCategory: String,
    onCategorySelect: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "All Video Guides",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search tutorials (AI, themes, groups, calls)...") },
            leadingIcon = {
                Icon(imageVector = Icons.Default.Search, contentDescription = null)
            },
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SatElectricBlue),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tutorials_search_field")
        )
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(VideoTutorialCatalog.categories) { category ->
                FilterChip(
                    selected = selectedCategory == category,
                    onClick = { onCategorySelect(category) },
                    label = { Text(category) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SatElectricBlue,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.testTag(
                        "tutorial_category_${category.lowercase().replace(" ", "_").replace("&", "and")}"
                    )
                )
            }
        }
    }
}

@Composable
private fun TutorialPlaylistCard(
    item: VideoTutorialItem,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                SatElectricBlue.copy(alpha = 0.12f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            }
        ),
        border = if (selected) BorderStroke(1.5.dp, SatElectricBlue) else null,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("tutorial_card_${item.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        if (selected) SatElectricBlue else SatNavyDark,
                        RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Play ${item.title}",
                    tint = if (selected) Color.White else SatTeal,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = SatTeal,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "• ${item.durationLabel} • 4 steps",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (selected) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = SatOnlineGreen.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = "Playing",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = SatOnlineGreen,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TutorialEmptyFilterCard(
    query: String,
    onReset: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "No video tutorials match \"$query\"",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(onClick = onReset) {
                Text("Show All Tutorials")
            }
        }
    }
}

private fun formatTutorialTime(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "$mins:${secs.toString().padStart(2, '0')}"
}
