package com.weighttrainer.app.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Forward5
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay5
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.weighttrainer.app.data.ExerciseInfo
import com.weighttrainer.app.data.VideoItem
import com.weighttrainer.app.ui.theme.AccentAmber
import com.weighttrainer.app.ui.theme.AccentCyan
import com.weighttrainer.app.ui.theme.SurfaceCard
import com.weighttrainer.app.ui.theme.SurfaceCardElevated
import com.weighttrainer.app.ui.theme.SurfaceDark
import com.weighttrainer.app.ui.theme.TextPrimary
import com.weighttrainer.app.ui.theme.TextSecondary
import com.weighttrainer.app.ui.theme.YouTubeRed
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    video: VideoItem,
    onBack: () -> Unit,
    onSaveExerciseInfo: (
        newDisplayName: String,
        newExerciseName: String,
        targetMuscles: String,
        method: String,
        postureCorrections: String
    ) -> Unit,
    onDeleteVideo: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    var isFullscreen by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var interactionNonce by remember { mutableStateOf(0) }
    var isRepeatOne by remember { mutableStateOf(false) }

    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    var isPlaying by remember { mutableStateOf(true) }
    var playbackState by remember { mutableStateOf(Player.STATE_BUFFERING) }
    var currentPosition by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPosition by remember { mutableLongStateOf(0L) }

    var doubleTapFeedback by remember { mutableStateOf<String?>(null) }
    var doubleTapFeedbackNonce by remember { mutableStateOf(0) }

    val exoPlayer = remember(video.file.absolutePath) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(video.file)))
            prepare()
            playWhenReady = true
        }
    }

    // Keep player state synchronized
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                playbackState = state
                val dur = exoPlayer.duration
                if (dur > 0L) duration = dur
                if (state == Player.STATE_ENDED) {
                    showControls = true
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Pause when backgrounded
    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Restore orientation and system bars when exiting PlayerScreen
    DisposableEffect(activity) {
        onDispose {
            activity?.let { act ->
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                setSystemBarsVisible(act, visible = true)
            }
        }
    }

    // Toggle immersive system bars in fullscreen
    LaunchedEffect(isFullscreen, activity) {
        activity?.let { act ->
            setSystemBarsVisible(act, visible = !isFullscreen)
        }
    }

    // Sync repeat mode
    LaunchedEffect(isRepeatOne, exoPlayer) {
        exoPlayer.repeatMode = if (isRepeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    // Smooth seekbar position polling
    LaunchedEffect(exoPlayer) {
        while (true) {
            if (!isScrubbing) {
                currentPosition = exoPlayer.currentPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration
                if (dur > 0L) duration = dur
            }
            delay(150L)
        }
    }

    // Auto-hide YouTube overlay after 3.2s while playing
    LaunchedEffect(showControls, isPlaying, isScrubbing, interactionNonce) {
        if (showControls && isPlaying && !isScrubbing && playbackState != Player.STATE_ENDED) {
            delay(3200L)
            showControls = false
        }
    }

    // Clear double-tap badge
    LaunchedEffect(doubleTapFeedbackNonce) {
        if (doubleTapFeedback != null) {
            delay(700L)
            doubleTapFeedback = null
        }
    }

    val handleExitAction: () -> Unit = {
        if (isFullscreen) {
            isFullscreen = false
        } else {
            onBack()
        }
    }

    BackHandler(onBack = handleExitAction)

    // Force portrait <-> landscape toggle even when system rotation lock is ON
    val toggleOrientation: () -> Unit = {
        interactionNonce++
        activity?.let { act ->
            act.requestedOrientation = if (isLandscape) {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            } else {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        }
    }

    val seekRelative: (Long) -> Unit = { deltaMs ->
        val dur = duration.coerceAtLeast(exoPlayer.duration.coerceAtLeast(0L))
        val target = (exoPlayer.currentPosition + deltaMs).coerceIn(0L, dur.coerceAtLeast(0L))
        exoPlayer.seekTo(target)
        currentPosition = target
        interactionNonce++
        doubleTapFeedback = if (deltaMs < 0) "-5초" else "+5초"
        doubleTapFeedbackNonce++
    }

    val togglePlayPause: () -> Unit = {
        interactionNonce++
        if (playbackState == Player.STATE_ENDED) {
            exoPlayer.seekTo(0L)
            exoPlayer.playWhenReady = true
            exoPlayer.play()
        } else if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            exoPlayer.play()
        }
    }

    val openEditor: () -> Unit = {
        exoPlayer.pause()
        showEditDialog = true
    }

    val openDeleteConfirm: () -> Unit = {
        exoPlayer.pause()
        showDeleteDialog = true
    }

    val videoSurface: @Composable (Modifier) -> Unit = { containerModifier ->
        YouTubeVideoSurface(
            modifier = containerModifier,
            exoPlayer = exoPlayer,
            title = video.displayName,
            categoryName = video.bodyParts.joinToString(" · "),
            showControls = showControls,
            isPlaying = isPlaying,
            playbackState = playbackState,
            isFullscreen = isFullscreen,
            isLandscape = isLandscape,
            isRepeatOne = isRepeatOne,
            displayedPosition = if (isScrubbing) scrubPosition else currentPosition,
            duration = duration,
            doubleTapFeedback = doubleTapFeedback,
            onToggleControls = {
                showControls = !showControls
                interactionNonce++
            },
            onBackClick = handleExitAction,
            onToggleOrientation = toggleOrientation,
            onToggleRepeat = {
                isRepeatOne = !isRepeatOne
                interactionNonce++
            },
            onTogglePlayPause = togglePlayPause,
            onRewind5 = { seekRelative(-5_000L) },
            onForward5 = { seekRelative(5_000L) },
            onToggleFullscreen = {
                isFullscreen = !isFullscreen
                interactionNonce++
            },
            onScrubStart = { pos ->
                isScrubbing = true
                scrubPosition = pos
                showControls = true
                interactionNonce++
            },
            onScrubChange = { pos ->
                scrubPosition = pos
                interactionNonce++
            },
            onScrubEnd = { pos ->
                exoPlayer.seekTo(pos)
                currentPosition = pos
                isScrubbing = false
                interactionNonce++
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isFullscreen) Color.Black else SurfaceDark)
    ) {
        when {
            // 1. Fullscreen mode: Video only, no info panel
            isFullscreen -> {
                videoSurface(Modifier.fillMaxSize())
            }

            // 2. Landscape normal mode: Left = Info panel, Right = Video player
            isLandscape -> {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .systemBarsPadding()
                ) {
                    ExerciseInfoPanel(
                        info = video.exerciseInfo,
                        onEditClick = openEditor,
                        onDeleteClick = openDeleteConfirm,
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                    )
                    videoSurface(
                        Modifier
                            .weight(0.58f)
                            .fillMaxHeight()
                    )
                }
            }

            // 3. Portrait normal mode: Top = Video player, Bottom = Info panel
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .systemBarsPadding()
                ) {
                    videoSurface(
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.44f)
                    )
                    ExerciseInfoPanel(
                        info = video.exerciseInfo,
                        onEditClick = openEditor,
                        onDeleteClick = openDeleteConfirm,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }
    }

    if (showEditDialog) {
        EditExerciseInfoDialog(
            video = video,
            onDismiss = { showEditDialog = false },
            onSave = { newDisplayName, newExerciseName, muscles, method, posture ->
                showEditDialog = false
                if (newDisplayName.trim() != video.displayName) {
                    exoPlayer.stop()
                }
                onSaveExerciseInfo(newDisplayName, newExerciseName, muscles, method, posture)
            }
        )
    }

    if (showDeleteDialog) {
        DeleteVideoConfirmDialog(
            video = video,
            onDismiss = { showDeleteDialog = false },
            onConfirm = {
                showDeleteDialog = false
                exoPlayer.stop()
                onDeleteVideo()
            }
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun YouTubeVideoSurface(
    modifier: Modifier,
    exoPlayer: ExoPlayer,
    title: String,
    categoryName: String,
    showControls: Boolean,
    isPlaying: Boolean,
    playbackState: Int,
    isFullscreen: Boolean,
    isLandscape: Boolean,
    isRepeatOne: Boolean,
    displayedPosition: Long,
    duration: Long,
    doubleTapFeedback: String?,
    onToggleControls: () -> Unit,
    onBackClick: () -> Unit,
    onToggleOrientation: () -> Unit,
    onToggleRepeat: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onRewind5: () -> Unit,
    onForward5: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onScrubStart: (Long) -> Unit,
    onScrubChange: (Long) -> Unit,
    onScrubEnd: (Long) -> Unit
) {
    var boxWidthPx by remember { mutableStateOf(1) }
    val latestOnToggleControls by rememberUpdatedState(onToggleControls)
    val latestOnRewind5 by rememberUpdatedState(onRewind5)
    val latestOnForward5 by rememberUpdatedState(onForward5)

    Box(
        modifier = modifier
            .background(Color.Black)
            .onSizeChanged { boxWidthPx = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { latestOnToggleControls() },
                    onDoubleTap = { offset ->
                        val ratio = offset.x / boxWidthPx.toFloat()
                        when {
                            ratio < 0.35f -> latestOnRewind5()
                            ratio > 0.65f -> latestOnForward5()
                            else -> latestOnToggleControls()
                        }
                    }
                )
            }
    ) {
        // Underlying ExoPlayer surface
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    keepScreenOn = true
                    player = exoPlayer
                }
            },
            update = { view ->
                if (view.player != exoPlayer) {
                    view.player = exoPlayer
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Double-tap seek feedback pill
        AnimatedVisibility(
            visible = doubleTapFeedback != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text(
                    text = doubleTapFeedback.orEmpty(),
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // YouTube-style overlay controls
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
            ) {
                // Top gradient bar: Back + Title + Repeat + Rotation Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                            )
                        )
                        .then(if (isFullscreen) Modifier.statusBarsPadding() else Modifier)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = if (isFullscreen) "전체 화면 닫기" else "뒤로가기",
                            tint = Color.White
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = categoryName,
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }

                    // Repeat 1x toggle
                    IconButton(onClick = onToggleRepeat) {
                        Icon(
                            imageVector = if (isRepeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            contentDescription = if (isRepeatOne) "반복 재생 켜짐" else "반복 재생 꺼짐",
                            tint = if (isRepeatOne) YouTubeRed else Color.White.copy(alpha = 0.85f)
                        )
                    }

                    // Screen rotation toggle (works even when phone auto-rotation is locked)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.Black.copy(alpha = 0.55f))
                            .clickable(onClick = onToggleOrientation)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ScreenRotation,
                            contentDescription = "가로 세로 전환",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isLandscape) "세로" else "가로",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }

                // Center YouTube cluster: -5s | Play/Pause | +5s
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OverlayCircleButton(
                        sizeDp = 46,
                        onClick = onRewind5
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Replay5,
                            contentDescription = "5초 뒤로",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    OverlayCircleButton(
                        sizeDp = 62,
                        onClick = onTogglePlayPause
                    ) {
                        if (playbackState == Player.STATE_BUFFERING) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(30.dp)
                            )
                        } else {
                            val icon = when {
                                playbackState == Player.STATE_ENDED -> Icons.Rounded.Replay
                                isPlaying -> Icons.Rounded.Pause
                                else -> Icons.Rounded.PlayArrow
                            }
                            Icon(
                                imageVector = icon,
                                contentDescription = if (isPlaying) "일시정지" else "재생",
                                tint = Color.White,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }

                    OverlayCircleButton(
                        sizeDp = 46,
                        onClick = onForward5
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Forward5,
                            contentDescription = "5초 앞으로",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                // Bottom gradient bar: Time + Fullscreen icon + YouTube Red SeekBar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                            )
                        )
                        .padding(
                            start = 12.dp,
                            end = 12.dp,
                            top = 12.dp,
                            bottom = if (isFullscreen) 18.dp else 8.dp
                        )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${formatVideoTime(displayedPosition)} / ${formatVideoTime(duration)}",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )

                        IconButton(
                            onClick = onToggleFullscreen,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) {
                                    Icons.Rounded.FullscreenExit
                                } else {
                                    Icons.Rounded.Fullscreen
                                },
                                contentDescription = if (isFullscreen) "전체 화면 취소" else "전체 화면",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    YouTubeSeekBar(
                        positionMs = displayedPosition,
                        durationMs = duration,
                        onScrubStart = onScrubStart,
                        onScrubChange = onScrubChange,
                        onScrubEnd = onScrubEnd,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OverlayCircleButton(
    sizeDp: Int,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.52f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun YouTubeSeekBar(
    positionMs: Long,
    durationMs: Long,
    onScrubStart: (Long) -> Unit,
    onScrubChange: (Long) -> Unit,
    onScrubEnd: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var dragging by remember { mutableStateOf(false) }
    var barWidthPx by remember { mutableStateOf(1f) }
    var latestDragPos by remember { mutableLongStateOf(positionMs) }

    val safeDuration = durationMs.coerceAtLeast(1L)
    val latestDuration by rememberUpdatedState(safeDuration)
    val latestStart by rememberUpdatedState(onScrubStart)
    val latestChange by rememberUpdatedState(onScrubChange)
    val latestEnd by rememberUpdatedState(onScrubEnd)

    fun xToMs(x: Float): Long {
        val fraction = (x / barWidthPx).coerceIn(0f, 1f)
        return (fraction * latestDuration).toLong()
    }

    val fraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    Canvas(
        modifier = modifier
            .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val target = xToMs(offset.x)
                    latestStart(target)
                    latestEnd(target)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        latestDragPos = xToMs(offset.x)
                        latestStart(latestDragPos)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        latestDragPos = xToMs(change.position.x)
                        latestChange(latestDragPos)
                    },
                    onDragEnd = {
                        dragging = false
                        latestEnd(latestDragPos)
                    },
                    onDragCancel = {
                        dragging = false
                        latestEnd(latestDragPos)
                    }
                )
            }
    ) {
        val trackHeight = if (dragging) 5.dp.toPx() else 3.5.dp.toPx()
        val centerY = size.height / 2f
        val thumbRadius = if (dragging) 8.dp.toPx() else 6.dp.toPx()
        val activeWidth = (size.width * fraction).coerceIn(0f, size.width)

        // Inactive track
        drawRoundRect(
            color = Color.White.copy(alpha = 0.34f),
            topLeft = Offset(0f, centerY - trackHeight / 2f),
            size = Size(size.width, trackHeight),
            cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
        )

        // Active YouTube red track
        if (activeWidth > 0f) {
            drawRoundRect(
                color = YouTubeRed,
                topLeft = Offset(0f, centerY - trackHeight / 2f),
                size = Size(activeWidth, trackHeight),
                cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
            )
        }

        // Thumb dot
        drawCircle(
            color = YouTubeRed,
            radius = thumbRadius,
            center = Offset(activeWidth, centerY)
        )
    }
}

@Composable
private fun ExerciseInfoPanel(
    info: ExerciseInfo?,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(SurfaceDark)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Action Bar: Edit CSV Info + Delete Video
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "운동 정보",
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary,
                fontWeight = FontWeight.SemiBold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(SurfaceCardElevated)
                        .clickable(onClick = onEditClick)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "운동 정보 수정",
                        tint = AccentCyan,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "수정",
                        color = TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(SurfaceCardElevated)
                        .clickable(onClick = onDeleteClick)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "영상 삭제",
                        tint = YouTubeRed,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "삭제",
                        color = YouTubeRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        if (info == null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "연결된 운동 정보가 없습니다",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "우측 상단 '수정' 버튼을 눌러 운동 부위, 운동 방법, 자세 수정 내용을 직접 입력해 CSV에 저장할 수 있습니다.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        lineHeight = 20.sp
                    )
                }
            }
            return
        }

        // Strictly display ONLY the 3 requested fields:
        // 1. 운동 부위, 2. 운동 방법, 3. 자세 수정 내용
        InfoSectionCard(
            title = "운동 부위",
            content = info.targetMuscles.ifBlank { "정보 없음" },
            icon = Icons.Rounded.FitnessCenter,
            accentColor = YouTubeRed
        )

        InfoSectionCard(
            title = "운동 방법",
            content = info.method.ifBlank { "정보 없음" },
            icon = Icons.AutoMirrored.Rounded.MenuBook,
            accentColor = AccentCyan
        )

        InfoSectionCard(
            title = "자세 수정 및 주의할 점",
            content = info.postureCorrections.ifBlank { "정보 없음" },
            icon = Icons.Rounded.WarningAmber,
            accentColor = AccentAmber
        )

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun InfoSectionCard(
    title: String,
    content: String,
    icon: ImageVector,
    accentColor: Color
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = accentColor,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = content,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                lineHeight = 22.sp
            )
        }
    }
}

@Composable
private fun EditExerciseInfoDialog(
    video: VideoItem,
    onDismiss: () -> Unit,
    onSave: (
        newDisplayName: String,
        newExerciseName: String,
        targetMuscles: String,
        method: String,
        postureCorrections: String
    ) -> Unit
) {
    val ext = video.file.extension
    var videoNameText by remember(video.file.absolutePath) { mutableStateOf(video.displayName) }
    var exerciseNameText by remember(video.file.absolutePath, video.normalizedExerciseName) {
        mutableStateOf(video.normalizedExerciseName)
    }
    var musclesText by remember(video.exerciseInfo) {
        mutableStateOf(video.exerciseInfo?.targetMuscles.orEmpty())
    }
    var methodText by remember(video.exerciseInfo) {
        mutableStateOf(video.exerciseInfo?.method.orEmpty())
    }
    var postureText by remember(video.exerciseInfo) {
        mutableStateOf(video.exerciseInfo?.postureCorrections.orEmpty())
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = AccentCyan,
        unfocusedBorderColor = Color(0xFF3A3A48),
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedLabelColor = AccentCyan,
        unfocusedLabelColor = TextSecondary,
        cursorColor = YouTubeRed
    )

    val canSave = videoNameText.trim().isNotEmpty()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = SurfaceDark,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.88f)
                .imePadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceCard)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "영상 / 운동 정보 수정",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = video.file.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "닫기",
                            tint = TextSecondary
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    OutlinedTextField(
                        value = videoNameText,
                        onValueChange = { videoNameText = it },
                        label = { Text("영상 이름") },
                        suffix = if (ext.isNotEmpty()) {
                            { Text(".$ext", color = TextSecondary) }
                        } else null,
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = exerciseNameText,
                        onValueChange = { exerciseNameText = it },
                        label = { Text("운동명 (운동별 분류)") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = musclesText,
                        onValueChange = { musclesText = it },
                        label = { Text("운동 부위") },
                        colors = fieldColors,
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = methodText,
                        onValueChange = { methodText = it },
                        label = { Text("운동 방법") },
                        colors = fieldColors,
                        minLines = 4,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = postureText,
                        onValueChange = { postureText = it },
                        label = { Text("자세 수정 및 주의할 점") },
                        colors = fieldColors,
                        minLines = 4,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceCard)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(text = "취소", color = TextSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        enabled = canSave,
                        onClick = {
                            onSave(
                                videoNameText.trim(),
                                exerciseNameText.trim(),
                                musclesText,
                                methodText,
                                postureText
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = YouTubeRed,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(text = "저장", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

private fun setSystemBarsVisible(activity: Activity, visible: Boolean) {
    val window = activity.window ?: return
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    controller.systemBarsBehavior =
        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    if (visible) {
        controller.show(WindowInsetsCompat.Type.systemBars())
    } else {
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
