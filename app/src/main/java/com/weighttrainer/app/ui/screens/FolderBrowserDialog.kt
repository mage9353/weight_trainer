package com.weighttrainer.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.weighttrainer.app.data.DirectoryEntry
import com.weighttrainer.app.ui.theme.AccentAmber
import com.weighttrainer.app.ui.theme.AccentCyan
import com.weighttrainer.app.ui.theme.AccentGreen
import com.weighttrainer.app.ui.theme.SurfaceCard
import com.weighttrainer.app.ui.theme.SurfaceCardElevated
import com.weighttrainer.app.ui.theme.SurfaceDark
import com.weighttrainer.app.ui.theme.TextPrimary
import com.weighttrainer.app.ui.theme.TextSecondary
import com.weighttrainer.app.ui.theme.YouTubeRed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun FolderBrowserDialog(
    initialDir: File,
    storageRootDir: File,
    dcimDir: File,
    onListChildren: (File) -> List<DirectoryEntry>,
    onInspectDir: (File) -> DirectoryEntry,
    onDismiss: () -> Unit,
    onSelectFolder: (File) -> Unit
) {
    val startDir = remember(initialDir, dcimDir, storageRootDir) {
        when {
            initialDir.exists() && initialDir.isDirectory -> initialDir
            dcimDir.exists() && dcimDir.isDirectory -> dcimDir
            else -> storageRootDir
        }
    }

    var currentDir by remember { mutableStateOf(startDir) }
    var currentInfo by remember { mutableStateOf<DirectoryEntry?>(null) }
    var children by remember { mutableStateOf<List<DirectoryEntry>>(emptyList()) }

    LaunchedEffect(currentDir) {
        val (info, list) = withContext(Dispatchers.IO) {
            onInspectDir(currentDir) to onListChildren(currentDir)
        }
        currentInfo = info
        children = list
    }

    val canGoUp = remember(currentDir, storageRootDir) {
        val parent = currentDir.parentFile
        parent != null &&
            currentDir.absolutePath != storageRootDir.absolutePath &&
            currentDir.absolutePath.startsWith(storageRootDir.absolutePath)
    }

    val downloadDir = remember(storageRootDir) { File(storageRootDir, "Download") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = SurfaceDark,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.84f)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceCard)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PT 영상 폴더 선택",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "닫기",
                            tint = TextSecondary
                        )
                    }
                }

                // Quick Jump Shortcuts
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceCard)
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickPathChip(
                        label = "내장 저장공간",
                        selected = currentDir.absolutePath == storageRootDir.absolutePath,
                        onClick = { currentDir = storageRootDir }
                    )
                    if (dcimDir.exists()) {
                        QuickPathChip(
                            label = "DCIM",
                            selected = currentDir.absolutePath == dcimDir.absolutePath,
                            onClick = { currentDir = dcimDir }
                        )
                    }
                    if (downloadDir.exists()) {
                        QuickPathChip(
                            label = "Download",
                            selected = currentDir.absolutePath == downloadDir.absolutePath,
                            onClick = { currentDir = downloadDir }
                        )
                    }
                }

                // Current Path Bar + Go Up
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceCardElevated)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (canGoUp) {
                        IconButton(
                            onClick = { currentDir.parentFile?.let { currentDir = it } },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "상위 폴더",
                                tint = TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Home,
                            contentDescription = null,
                            tint = AccentCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    Text(
                        text = formatDisplayPath(currentDir, storageRootDir),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider(color = Color(0xFF2B2B35))

                // Directory List
                if (children.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "하위 폴더가 없습니다.\n현재 폴더가 PT 영상 폴더이면 아래 '이 폴더 선택'을 눌러주세요.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            lineHeight = 20.sp
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        items(children, key = { it.file.absolutePath }) { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { currentDir = entry.file }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = if (entry.hasCsv) AccentGreen else AccentAmber,
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.file.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val detailParts = buildList {
                                        if (entry.hasCsv) add("CSV 파일 있음")
                                        if (entry.subFolderCount > 0) add("하위 폴더 ${entry.subFolderCount}개")
                                        if (entry.directVideoCount > 0) add("영상 ${entry.directVideoCount}개")
                                    }
                                    if (detailParts.isNotEmpty()) {
                                        Text(
                                            text = detailParts.joinToString(" · "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (entry.hasCsv) AccentGreen else TextSecondary
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = TextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            HorizontalDivider(
                                color = Color(0xFF202028),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }

                // Footer with current folder status + Confirm button
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceCard)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    currentInfo?.let { info ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (info.hasCsv) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = AccentGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = buildString {
                                    append("현재 폴더: ${info.file.name}")
                                    append(" (하위 폴더 ${info.subFolderCount}개")
                                    if (info.directVideoCount > 0) append(", 영상 ${info.directVideoCount}개")
                                    if (info.hasCsv) append(", CSV 감지됨")
                                    append(")")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (info.hasCsv) AccentGreen else TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(text = "취소", color = TextSecondary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { onSelectFolder(currentDir) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = YouTubeRed,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "이 폴더 선택",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickPathChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) YouTubeRed else SurfaceCardElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

private fun formatDisplayPath(current: File, storageRoot: File): String {
    val rootPath = storageRoot.absolutePath.trimEnd('/')
    val curPath = current.absolutePath.trimEnd('/')
    if (curPath == rootPath) return "내장 저장공간"
    if (curPath.startsWith("$rootPath/")) {
        val rel = curPath.removePrefix("$rootPath/")
        return "내장 저장공간 > " + rel.replace("/", " > ")
    }
    return curPath
}
