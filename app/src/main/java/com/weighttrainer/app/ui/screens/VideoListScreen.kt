package com.weighttrainer.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.weighttrainer.app.data.VideoItem
import com.weighttrainer.app.data.VideoThumbMeta
import com.weighttrainer.app.data.VideoThumbnailCache
import com.weighttrainer.app.ui.theme.AccentAmber
import com.weighttrainer.app.ui.theme.AccentCyan
import com.weighttrainer.app.ui.theme.SurfaceCard
import com.weighttrainer.app.ui.theme.SurfaceCardElevated
import com.weighttrainer.app.ui.theme.SurfaceDark
import com.weighttrainer.app.ui.theme.TextPrimary
import com.weighttrainer.app.ui.theme.TextSecondary
import com.weighttrainer.app.ui.theme.YouTubeRed

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoListScreen(
    title: String,
    videos: List<VideoItem>,
    showBodyPartBadge: Boolean,
    initialScroll: Pair<Int, Int>,
    onSaveScroll: (Int, Int) -> Unit,
    onBack: () -> Unit,
    onSelectVideo: (VideoItem) -> Unit,
    onEditVideoNameAndExercise: (video: VideoItem, newDisplayName: String, newExerciseName: String) -> Unit,
    onDeleteVideo: (VideoItem) -> Unit
) {
    val maxIdx = (videos.size - 1).coerceAtLeast(0)
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialScroll.first.coerceIn(0, maxIdx),
        initialFirstVisibleItemScrollOffset = initialScroll.second.coerceAtLeast(0)
    )

    var pendingEditVideo by remember { mutableStateOf<VideoItem?>(null) }
    var pendingDeleteVideo by remember { mutableStateOf<VideoItem?>(null) }
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(listState) {
        snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }.collect { (idx, offset) ->
            onSaveScroll(idx, offset)
        }
    }

    DisposableEffect(listState) {
        onDispose {
            onSaveScroll(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
    }

    Scaffold(
        containerColor = SurfaceDark,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SurfaceDark,
                    titleContentColor = TextPrimary
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "뒤로가기",
                            tint = TextPrimary
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${videos.size}개 영상 · 길게 눌러 이름/운동명 수정",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(videos, key = { it.file.absolutePath }) { video ->
                VideoRowItem(
                    video = video,
                    showBodyPartBadge = showBodyPartBadge,
                    onClick = { onSelectVideo(video) },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        pendingEditVideo = video
                    },
                    onRequestEdit = { pendingEditVideo = video },
                    onRequestDelete = { pendingDeleteVideo = video }
                )
            }
        }
    }

    pendingEditVideo?.let { target ->
        EditVideoNameAndExerciseDialog(
            video = target,
            onDismiss = { pendingEditVideo = null },
            onSave = { newDisplayName, newExerciseName ->
                pendingEditVideo = null
                onEditVideoNameAndExercise(target, newDisplayName, newExerciseName)
            }
        )
    }

    pendingDeleteVideo?.let { target ->
        DeleteVideoConfirmDialog(
            video = target,
            onDismiss = { pendingDeleteVideo = null },
            onConfirm = {
                pendingDeleteVideo = null
                onDeleteVideo(target)
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VideoRowItem(
    video: VideoItem,
    showBodyPartBadge: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRequestEdit: () -> Unit,
    onRequestDelete: () -> Unit
) {
    var thumbMeta by remember(video.file.absolutePath) {
        mutableStateOf<VideoThumbMeta?>(VideoThumbnailCache.getCached(video.file))
    }
    var menuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(video.file.absolutePath) {
        if (thumbMeta == null) {
            thumbMeta = VideoThumbnailCache.load(video.file)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCard)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // YouTube-style thumbnail with duration badge
        Box(
            modifier = Modifier
                .width(126.dp)
                .height(76.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(SurfaceCardElevated),
            contentAlignment = Alignment.Center
        ) {
            val bitmap = thumbMeta?.bitmap
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = video.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(32.dp)
                )
            }

            val dur = thumbMeta?.durationMs ?: 0L
            if (dur > 0L) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.78f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = formatVideoTime(dur),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            val subtitle = video.exerciseInfo?.exerciseName?.takeIf { it.isNotBlank() }
                ?: video.normalizedExerciseName
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 17.sp
                )
            }

            val showPartTag = showBodyPartBadge || video.bodyParts.size > 1
            if (showPartTag || video.exerciseInfo != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showPartTag) {
                        Text(
                            text = video.bodyParts.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentAmber,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (video.exerciseInfo != null) {
                        Text(
                            text = "자세 가이드 포함",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentCyan,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "영상 메뉴",
                    tint = TextSecondary
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = SurfaceCardElevated
            ) {
                DropdownMenuItem(
                    text = { Text("이름 / 운동명 수정", color = TextPrimary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = AccentCyan
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onRequestEdit()
                    }
                )
                DropdownMenuItem(
                    text = { Text("영상 삭제", color = YouTubeRed) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = YouTubeRed
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onRequestDelete()
                    }
                )
            }
        }
    }
}

@Composable
private fun EditVideoNameAndExerciseDialog(
    video: VideoItem,
    onDismiss: () -> Unit,
    onSave: (newDisplayName: String, newExerciseName: String) -> Unit
) {
    val ext = video.file.extension
    var videoNameText by remember(video.file.absolutePath) { mutableStateOf(video.displayName) }
    var exerciseNameText by remember(video.file.absolutePath, video.normalizedExerciseName) {
        mutableStateOf(video.normalizedExerciseName)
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

    val canSave = videoNameText.trim().isNotEmpty() && exerciseNameText.trim().isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCardElevated,
        title = {
            Text(
                text = "영상 이름 / 운동명 수정",
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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

                Text(
                    text = "실제 영상 파일명과 CSV의 파일명·운동이름·운동별 분류가 함께 업데이트됩니다.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    lineHeight = 17.sp
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "취소", color = TextSecondary)
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = { onSave(videoNameText.trim(), exerciseNameText.trim()) }
            ) {
                Text(
                    text = "저장",
                    color = if (canSave) YouTubeRed else TextSecondary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}

@Composable
fun DeleteVideoConfirmDialog(
    video: VideoItem,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCardElevated,
        title = {
            Text(
                text = "영상 삭제",
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = "'${video.file.name}' 영상 파일과 CSV의 관련 운동 정보를 함께 삭제하시겠습니까?\n삭제된 파일은 복구할 수 없습니다.",
                color = TextSecondary,
                lineHeight = 20.sp
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "취소", color = TextSecondary)
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = "삭제", color = YouTubeRed, fontWeight = FontWeight.Bold)
            }
        }
    )
}

fun formatVideoTime(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
