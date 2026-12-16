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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperbrowser.app.data.HistoryEntity
import com.hyperbrowser.app.ui.theme.HyperTheme
import com.hyperbrowser.app.util.formatClock
import com.hyperbrowser.app.util.historyGroupKey
import com.hyperbrowser.app.util.historyGroupLabel
import com.hyperbrowser.app.util.startOfToday

@Composable
fun HistoryScreen(
    history: List<HistoryEntity>,
    onBack: (() -> Unit)? = null,
    onOpen: (HistoryEntity) -> Unit,
    onDelete: (HistoryEntity) -> Unit,
    onClearAll: () -> Unit,
    onClearSince: (Long) -> Unit
) {
    val colors = HyperTheme.colors
    var query by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }

    val filtered = history.filter {
        query.isBlank() || it.title.contains(query.trim(), ignoreCase = true) ||
            it.url.contains(query.trim(), ignoreCase = true)
    }
    val grouped = filtered.groupBy { historyGroupKey(it.visitedAt) }
        .toList()
        .sortedByDescending { it.first }

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            HyperTopBar(
                title = "History",
                subtitle = if (history.isEmpty()) "No browsing history" else "${history.size} pages visited",
                onBack = onBack,
                actions = {
                    if (history.isNotEmpty()) {
                        IconCircleButton(
                            icon = Icons.Default.DeleteSweep,
                            contentDescription = "Clear history",
                            onClick = { showClearDialog = true },
                            background = colors.secondaryBg,
                            tint = colors.error
                        )
                    }
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
            ) {
                HyperInput(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Search history",
                    modifier = Modifier.fillMaxWidth(),
                    leading = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    },
                    trailing = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }, modifier = Modifier.size(30.dp)) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear search",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    },
                    imeAction = ImeAction.Search
                )

                if (history.isEmpty()) {
                    EmptyState(
                        icon = Icons.Default.History,
                        title = "No history yet",
                        message = "Pages you visit in normal tabs appear here, grouped by day. Incognito tabs are never recorded."
                    )
                } else if (filtered.isEmpty()) {
                    EmptyState(
                        icon = Icons.Default.Search,
                        title = "No results",
                        message = "No history entries match \"${query.trim()}\"."
                    )
                } else {
                    Spacer(Modifier.height(6.dp))
                    grouped.forEach { (dayStart, entries) ->
                        SectionLabel(historyGroupLabel(dayStart))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            entries.forEach { entry ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(colors.card)
                                        .clickable { onOpen(entry) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SiteIcon(
                                        bytes = entry.favicon,
                                        fallback = entry.title.ifBlank { entry.url },
                                        size = 38.dp
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.title.ifBlank { entry.url },
                                            color = colors.textPrimary,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = entry.url,
                                            color = colors.textSecondary,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = formatClock(entry.visitedAt),
                                        color = colors.textSecondary.copy(alpha = 0.8f),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    IconButton(
                                        onClick = { onDelete(entry) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete entry",
                                            tint = colors.error.copy(alpha = 0.85f),
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }

    if (showClearDialog) {
        val now = System.currentTimeMillis()
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = colors.card,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text("Clear browsing history", color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            },
            text = {
                Column {
                    Text(
                        text = "Choose how much history to remove. Bookmarks, downloads and open tabs are not affected.",
                        color = colors.textSecondary,
                        fontSize = 12.5.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    ClearOptionRow("Last hour") {
                        showClearDialog = false
                        onClearSince(now - 60L * 60L * 1000L)
                    }
                    ClearOptionRow("Today") {
                        showClearDialog = false
                        onClearSince(startOfToday())
                    }
                    ClearOptionRow("Last 7 days") {
                        showClearDialog = false
                        onClearSince(now - 7L * 24L * 60L * 60L * 1000L)
                    }
                    ClearOptionRow("All time", danger = true) {
                        showClearDialog = false
                        onClearAll()
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun ClearOptionRow(label: String, danger: Boolean = false, onClick: () -> Unit) {
    val colors = HyperTheme.colors
    Text(
        text = label,
        color = if (danger) colors.error else colors.textPrimary,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.secondaryBg)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp)
    )
}
