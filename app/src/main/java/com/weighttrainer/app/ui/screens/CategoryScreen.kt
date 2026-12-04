package com.weighttrainer.app.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.weighttrainer.app.data.BodyPartCategory
import com.weighttrainer.app.data.BrowseMode
import com.weighttrainer.app.data.DirectoryEntry
import com.weighttrainer.app.data.ExerciseGroup
import com.weighttrainer.app.data.LibrarySnapshot
import com.weighttrainer.app.ui.theme.AccentAmber
import com.weighttrainer.app.ui.theme.AccentCyan
import com.weighttrainer.app.ui.theme.AccentGreen
import com.weighttrainer.app.ui.theme.SurfaceCard
import com.weighttrainer.app.ui.theme.SurfaceCardElevated
import com.weighttrainer.app.ui.theme.SurfaceDark
import com.weighttrainer.app.ui.theme.TextPrimary
import com.weighttrainer.app.ui.theme.TextSecondary
import com.weighttrainer.app.ui.theme.YouTubeRed
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryScreen(
    snapshot: LibrarySnapshot?,
    isLoading: Boolean,
    browseMode: BrowseMode,
    currentRootDir: File,
    storageRootDir: File,
    dcimDir: File,
    getInitialScroll: (BrowseMode) -> Pair<Int, Int>,
    onSaveScroll: (BrowseMode, Int, Int) -> Unit,
    onSelectBrowseMode: (BrowseMode) -> Unit,
    onListChildDirs: (File) -> List<DirectoryEntry>,
    onInspectDir: (File) -> DirectoryEntry,
    onSelectCategory: (BodyPartCategory) -> Unit,
    onSelectExerciseGroup: (ExerciseGroup) -> Unit,
    onRefresh: () -> Unit,
    onSelectRootFolder: (File) -> Unit
) {
    var showFolderBrowser by remember { mutableStateOf(false) }
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Scaffold(
        containerColor = SurfaceDark,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SurfaceDark,
                    titleContentColor = TextPrimary
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(YouTubeRed),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FitnessCenter,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "PT 운동 영상",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "새로고침",
                            tint = TextPrimary
                        )
                    }
                    IconButton(onClick = { showFolderBrowser = true }) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = "폴더 탐색 및 변경",
                            tint = TextPrimary
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (snapshot != null) {
                StatusBanner(
                    snapshot = snapshot,
                    onClickFolder = { showFolderBrowser = true }
                )
            }

            // Segmented view mode selector: 운동 부위별 vs 운동별
            BrowseModeSelector(
                selectedMode = browseMode,
                bodyPartCount = snapshot?.categories?.size ?: 0,
                exerciseCount = snapshot?.exerciseGroups?.size ?: 0,
                onSelectMode = onSelectBrowseMode
            )

            when {
                isLoading && snapshot == null -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = YouTubeRed)
                    }
                }

                snapshot == null || !snapshot.rootExists -> {
                    EmptyStateView(
                        title = "PT 영상 폴더를 찾을 수 없습니다",
                        description = "현재 경로: ${snapshot?.rootDir?.absolutePath ?: currentRootDir.absolutePath}\n\n아래 버튼으로 폰 안의 PT 영상 폴더를 직접 탐색해 지정해 주세요.",
                        onBrowseFolder = { showFolderBrowser = true },
                        onRetry = onRefresh
                    )
                }

                snapshot.categories.isEmpty() -> {
                    EmptyStateView(
                        title = "재생할 영상이 없습니다",
                        description = "선택된 폴더(${snapshot.rootDir.name}) 안에 영상 파일이 없습니다.\n다른 폴더를 선택하거나 새로고침해 주세요.",
                        onBrowseFolder = { showFolderBrowser = true },
                        onRetry = onRefresh
                    )
                }

                else -> {
                    key(browseMode) {
                        val itemCount = when (browseMode) {
                            BrowseMode.BY_BODY_PART -> snapshot.categories.size
                            BrowseMode.BY_EXERCISE -> snapshot.exerciseGroups.size
                        }
                        val initialScroll = remember(browseMode) { getInitialScroll(browseMode) }
                        val maxIdx = (itemCount - 1).coerceAtLeast(0)
                        val gridState = rememberLazyGridState(
                            initialFirstVisibleItemIndex = initialScroll.first.coerceIn(0, maxIdx),
                            initialFirstVisibleItemScrollOffset = initialScroll.second.coerceAtLeast(0)
                        )

                        LaunchedEffect(gridState, browseMode) {
                            snapshotFlow {
                                gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset
                            }.collect { (idx, offset) ->
                                onSaveScroll(browseMode, idx, offset)
                            }
                        }

                        DisposableEffect(gridState, browseMode) {
                            onDispose {
                                onSaveScroll(
                                    browseMode,
                                    gridState.firstVisibleItemIndex,
                                    gridState.firstVisibleItemScrollOffset
                                )
                            }
                        }

                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(if (isLandscape) 3 else 2),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = 16.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            when (browseMode) {
                                BrowseMode.BY_BODY_PART -> {
                                    items(snapshot.categories, key = { "part:${it.name}" }) { category ->
                                        CategoryCard(
                                            category = category,
                                            onClick = { onSelectCategory(category) }
                                        )
                                    }
                                }

                                BrowseMode.BY_EXERCISE -> {
                                    items(snapshot.exerciseGroups, key = { "ex:${it.name}" }) { group ->
                                        ExerciseGroupCard(
                                            group = group,
                                            onClick = { onSelectExerciseGroup(group) }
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

    if (showFolderBrowser) {
        FolderBrowserDialog(
            initialDir = currentRootDir,
            storageRootDir = storageRootDir,
            dcimDir = dcimDir,
            onListChildren = onListChildDirs,
            onInspectDir = onInspectDir,
            onDismiss = { showFolderBrowser = false },
            onSelectFolder = { selected ->
                showFolderBrowser = false
                onSelectRootFolder(selected)
            }
        )
    }
}

@Composable
private fun BrowseModeSelector(
    selectedMode: BrowseMode,
    bodyPartCount: Int,
    exerciseCount: Int,
    onSelectMode: (BrowseMode) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceCard)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ModeSegmentButton(
            label = if (bodyPartCount > 0) "운동 부위별 ($bodyPartCount)" else "운동 부위별",
            selected = selectedMode == BrowseMode.BY_BODY_PART,
            onClick = { onSelectMode(BrowseMode.BY_BODY_PART) },
            modifier = Modifier.weight(1f)
        )
        ModeSegmentButton(
            label = if (exerciseCount > 0) "운동별 ($exerciseCount)" else "운동별",
            selected = selectedMode == BrowseMode.BY_EXERCISE,
            onClick = { onSelectMode(BrowseMode.BY_EXERCISE) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ModeSegmentButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) YouTubeRed else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else TextSecondary,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StatusBanner(
    snapshot: LibrarySnapshot,
    onClickFolder: () -> Unit
) {
    val hasCsv = snapshot.csvFileName != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceCard)
            .clickable(onClick = onClickFolder)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (hasCsv) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = if (hasCsv) AccentGreen else AccentAmber,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (hasCsv) {
                    "${snapshot.rootDir.name} · 총 ${snapshot.totalVideos}개 영상"
                } else {
                    "${snapshot.rootDir.name} · CSV 없음 · 총 ${snapshot.totalVideos}개"
                },
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = snapshot.csvFileName ?: snapshot.rootDir.absolutePath,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "폴더 변경",
            style = MaterialTheme.typography.labelSmall,
            color = AccentCyan,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun CategoryCard(
    category: BodyPartCategory,
    onClick: () -> Unit
) {
    val (icon, tint) = categoryVisual(category.name)
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = category.name,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.PlayCircleOutline,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${category.videos.size}개 영상",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun ExerciseGroupCard(
    group: ExerciseGroup,
    onClick: () -> Unit
) {
    val primaryPart = group.bodyParts.firstOrNull().orEmpty()
    val (_, tint) = categoryVisual(primaryPart)

    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Body part pill badge
            if (group.bodyParts.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(tint.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = group.bodyParts.joinToString(" · "),
                        color = tint,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = group.name,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 22.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.PlayCircleOutline,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${group.videos.size}개 영상",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}

private fun categoryVisual(name: String): Pair<ImageVector, Color> = when {
    name.contains("가슴") -> Icons.Rounded.FitnessCenter to YouTubeRed
    name.contains("등") -> Icons.Rounded.AccessibilityNew to AccentCyan
    name.contains("하체") -> Icons.AutoMirrored.Rounded.DirectionsRun to AccentGreen
    name.contains("어깨") -> Icons.Rounded.FitnessCenter to AccentAmber
    name.contains("승모") -> Icons.Rounded.AccessibilityNew to Color(0xFFBA68C8)
    name.contains("팔") -> Icons.Rounded.FitnessCenter to Color(0xFF42A5F5)
    name.contains("코어") -> Icons.Rounded.AccessibilityNew to Color(0xFF26A69A)
    else -> Icons.Rounded.Folder to Color(0xFF90A4AE)
}

@Composable
private fun EmptyStateView(
    title: String,
    description: String,
    onBrowseFolder: () -> Unit,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.FolderOff,
            contentDescription = null,
            tint = TextSecondary,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onBrowseFolder,
            colors = ButtonDefaults.buttonColors(
                containerColor = YouTubeRed,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.FolderOpen,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = "폴더 탐색해서 선택하기", fontWeight = FontWeight.SemiBold)
        }
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = onRetry) {
            Text(text = "다시 확인", color = TextSecondary, fontWeight = FontWeight.Medium)
        }
    }
}
