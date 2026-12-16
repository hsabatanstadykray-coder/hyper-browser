package com.hyperbrowser.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import com.hyperbrowser.app.AppContainer
import com.hyperbrowser.app.manager.BrowserTabManager
import com.hyperbrowser.app.manager.JsDialogRequest
import com.hyperbrowser.app.manager.PendingDownload
import com.hyperbrowser.app.manager.SecurityManager
import com.hyperbrowser.app.ui.theme.HyperTheme
import com.hyperbrowser.app.util.formatBytes

@Composable
fun JsDialogHost(tabManager: BrowserTabManager) {
    val dialog = tabManager.jsDialog ?: return
    val colors = HyperTheme.colors
    var promptValue by remember(dialog) {
        mutableStateOf((dialog as? JsDialogRequest.Prompt)?.defaultValue ?: "")
    }
    when (dialog) {
        is JsDialogRequest.Alert -> {
            AlertDialog(
                onDismissRequest = { tabManager.cancelJsDialog() },
                containerColor = colors.card,
                shape = RoundedCornerShape(24.dp),
                title = {
                    Text("Message", color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                },
                text = {
                    Text(dialog.message.ifBlank { " " }, color = colors.textSecondary, fontSize = 14.sp)
                },
                confirmButton = {
                    TextButton(onClick = { tabManager.confirmJsDialog() }) {
                        Text("OK", color = colors.primary, fontWeight = FontWeight.SemiBold)
                    }
                }
            )
        }
        is JsDialogRequest.Confirm -> {
            AlertDialog(
                onDismissRequest = { tabManager.cancelJsDialog() },
                containerColor = colors.card,
                shape = RoundedCornerShape(24.dp),
                title = {
                    Text("Confirm", color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                },
                text = {
                    Text(dialog.message.ifBlank { " " }, color = colors.textSecondary, fontSize = 14.sp)
                },
                confirmButton = {
                    TextButton(onClick = { tabManager.confirmJsDialog() }) {
                        Text("OK", color = colors.primary, fontWeight = FontWeight.SemiBold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { tabManager.cancelJsDialog() }) {
                        Text("Cancel", color = colors.textSecondary)
                    }
                }
            )
        }
        is JsDialogRequest.Prompt -> {
            AlertDialog(
                onDismissRequest = { tabManager.cancelJsDialog() },
                containerColor = colors.card,
                shape = RoundedCornerShape(24.dp),
                title = {
                    Text("Input", color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                },
                text = {
                    Column {
                        if (dialog.message.isNotBlank()) {
                            Text(dialog.message, color = colors.textSecondary, fontSize = 14.sp)
                            Spacer(Modifier.height(10.dp))
                        }
                        OutlinedTextField(
                            value = promptValue,
                            onValueChange = { promptValue = it },
                            singleLine = true,
                            colors = dialogFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { tabManager.confirmJsDialog(promptValue) }) {
                        Text("OK", color = colors.primary, fontWeight = FontWeight.SemiBold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { tabManager.cancelJsDialog() }) {
                        Text("Cancel", color = colors.textSecondary)
                    }
                }
            )
        }
    }
}

@Composable
fun SitePermissionDialogHost(tabManager: BrowserTabManager) {
    val request = tabManager.sitePermissionRequest ?: return
    val colors = HyperTheme.colors
    val labels = request.resources.map { res ->
        if (res == android.webkit.PermissionRequest.RESOURCE_VIDEO_CAPTURE) "camera" else "microphone"
    }.distinct().joinToString(" and ")
    val host = SecurityManager.hostOf(request.origin).ifBlank { request.origin }
    AlertDialog(
        onDismissRequest = { tabManager.denySitePermission() },
        containerColor = colors.card,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text("Permission request", color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        },
        text = {
            Text(
                text = "$host wants to use your $labels.",
                color = colors.textSecondary,
                fontSize = 14.sp
            )
        },
        confirmButton = {
            TextButton(onClick = { tabManager.allowSitePermission() }) {
                Text("Allow", color = colors.primary, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = { tabManager.denySitePermission() }) {
                Text("Deny", color = colors.error, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
fun GeolocationDialogHost(tabManager: BrowserTabManager) {
    val request = tabManager.geolocationRequest ?: return
    val colors = HyperTheme.colors
    val host = SecurityManager.hostOf(request.origin).ifBlank { request.origin }
    AlertDialog(
        onDismissRequest = { tabManager.denyGeolocation() },
        containerColor = colors.card,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text("Location request", color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        },
        text = {
            Text(
                text = "$host wants to know your location.",
                color = colors.textSecondary,
                fontSize = 14.sp
            )
        },
        confirmButton = {
            TextButton(onClick = { tabManager.allowGeolocation() }) {
                Text("Allow", color = colors.primary, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = { tabManager.denyGeolocation() }) {
                Text("Deny", color = colors.error, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun ContextActionRow(
    icon: ImageVector,
    label: String,
    tint: Color = HyperTheme.colors.textPrimary,
    onClick: () -> Unit
) {
    val colors = HyperTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(text = label, color = tint, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun ContextMenuDialogHost(tabManager: BrowserTabManager) {
    val menu = tabManager.contextMenu ?: return
    val colors = HyperTheme.colors
    AlertDialog(
        onDismissRequest = { tabManager.dismissContextMenu() },
        containerColor = colors.card,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = if (menu.isImage) "Image" else "Link",
                color = colors.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column {
                Text(
                    text = menu.url,
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.secondaryBg)
                        .padding(10.dp)
                )
                Spacer(Modifier.height(8.dp))
                ContextActionRow(
                    icon = Icons.Default.OpenInNew,
                    label = "Open",
                    onClick = { tabManager.openContextLink(openInNewTab = false) }
                )
                ContextActionRow(
                    icon = Icons.Default.OpenInNew,
                    label = "Open in new tab",
                    onClick = { tabManager.openContextLink(openInNewTab = true) }
                )
                ContextActionRow(
                    icon = Icons.Default.ContentCopy,
                    label = if (menu.isImage) "Copy image URL" else "Copy link",
                    onClick = { tabManager.copyContextLink() }
                )
                ContextActionRow(
                    icon = Icons.Default.Share,
                    label = "Share link",
                    onClick = { tabManager.shareContextLink() }
                )
                ContextActionRow(
                    icon = Icons.Default.Download,
                    label = if (menu.isImage) "Download image" else "Download link",
                    onClick = { tabManager.downloadContextLink() }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { tabManager.dismissContextMenu() }) {
                Text("Close", color = colors.primary, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
fun PendingDownloadDialog(container: AppContainer) {
    val pending: PendingDownload? = container.downloads.pending.collectAsState().value
    if (pending == null) return
    val colors = HyperTheme.colors
    val settings = container.preferences.settings.collectAsState(
        initial = com.hyperbrowser.app.data.BrowserSettings()
    ).value
    val fileName = remember(pending) { computeDownloadName(pending) }
    AlertDialog(
        onDismissRequest = { container.downloads.cancelPending() },
        containerColor = colors.card,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text("Start download?", color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        },
        text = {
            Column {
                Text(
                    text = fileName,
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (pending.contentLength > 0) formatBytes(pending.contentLength) else "Size unknown until download starts",
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Saved to: ${settings.downloadLocation.label}",
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = pending.url,
                    color = colors.textSecondary.copy(alpha = 0.8f),
                    fontSize = 10.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { container.downloads.confirmPending() }) {
                Text("Download", color = colors.primary, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = { container.downloads.cancelPending() }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        }
    )
}

private fun computeDownloadName(pending: PendingDownload): String {
    return pending.suggestedName?.takeIf { it.isNotBlank() }
        ?: SecurityManager.normalizeFileName(pending.url, pending.contentDisposition, pending.mimeType.ifBlank { null })
}
