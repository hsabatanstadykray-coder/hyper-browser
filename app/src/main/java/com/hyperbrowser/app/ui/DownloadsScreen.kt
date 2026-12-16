package com.hyperbrowser.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperbrowser.app.data.DownloadEntity
import com.hyperbrowser.app.data.DownloadStatus
import com.hyperbrowser.app.manager.DownloadProgress
import com.hyperbrowser.app.ui.theme.HyperTheme
import com.hyperbrowser.app.util.formatBytes

private data class FileVisual(val icon: ImageVector, val color: Color)

private fun visualFor(record: DownloadEntity): FileVisual {
    val name = record.fileName.lowercase()
    val mime = record.mimeType.lowercase()
    return when {
        name.endsWith(".apk") || mime.contains("android.package") -> FileVisual(Icons.Default.Download, Color(0xFF00C2A8))
        name.endsWith(".pdf") || mime.contains("pdf") -> FileVisual(Icons.Default.PictureAsPdf, Color(0xFFFF5C5C))
        mime.startsWith("image/") || name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".png") || name.endsWith(".webp") || name.endsWith(".gif") -> FileVisual(Icons.Default.Image, Color(0xFFFF9A3D))
        mime.startsWith("video/") || name.endsWith(".mp4") || name.endsWith(".mkv") || name.endsWith(".webm") -> FileVisual(Icons.Default.Movie, Color(0xFF8B6BFF))
        mime.startsWith("audio/") || name.endsWith(".mp3") || name.endsWith(".wav") || name.endsWith(".m4a") -> FileVisual(Icons.Default.MusicNote, Color(0xFFFF4D9D))
        name.endsWith(".zip") || name.endsWith(".rar") || name.endsWith(".7z") || name.endsWith(".tar") || name.endsWith(".gz") -> FileVisual(Icons.Default.Folder, Color(0xFFFFC83D))
        else -> FileVisual(Icons.Default.InsertDriveFile, Color(0xFF8B20FF))
    }
}

@Composable
private fun ActionChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    val colors = HyperTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.13f))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun DownloadsScreen(
    downloads: List<DownloadEntity>,
    progress: Map<Long, DownloadProgress>,
    isIncognito: Boolean,
    onOpen: (DownloadEntity) -> Unit,
    onShare: (DownloadEntity) -> Unit,
    onRetry: (DownloadEntity) -> Unit,
    onCancel: (DownloadEntity) -> Unit,
    onDelete: (DownloadEntity) -> Unit,
    onDeleteAll: () -> Unit,
    onOpenFolder: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val colors = HyperTheme.colors
    var confirmDeleteAll by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            HyperTopBar(
                title = "Downloads",
                subtitle = if (isIncognito) "Unavailable in Incognito"
                else if (downloads.isEmpty()) "No downloads yet" else "${downloads.size} saved",
                onBack = onBack,
                actions = {
                    if (!isIncognito) {
                        IconCircleButton(
                            icon = Icons.Default.FolderOpen,
                            contentDescription = "Open downloads folder",
                            onClick = onOpenFolder,
                            background = colors.secondaryBg
                        )
                        if (downloads.isNotEmpty()) {
                            Spacer(Modifier.width(8.dp))
                            IconCircleButton(
                                icon = Icons.Default.DeleteSweep,
                                contentDescription = "Delete all downloads",
                                onClick = { confirmDeleteAll = true },
                                background = colors.secondaryBg,
                                tint = colors.error
                            )
                        }
                    }
                }
            )

            if (isIncognito) {
                EmptyState(
                    icon = Icons.Default.Download,
                    title = "Downloads are off in Incognito",
                    message = "Private tabs do not save files to your device or download history. Leave Incognito to download files.",
                    modifier = Modifier.fillMaxSize()
                )
            } else if (downloads.isEmpty()) {
                EmptyState(
                    icon = Icons.Default.Download,
                    title = "Nothing downloaded yet",
                    message = "Files you download while browsing will show up here with live progress and quick actions.",
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Spacer(Modifier.height(4.dp))
                    downloads.forEach { record ->
                        DownloadCard(
                            record = record,
                            progress = progress[record.id],
                            onOpen = { onOpen(record) },
                            onShare = { onShare(record) },
                            onRetry = { onRetry(record) },
                            onCancel = { onCancel(record) },
                            onDelete = { onDelete(record) }
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            containerColor = colors.card,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text("Delete all downloads?", color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            },
            text = {
                Text(
                    text = "This removes the download records and deletes the downloaded files from your device.",
                    color = colors.textSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteAll = false
                    onDeleteAll()
                }) {
                    Text("Delete all", color = colors.error, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAll = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun DownloadCard(
    record: DownloadEntity,
    progress: DownloadProgress?,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = HyperTheme.colors
    val visual = visualFor(record)
    val active = DownloadStatus.isActive(record.status)
    val downloaded = progress?.downloadedBytes ?: record.downloadedBytes
    val total = when {
        progress != null && progress.totalBytes > 0 -> progress.totalBytes
        record.totalBytes > 0 -> record.totalBytes
        else -> -1L
    }
    val fraction = if (total > 0) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
    val percent = (fraction * 100f).toInt()
    val paused = progress?.status == "PAUSED"

    HyperCard(modifier = Modifier.fillMaxWidth(), padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(visual.color.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = visual.icon,
                    contentDescription = null,
                    tint = visual.color,
                    modifier = Modifier.size(23.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.fileName,
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                when {
                    active -> {
                        Text(
                            text = when {
                                paused -> "Paused • $percent%"
                                percent > 0 -> "Downloading… $percent%"
                                else -> "Starting download…"
                            },
                            color = colors.primary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    record.status == DownloadStatus.COMPLETED -> {
                        Text(
                            text = "Completed • ${formatBytes(if (total > 0) total else downloaded)}",
                            color = colors.success,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    record.status == DownloadStatus.FAILED -> {
                        Text(
                            text = record.error ?: "Download failed",
                            color = colors.error,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    else -> {
                        Text(
                            text = "Canceled",
                            color = colors.textSecondary,
                            fontSize = 11.5.sp
                        )
                    }
                }
                if (!active && record.status == DownloadStatus.COMPLETED && downloaded > 0 && total > 0) {
                    Text(
                        text = "Downloaded ${formatBytes(downloaded)}",
                        color = colors.textSecondary,
                        fontSize = 10.5.sp
                    )
                }
            }
        }

        if (active) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProgressLine(progress = fraction, modifier = Modifier.weight(1f), height = 6.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (total > 0) "${formatBytes(downloaded)} / ${formatBytes(total)}" else formatBytes(downloaded),
                    color = colors.textSecondary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (active) {
                ActionChip(icon = Icons.Default.Delete, label = "Cancel", tint = colors.error, onClick = onCancel)
            } else {
                if (record.status == DownloadStatus.COMPLETED) {
                    ActionChip(icon = visual.icon, label = "Open", tint = colors.primary, onClick = onOpen)
                    ActionChip(icon = Icons.Default.Share, label = "Share", tint = colors.blue, onClick = onShare)
                }
                if (record.status == DownloadStatus.FAILED) {
                    ActionChip(icon = Icons.Default.Refresh, label = "Retry", tint = colors.success, onClick = onRetry)
                }
                ActionChip(icon = Icons.Default.Delete, label = "Delete", tint = colors.error, onClick = onDelete)
            }
        }
    }
}
