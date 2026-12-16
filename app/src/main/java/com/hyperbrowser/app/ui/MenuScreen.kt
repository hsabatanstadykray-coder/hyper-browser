package com.hyperbrowser.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperbrowser.app.manager.BrowserTab
import com.hyperbrowser.app.ui.theme.HyperTheme

@Composable
private fun MenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    trailing: String? = null,
    tint: Color? = null,
    onClick: () -> Unit
) {
    val colors = HyperTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RowIcon(icon = icon, tint = tint)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (tint != null) tint else colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = trailing,
                color = colors.primary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Default.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun MenuDivider() {
    val colors = HyperTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .height(1.dp)
            .background(colors.border)
    )
}

@Composable
fun MenuScreen(
    tab: BrowserTab?,
    isIncognito: Boolean,
    onNewTab: () -> Unit,
    onNewIncognito: () -> Unit,
    onBookmarks: () -> Unit,
    onHistory: () -> Unit,
    onDownloads: () -> Unit,
    onSharePage: () -> Unit,
    onFindInPage: () -> Unit,
    onTranslatePage: () -> Unit,
    onToggleDesktopSite: () -> Unit,
    onAddToHomeScreen: () -> Unit,
    onPrintPage: () -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit,
    onCloseIncognito: (() -> Unit)? = null
) {
    val colors = HyperTheme.colors
    val hasPage = tab != null && !tab.isHome

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            HyperTopBar(
                title = "Menu",
                subtitle = if (isIncognito) "Incognito session"
                else if (hasPage) tab?.displayTitle else "Hyper Browser"
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
            ) {
                if (isIncognito) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.primary.copy(alpha = 0.12f))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.VisibilityOff,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "You're browsing privately. History and form data are not saved, and session data is wiped when you leave Incognito.",
                            color = colors.textSecondary,
                            fontSize = 11.5.sp,
                            lineHeight = 17.sp
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }

                SectionLabel("Tabs & pages")
                HyperCard(modifier = Modifier.fillMaxWidth(), padding = 0.dp) {
                    MenuRow(
                        icon = Icons.Default.Add,
                        title = "New Tab",
                        subtitle = "Open a fresh tab",
                        onClick = onNewTab
                    )
                    if (!isIncognito) {
                        MenuDivider()
                        MenuRow(
                            icon = Icons.Default.VisibilityOff,
                            title = "New Incognito",
                            subtitle = "Browse privately without saving history",
                            tint = colors.primary,
                            onClick = onNewIncognito
                        )
                    }
                    MenuDivider()
                    MenuRow(
                        icon = Icons.Default.Share,
                        title = "Share Page",
                        subtitle = if (hasPage) "Send the current page link" else "Open a page first",
                        onClick = onSharePage
                    )
                    MenuDivider()
                    MenuRow(
                        icon = Icons.Default.Search,
                        title = "Find in Page",
                        subtitle = if (hasPage) "Search text on this page" else "Open a page first",
                        onClick = onFindInPage
                    )
                    MenuDivider()
                    MenuRow(
                        icon = Icons.Default.Language,
                        title = "Translate Page",
                        subtitle = if (hasPage) "Open this page in Google Translate" else "Open a page first",
                        onClick = onTranslatePage
                    )
                    MenuDivider()
                    MenuRow(
                        icon = Icons.Default.DesktopWindows,
                        title = "Desktop Site",
                        subtitle = "Request the full desktop version of websites",
                        trailing = if (tab?.desktopMode == true) "On" else "Off",
                        onClick = onToggleDesktopSite
                    )
                    MenuDivider()
                    MenuRow(
                        icon = Icons.Default.Add,
                        title = "Add to Home Screen",
                        subtitle = if (hasPage) "Pin this page to your launcher" else "Open a page first",
                        onClick = onAddToHomeScreen
                    )
                    MenuDivider()
                    MenuRow(
                        icon = Icons.Default.Print,
                        title = "Print Page",
                        subtitle = "Save as PDF or print using Android",
                        onClick = onPrintPage
                    )
                }

                SectionLabel("Library")
                HyperCard(modifier = Modifier.fillMaxWidth(), padding = 0.dp) {
                    MenuRow(
                        icon = Icons.Default.Bookmark,
                        title = "Bookmarks",
                        subtitle = "Saved pages and folders",
                        onClick = onBookmarks
                    )
                    MenuDivider()
                    MenuRow(
                        icon = Icons.Default.History,
                        title = "History",
                        subtitle = if (isIncognito) "Not recorded in Incognito" else "Recently visited pages",
                        onClick = onHistory
                    )
                    MenuDivider()
                    MenuRow(
                        icon = Icons.Default.Download,
                        title = "Downloads",
                        subtitle = if (isIncognito) "Disabled in Incognito" else "Files and live download progress",
                        onClick = onDownloads
                    )
                }

                SectionLabel("App")
                HyperCard(modifier = Modifier.fillMaxWidth(), padding = 0.dp) {
                    if (!isIncognito) {
                        MenuRow(
                            icon = Icons.Default.Settings,
                            title = "Settings",
                            subtitle = "Search, privacy, appearance & more",
                            onClick = onSettings
                        )
                        MenuDivider()
                    }
                    MenuRow(
                        icon = Icons.Default.Info,
                        title = "About",
                        subtitle = "Version, links and legal",
                        onClick = onAbout
                    )
                    if (isIncognito && onCloseIncognito != null) {
                        MenuDivider()
                        MenuRow(
                            icon = Icons.Default.VisibilityOff,
                            title = "Close Incognito",
                            subtitle = "Clear private data and leave this session",
                            tint = colors.error,
                            onClick = onCloseIncognito
                        )
                    }
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}
