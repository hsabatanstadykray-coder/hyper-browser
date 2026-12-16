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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperbrowser.app.manager.BrowserTab
import com.hyperbrowser.app.manager.SecurityManager
import com.hyperbrowser.app.manager.TabSnapshot
import com.hyperbrowser.app.ui.theme.HyperTheme

@Composable
fun TabsScreen(
    tabs: List<BrowserTab>,
    activeTabId: String?,
    isIncognito: Boolean,
    recentlyClosed: List<TabSnapshot>,
    onSelect: (String) -> Unit,
    onClose: (String) -> Unit,
    onNewTab: () -> Unit,
    onDuplicate: (String) -> Unit,
    onCloseAll: () -> Unit,
    onRestore: (TabSnapshot) -> Unit,
    onCloseIncognito: (() -> Unit)? = null
) {
    val colors = HyperTheme.colors
    var confirmCloseAll by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            HyperTopBar(
                title = if (isIncognito) "Incognito Tabs" else "Tabs",
                subtitle = "${tabs.size} open" + if (isIncognito) " • private session" else "",
                actions = {
                    IconCircleButton(
                        icon = Icons.Default.Add,
                        contentDescription = "New tab",
                        onClick = onNewTab,
                        background = colors.secondaryBg
                    )
                    Spacer(Modifier.width(8.dp))
                    IconCircleButton(
                        icon = Icons.Default.DeleteSweep,
                        contentDescription = "Close all tabs",
                        onClick = { confirmCloseAll = true },
                        background = colors.secondaryBg,
                        tint = colors.error
                    )
                }
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    tabs.forEach { tab ->
                        val active = tab.id == activeTabId
                        HyperCard(
                            active = active,
                            padding = 12.dp,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onSelect(tab.id) }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SiteIcon(
                                    bytes = tab.faviconBytes,
                                    fallback = if (tab.isHome) "N" else tab.title.ifBlank { tab.url },
                                    size = 42.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = if (tab.isHome) "New Tab" else tab.displayTitle,
                                            color = colors.textPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (active) {
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "ACTIVE",
                                                color = colors.primary,
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.8.sp,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(colors.primary.copy(alpha = 0.16f))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = if (tab.isHome) "Search or type a URL" else tab.url,
                                        color = colors.textSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                IconButton(
                                    onClick = { onDuplicate(tab.id) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Duplicate tab",
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onClose(tab.id) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Close tab",
                                        tint = colors.error,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .rotate(45f)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GradientButton(
                        text = "New Tab",
                        onClick = onNewTab,
                        modifier = Modifier.weight(1f),
                        leading = {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = androidx.compose.ui.graphics.Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                    if (isIncognito && onCloseIncognito != null) {
                        NeonOutlineButton(
                            text = "Close Incognito",
                            onClick = onCloseIncognito,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (!isIncognito) {
                    Spacer(Modifier.height(20.dp))
                    SectionLabel("Recently closed")
                    if (recentlyClosed.isEmpty()) {
                        Text(
                            text = "Tabs you close will appear here so you can restore them.",
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            recentlyClosed.reversed().take(12).forEach { snapshot ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(colors.card)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = snapshot.title.ifBlank { SecurityManager.hostOf(snapshot.url) },
                                            color = colors.textPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = snapshot.url,
                                            color = colors.textSecondary,
                                            fontSize = 10.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "Restore",
                                        color = colors.primary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onRestore(snapshot) }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }

    if (confirmCloseAll) {
        AlertDialog(
            onDismissRequest = { confirmCloseAll = false },
            containerColor = colors.card,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = if (isIncognito) "End Incognito session?" else "Close all tabs?",
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = if (isIncognito) "All private tabs will be closed and the Incognito session data will be cleared."
                    else "All open tabs will be closed. You can reopen them from Recently closed.",
                    color = colors.textSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmCloseAll = false
                    onCloseAll()
                }) {
                    Text(if (isIncognito) "End session" else "Close all", color = colors.error, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmCloseAll = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}

