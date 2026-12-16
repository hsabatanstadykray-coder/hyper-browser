package com.hyperbrowser.app.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperbrowser.app.R
import com.hyperbrowser.app.data.BookmarkEntity
import com.hyperbrowser.app.data.BrowserSettings
import com.hyperbrowser.app.data.HistoryEntity
import com.hyperbrowser.app.data.SearchEngine
import com.hyperbrowser.app.data.ShortcutEntity
import com.hyperbrowser.app.manager.BrowserTab
import com.hyperbrowser.app.manager.SecurityManager
import com.hyperbrowser.app.ui.theme.HyperTheme
import com.hyperbrowser.app.util.SearchSuggestions
import com.hyperbrowser.app.util.brandIconRes
import com.hyperbrowser.app.util.shortcutIconChoices
import kotlinx.coroutines.delay

data class AddressSuggestion(
    val title: String,
    val subtitle: String,
    val value: String,
    val isSearch: Boolean
)

@Composable
fun SuggestionDropdown(
    suggestions: List<AddressSuggestion>,
    onPick: (AddressSuggestion) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = HyperTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.card)
            .border(1.dp, colors.border, shape)
    ) {
        suggestions.forEachIndexed { index, item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPick(item) }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(colors.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (item.isSearch) Icons.Default.Search else Icons.Default.Language,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.subtitle,
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (index != suggestions.lastIndex) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .height(1.dp)
                        .background(colors.border)
                )
            }
        }
    }
}

@Composable
fun HomeScreen(
    tab: BrowserTab,
    settings: BrowserSettings,
    tabCount: Int,
    isIncognito: Boolean,
    shortcuts: List<ShortcutEntity>,
    favorites: List<BookmarkEntity>,
    historySearch: suspend (String) -> List<HistoryEntity>,
    onNavigate: (String) -> Unit,
    onOpenTabs: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenIncognito: () -> Unit,
    onLearnMore: () -> Unit,
    onDismissPromo: () -> Unit,
    onAddShortcut: (String, String, String) -> Unit,
    onUpdateShortcut: (ShortcutEntity) -> Unit,
    onDeleteShortcut: (ShortcutEntity) -> Unit,
    onMoveShortcut: (ShortcutEntity, Int) -> Unit,
    onRestoreShortcuts: () -> Unit,
    onMessage: (String) -> Unit
) {
    val colors = HyperTheme.colors
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    var query by remember(tab.id) { mutableStateOf("") }
    var suggestions by remember(tab.id) { mutableStateOf<List<AddressSuggestion>>(emptyList()) }
    var editingShortcuts by remember { mutableStateOf(false) }
    var showShortcutEditor by remember { mutableStateOf(false) }
    var editingShortcut by remember { mutableStateOf<ShortcutEntity?>(null) }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                query = spoken
                focusManager.clearFocus()
            }
        }
    }

    fun submit(raw: String = query) {
        val resolved = SecurityManager.resolveInput(raw, settings.searchEngine)
        if (resolved.isBlank()) return
        focusManager.clearFocus()
        suggestions = emptyList()
        onNavigate(resolved)
        query = ""
    }

    LaunchedEffect(query, settings.searchEngine, settings.searchSuggestions) {
        val q = query.trim()
        if (q.isEmpty()) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        delay(220)
        if (SecurityManager.looksLikeUrl(q)) {
            val direct = SecurityManager.resolveInput(q, settings.searchEngine)
            val list = mutableListOf(
                AddressSuggestion(
                    title = if (direct.startsWith("http")) "Open ${SecurityManager.hostOf(direct).ifBlank { direct }}" else "Open link",
                    subtitle = direct,
                    value = direct,
                    isSearch = false
                )
            )
            val history = historySearch(q).filter { !SecurityManager.looksLikeUrl(q) }.take(3)
            history.forEach { h -> list.add(AddressSuggestion(h.title.ifBlank { h.url }, h.url, h.url, false)) }
            suggestions = list
            return@LaunchedEffect
        }
        val list = mutableListOf<AddressSuggestion>()
        try {
            historySearch(q).take(4).forEach { h ->
                list.add(
                    AddressSuggestion(
                        title = h.title.ifBlank { h.url },
                        subtitle = h.url,
                        value = h.url,
                        isSearch = false
                    )
                )
            }
        } catch (_: Exception) {
        }
        if (settings.searchSuggestions) {
            val engine = settings.searchEngine
            val remote = SearchSuggestions.fetch(engine, q)
            remote.filter { it.isNotBlank() && it.lowercase() != q.lowercase() }.forEach { term ->
                val value = resolveSearch(term, engine)
                if (list.none { it.value == value }) {
                    list.add(
                        AddressSuggestion(
                            title = term,
                            subtitle = "Search with ${engine.label}",
                            value = value,
                            isSearch = true
                        )
                    )
                }
            }
        }
        suggestions = list.take(8)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        WallpaperBackdrop(
            wallpaper = settings.wallpaper,
            modifier = Modifier.fillMaxSize()
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            Spacer(Modifier.height(10.dp))

            // ---------------------------------------------------------
            // Header
            // ---------------------------------------------------------
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    if (isIncognito) Color(0xFF2B2B4A) else colors.primary,
                                    if (isIncognito) Color(0xFF15152B) else colors.blue
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(
                            id = if (isIncognito) R.drawable.ic_incognito else R.drawable.ic_hyper_logo
                        ),
                        contentDescription = null,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isIncognito) "Hyper Incognito" else "Hyper Browser",
                        color = colors.textPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isIncognito) "Private session • history off" else "Fast. Private. Yours.",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                // Tab counter
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                        .clickable { onOpenTabs() }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tabCount.toString(),
                        color = colors.primary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (tabCount == 1) "tab" else "tabs",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                if (!isIncognito) {
                    Spacer(Modifier.width(8.dp))
                    IconCircleButton(
                        icon = Icons.Default.Settings,
                        contentDescription = "Settings",
                        onClick = onOpenSettings,
                        background = colors.card,
                        size = 40.dp
                    )
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.card)
                            .border(1.dp, colors.border, CircleShape)
                            .clickable { onOpenIncognito() },
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_incognito),
                            contentDescription = "New Incognito tab",
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // ---------------------------------------------------------
            // Address / search bar
            // ---------------------------------------------------------
            HyperInput(
                value = query,
                onValueChange = { query = it },
                placeholder = "Search or type a URL",
                modifier = Modifier.fillMaxWidth(),
                focusedBorder = query.isNotEmpty(),
                leading = {
                    Icon(
                        imageVector = if (SecurityManager.looksLikeUrl(query)) Icons.Default.Language else Icons.Default.Search,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = { query = "" },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                val pasted = readClipboard(context)
                                if (pasted.isNullOrBlank()) {
                                    onMessage("Clipboard is empty")
                                } else {
                                    query = pasted.trim()
                                }
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentPaste,
                                contentDescription = "Paste",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                try {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(
                                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                        )
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Search or say a website")
                                    }
                                    voiceLauncher.launch(intent)
                                } catch (_: ActivityNotFoundException) {
                                    onMessage("No speech recognition service is available")
                                } catch (_: Exception) {
                                    onMessage("Voice search is unavailable")
                                }
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = "Voice search",
                                tint = colors.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                },
                imeAction = ImeAction.Search,
                onGo = { submit() }
            )

            if (suggestions.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                SuggestionDropdown(
                    suggestions = suggestions,
                    onPick = { picked ->
                        suggestions = emptyList()
                        focusManager.clearFocus()
                        if (picked.isSearch) {
                            query = ""
                            onNavigate(picked.value)
                        } else {
                            submit(picked.value)
                        }
                    }
                )
            }

            if (isIncognito) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.card.copy(alpha = 0.92f))
                        .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_incognito),
                        contentDescription = null,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Incognito hides this session from your device's history when you close it. It does not make you anonymous to websites, your employer, your school or your internet provider.",
                        color = colors.textSecondary,
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp
                    )
                }
            }

            // ---------------------------------------------------------
            // Promo banner
            // ---------------------------------------------------------
            if (!isIncognito && settings.showPromoBanner) {
                Spacer(Modifier.height(18.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    colors.primary.copy(alpha = 0.95f),
                                    colors.blue.copy(alpha = 0.85f)
                                )
                            )
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, top = 16.dp, bottom = 16.dp, end = 38.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Browse at light speed",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Private tabs, a real ad blocker and full control — built into Hyper.",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White)
                                    .clickable { onLearnMore() }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Learn More",
                                    color = Color(0xFF3A0CA3),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Image(
                            painter = painterResource(id = R.drawable.ic_hyper_logo),
                            contentDescription = null,
                            modifier = Modifier.size(54.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable { onDismissPromo() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss banner",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // ---------------------------------------------------------
            // Quick access favorites
            // ---------------------------------------------------------
            if (!isIncognito && settings.showQuickAccess) {
                Spacer(Modifier.height(22.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Quick Access",
                        color = colors.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Bookmarks",
                        color = colors.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenBookmarks() }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (favorites.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.card.copy(alpha = 0.85f))
                            .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                            .clickable { onOpenBookmarks() }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "No favorites yet",
                                color = colors.textPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Bookmark your favorite sites to reach them in one tap.",
                                color = colors.textSecondary,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        favorites.take(8).chunked(4).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowItems.forEach { bookmark ->
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable { onNavigate(bookmark.url) }
                                            .padding(vertical = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        SiteIcon(
                                            bytes = bookmark.favicon,
                                            fallback = bookmark.title.ifBlank { bookmark.url },
                                            size = 52.dp
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = bookmark.title.ifBlank { SecurityManager.hostOf(bookmark.url) },
                                            color = colors.textPrimary,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                                repeat(4 - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // ---------------------------------------------------------
            // Shortcuts
            // ---------------------------------------------------------
            if (settings.showShortcuts) {
                Spacer(Modifier.height(22.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Shortcuts",
                        color = colors.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (editingShortcuts) "Done" else "Edit",
                        color = colors.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                if (isIncognito) {
                                    onMessage("Shortcuts can't be changed in Incognito mode")
                                } else {
                                    editingShortcuts = !editingShortcuts
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))

                if (!editingShortcuts) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        shortcuts.chunked(4).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowItems.forEach { shortcut ->
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable { onNavigate(shortcut.url) }
                                            .padding(vertical = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(RoundedCornerShape(20.dp))
                                                .background(colors.card)
                                                .border(1.dp, colors.border, RoundedCornerShape(20.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            val iconRes = brandIconRes(shortcut.iconKey)
                                            if (iconRes != null) {
                                                Image(
                                                    painter = painterResource(id = iconRes),
                                                    contentDescription = shortcut.name,
                                                    modifier = Modifier.size(38.dp)
                                                )
                                            } else {
                                                LetterTile(
                                                    text = shortcut.name,
                                                    size = 38.dp
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = shortcut.name,
                                            color = colors.textPrimary,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                                repeat(4 - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        shortcuts.forEachIndexed { index, shortcut ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.card)
                                    .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val iconRes = brandIconRes(shortcut.iconKey)
                                if (iconRes != null) {
                                    Image(
                                        painter = painterResource(id = iconRes),
                                        contentDescription = null,
                                        modifier = Modifier.size(34.dp)
                                    )
                                } else {
                                    LetterTile(text = shortcut.name, size = 34.dp)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = shortcut.name,
                                        color = colors.textPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = shortcut.url,
                                        color = colors.textSecondary,
                                        fontSize = 10.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveShortcut(shortcut, -1) },
                                    enabled = index > 0,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ArrowUpward,
                                        contentDescription = "Move up",
                                        tint = if (index > 0) colors.textPrimary else colors.textSecondary.copy(alpha = 0.35f),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveShortcut(shortcut, 1) },
                                    enabled = index < shortcuts.lastIndex,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ArrowDownward,
                                        contentDescription = "Move down",
                                        tint = if (index < shortcuts.lastIndex) colors.textPrimary else colors.textSecondary.copy(alpha = 0.35f),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        editingShortcut = shortcut
                                        showShortcutEditor = true
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit shortcut",
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteShortcut(shortcut) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete shortcut",
                                        tint = colors.error,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            NeonOutlineButton(
                                text = "Add shortcut",
                                onClick = {
                                    editingShortcut = null
                                    showShortcutEditor = true
                                },
                                modifier = Modifier.weight(1f),
                                leading = {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        tint = colors.textPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            )
                            NeonOutlineButton(
                                text = "Reset",
                                onClick = {
                                    onRestoreShortcuts()
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(28.dp))
            Text(
                text = if (isIncognito) "Incognito session ends when you close it" else "Hyper Browser 1.0.0",
                color = colors.textSecondary.copy(alpha = 0.7f),
                fontSize = 10.5.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(18.dp))
        }
    }

    if (showShortcutEditor) {
        ShortcutEditorDialog(
            initial = editingShortcut,
            onDismiss = {
                showShortcutEditor = false
                editingShortcut = null
            },
            onSave = { name, url, iconKey ->
                val finalUrl = normalizeShortcutUrl(url)
                if (name.isBlank()) {
                    onMessage("Enter a shortcut name")
                } else if (finalUrl == null) {
                    onMessage("Enter a valid website address")
                } else {
                    val existing = editingShortcut
                    if (existing == null) {
                        onAddShortcut(name, finalUrl, iconKey)
                    } else {
                        onUpdateShortcut(existing.copy(name = name.trim(), url = finalUrl, iconKey = iconKey))
                    }
                    showShortcutEditor = false
                    editingShortcut = null
                }
            }
        )
    }
}

private fun resolveSearch(term: String, engine: SearchEngine): String =
    engine.searchUrl.format(java.net.URLEncoder.encode(term, "UTF-8"))

private fun normalizeShortcutUrl(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val withScheme = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
        trimmed
    } else {
        "https://$trimmed"
    }
    return if (SecurityManager.isHttpUrl(withScheme) && SecurityManager.hostOf(withScheme).contains('.')) withScheme else null
}

private fun readClipboard(context: Context): String? {
    return try {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = cm?.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        clip.getItemAt(0).coerceToText(context)?.toString()
    } catch (_: Exception) {
        null
    }
}

@Composable
private fun ShortcutEditorDialog(
    initial: ShortcutEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    val colors = HyperTheme.colors
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var url by remember { mutableStateOf(initial?.url ?: "") }
    var iconKey by remember { mutableStateOf(initial?.iconKey ?: "custom") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = if (initial == null) "Add shortcut" else "Edit shortcut",
                color = colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    colors = dialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Website URL") },
                    singleLine = true,
                    colors = dialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Icon",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    shortcutIconChoices.forEach { (key, label) ->
                        val selected = key == iconKey
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) colors.primary.copy(alpha = 0.18f) else colors.secondaryBg)
                                .border(
                                    1.dp,
                                    if (selected) colors.primary else colors.border,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { iconKey = key }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val res = brandIconRes(key)
                            if (res != null) {
                                Image(
                                    painter = painterResource(id = res),
                                    contentDescription = label,
                                    modifier = Modifier.size(28.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Language,
                                    contentDescription = label,
                                    tint = colors.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = label,
                                color = if (selected) colors.textPrimary else colors.textSecondary,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, url, iconKey) }) {
                Text("Save", color = colors.primary, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        }
    )
}

@Composable
fun dialogFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = HyperTheme.colors.textPrimary,
    unfocusedTextColor = HyperTheme.colors.textPrimary,
    focusedBorderColor = HyperTheme.colors.primary,
    unfocusedBorderColor = HyperTheme.colors.border,
    focusedLabelColor = HyperTheme.colors.primary,
    unfocusedLabelColor = HyperTheme.colors.textSecondary,
    cursorColor = HyperTheme.colors.primary,
    focusedContainerColor = HyperTheme.colors.secondaryBg,
    unfocusedContainerColor = HyperTheme.colors.secondaryBg
)
