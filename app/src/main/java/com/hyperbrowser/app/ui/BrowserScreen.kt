package com.hyperbrowser.app.ui

import android.graphics.Color as AndroidColor
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.hyperbrowser.app.data.BrowserSettings
import com.hyperbrowser.app.manager.BrowserError
import com.hyperbrowser.app.manager.BrowserTab
import com.hyperbrowser.app.manager.BrowserTabManager
import com.hyperbrowser.app.manager.ErrorType
import com.hyperbrowser.app.manager.SecurityManager
import com.hyperbrowser.app.ui.theme.HyperTheme
import kotlinx.coroutines.delay

@Composable
fun WebViewHost(tab: BrowserTab, tabManager: BrowserTabManager, modifier: Modifier = Modifier) {
    LaunchedEffect(tab.id, tab.isHome) {
        if (!tab.isHome) tabManager.provideWebView(tab)
    }
    val webView = tab.webView
    androidx.compose.runtime.key(tab.id) {
        AndroidView(
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    setBackgroundColor(AndroidColor.WHITE)
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { container ->
                val desired = webView
                if (desired == null) {
                    if (container.childCount > 0) container.removeAllViews()
                } else if (container.childCount == 0 || container.getChildAt(0) !== desired) {
                    (desired.parent as? ViewGroup)?.removeView(desired)
                    container.removeAllViews()
                    container.addView(
                        desired,
                        FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT
                        )
                    )
                }
            },
            onRelease = { container ->
                container.removeAllViews()
            },
            modifier = modifier
        )
    }
}

@Composable
fun FullscreenHost(view: android.view.View, modifier: Modifier = Modifier) {
    AndroidView(
        factory = { ctx ->
            FrameLayout(ctx).apply {
                setBackgroundColor(AndroidColor.BLACK)
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
        },
        update = { container ->
            if (container.childCount == 0 || container.getChildAt(0) !== view) {
                (view.parent as? ViewGroup)?.removeView(view)
                container.removeAllViews()
                container.addView(
                    view,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
            }
        },
        onRelease = { container ->
            container.removeAllViews()
        },
        modifier = modifier
    )
}

@Composable
fun BrowserScreen(
    tab: BrowserTab,
    tabManager: BrowserTabManager,
    settings: BrowserSettings,
    isIncognito: Boolean,
    onOpenMenu: () -> Unit
) {
    val colors = HyperTheme.colors
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }

    var editing by remember(tab.id) { mutableStateOf(false) }
    var editQuery by remember(tab.id) { mutableStateOf("") }
    var editSuggestions by remember(tab.id) { mutableStateOf<List<AddressSuggestion>>(emptyList()) }

    LaunchedEffect(tab.url) {
        if (editing && tab.url.isNotBlank() && editQuery.isBlank()) {
            editing = false
        }
    }

    LaunchedEffect(editing) {
        if (editing) {
            editQuery = tab.url
            delay(60)
            try {
                focusRequester.requestFocus()
            } catch (_: Exception) {
            }
        } else {
            editSuggestions = emptyList()
            focusManager.clearFocus()
        }
    }

    LaunchedEffect(editQuery, editing, settings.searchEngine, settings.searchSuggestions) {
        if (!editing) {
            editSuggestions = emptyList()
            return@LaunchedEffect
        }
        val q = editQuery.trim()
        if (q.isEmpty()) {
            editSuggestions = emptyList()
            return@LaunchedEffect
        }
        delay(220)
        val list = mutableListOf<AddressSuggestion>()
        if (SecurityManager.looksLikeUrl(q)) {
            val direct = SecurityManager.resolveInput(q, settings.searchEngine)
            list.add(
                AddressSuggestion(
                    title = "Open ${SecurityManager.hostOf(direct).ifBlank { direct }}",
                    subtitle = direct,
                    value = direct,
                    isSearch = false
                )
            )
        } else {
            list.add(
                AddressSuggestion(
                    title = "Search for \"$q\"",
                    subtitle = "Search with ${settings.searchEngine.label}",
                    value = SecurityManager.resolveInput(q, settings.searchEngine),
                    isSearch = true
                )
            )
            if (settings.searchSuggestions) {
                val remote = com.hyperbrowser.app.util.SearchSuggestions.fetch(settings.searchEngine, q)
                remote.filter { it.isNotBlank() && it.lowercase() != q.lowercase() }.forEach { term ->
                    val value = SecurityManager.resolveInput(term, settings.searchEngine)
                    if (list.none { it.value == value && it.isSearch }) {
                        list.add(
                            AddressSuggestion(
                                title = term,
                                subtitle = "Search with ${settings.searchEngine.label}",
                                value = value,
                                isSearch = true
                            )
                        )
                    }
                }
            }
        }
        editSuggestions = list.take(7)
    }

    fun submitEdit(raw: String) {
        val resolved = SecurityManager.resolveInput(raw, settings.searchEngine)
        if (resolved.isBlank()) return
        editing = false
        editSuggestions = emptyList()
        focusManager.clearFocus()
        tabManager.loadUrl(tab, resolved)
    }

    Column(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        if (editing) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HyperInput(
                    value = editQuery,
                    onValueChange = { editQuery = it },
                    placeholder = "Search or type a URL",
                    modifier = Modifier.weight(1f).focusRequester(focusRequester),
                    focusedBorder = true,
                    leading = {
                        Icon(
                            imageVector = if (SecurityManager.looksLikeUrl(editQuery)) Icons.Default.Language else Icons.Default.Language,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    },
                    trailing = {
                        if (editQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { editQuery = "" },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    },
                    imeAction = ImeAction.Go,
                    onGo = { submitEdit(editQuery) }
                )
                TextButton(onClick = { editing = false }) {
                    Text("Cancel", color = colors.textSecondary, fontSize = 12.sp)
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = if (settings.compactToolbar) 2.dp else 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { tabManager.goBack(tab) },
                    enabled = tab.canGoBack,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = if (tab.canGoBack) colors.textPrimary else colors.textSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(21.dp)
                    )
                }
                IconButton(
                    onClick = { tabManager.goForward(tab) },
                    enabled = tab.canGoForward,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowForward,
                        contentDescription = "Forward",
                        tint = if (tab.canGoForward) colors.textPrimary else colors.textSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(21.dp)
                    )
                }

                // Address pill with HTTPS indicator and page progress
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(if (settings.compactToolbar) 38.dp else 44.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.secondaryBg)
                        .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                        .clickable {
                            editQuery = tab.url
                            editing = true
                        },
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val https = SecurityManager.isHttps(tab.url)
                        if (settings.showSecurityIndicator) {
                            Icon(
                                imageVector = if (https) Icons.Default.Lock else Icons.Default.Language,
                                contentDescription = if (https) "Secure HTTPS connection" else "Not secure",
                                tint = if (https) colors.success else colors.textSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = SecurityManager.displayUrl(tab.url, settings.showFullUrl)
                                .ifBlank { tab.url },
                            color = colors.textPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (tab.isLoading) {
                        ProgressLine(
                            progress = tab.progress / 100f,
                            modifier = Modifier.fillMaxWidth(),
                            height = 2.5.dp
                        )
                    } else {
                        Spacer(Modifier.height(2.5.dp))
                    }
                }

                IconButton(
                    onClick = {
                        if (tab.isLoading) tabManager.stopLoading(tab) else tabManager.reload(tab)
                    },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = if (tab.isLoading) Icons.Default.Close else Icons.Default.Refresh,
                        contentDescription = if (tab.isLoading) "Stop loading" else "Reload",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onOpenMenu,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Menu",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        if (editing && editSuggestions.isNotEmpty()) {
            SuggestionDropdown(
                suggestions = editSuggestions,
                onPick = { picked ->
                    submitEdit(picked.value)
                },
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            Spacer(Modifier.height(6.dp))
        }

        if (editing && editSuggestions.isNotEmpty()) {
            // Keep the page area visible but dimmed under the dropdown.
            Spacer(Modifier.height(2.dp))
        }

        if (tabManager.findState.active) {
            FindInPageBar(tabManager)
        }

        Box(modifier = Modifier.fillMaxSize()) {
            val error = tab.error
            if (error != null) {
                ErrorPage(
                    error = error,
                    onRetry = { tabManager.retry(tab) },
                    onHome = { tabManager.goHome(tab) }
                )
            } else {
                WebViewHost(tab = tab, tabManager = tabManager, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun FindInPageBar(tabManager: BrowserTabManager) {
    val colors = HyperTheme.colors
    val state = tabManager.findState
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HyperInput(
            value = state.query,
            onValueChange = { tabManager.updateFindQuery(it) },
            placeholder = "Find in page",
            modifier = Modifier.weight(1f),
            imeAction = ImeAction.Search,
            onGo = { tabManager.findNext(true) },
            trailing = {
                Text(
                    text = if (state.total > 0) "${state.current}/${state.total}" else "0/0",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        )
        IconButton(
            onClick = { tabManager.findNext(false) },
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Default.KeyboardArrowUp,
                contentDescription = "Previous match",
                tint = colors.textPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
        IconButton(
            onClick = { tabManager.findNext(true) },
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = "Next match",
                tint = colors.textPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
        IconButton(
            onClick = { tabManager.closeFind() },
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close find bar",
                tint = colors.textSecondary,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun ErrorPage(
    error: BrowserError,
    onRetry: () -> Unit,
    onHome: () -> Unit
) {
    val colors = HyperTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .padding(horizontal = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(
                    if (error.type == ErrorType.SECURITY) colors.error.copy(alpha = 0.16f)
                    else colors.primary.copy(alpha = 0.16f)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = when (error.type) {
                    ErrorType.NO_INTERNET -> Icons.Default.CloudOff
                    ErrorType.SECURITY -> Icons.Default.Lock
                    ErrorType.PAGE_ERROR -> Icons.Default.ErrorOutline
                },
                contentDescription = null,
                tint = if (error.type == ErrorType.SECURITY) colors.error else colors.primary,
                modifier = Modifier.size(42.dp)
            )
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = error.title,
            color = colors.textPrimary,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = error.message,
            color = colors.textSecondary,
            fontSize = 13.5.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center
        )
        if (error.type == ErrorType.SECURITY) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Your connection was not bypassed.",
                color = colors.error,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(28.dp))
        GradientButton(
            text = "Try Again",
            onClick = onRetry,
            modifier = Modifier.fillMaxWidth(0.72f)
        )
        Spacer(Modifier.height(12.dp))
        NeonOutlineButton(
            text = "Go to Home",
            onClick = onHome,
            modifier = Modifier.fillMaxWidth(0.72f),
            leading = {
                Icon(
                    imageVector = Icons.Default.Home,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        )
    }
}
