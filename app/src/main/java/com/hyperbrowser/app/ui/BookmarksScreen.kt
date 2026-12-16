package com.hyperbrowser.app.ui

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperbrowser.app.data.BookmarkEntity
import com.hyperbrowser.app.data.BookmarkFolderEntity
import com.hyperbrowser.app.manager.SecurityManager
import com.hyperbrowser.app.ui.theme.HyperTheme

private fun normalizeBookmarkUrl(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val withScheme = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
        trimmed
    } else {
        "https://$trimmed"
    }
    val host = SecurityManager.hostOf(withScheme)
    return if (SecurityManager.isHttpUrl(withScheme) && (host.contains('.') || host == "localhost")) withScheme else null
}

@Composable
private fun BookmarkChip(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(11.dp))
            .background(tint.copy(alpha = 0.13f))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(5.dp))
        Text(text = label, color = tint, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun BookmarksScreen(
    bookmarks: List<BookmarkEntity>,
    folders: List<BookmarkFolderEntity>,
    onBack: (() -> Unit)? = null,
    onOpen: (BookmarkEntity) -> Unit,
    onAdd: (title: String, url: String, folderId: Long?) -> Unit,
    onUpdate: (BookmarkEntity) -> Unit,
    onDelete: (BookmarkEntity) -> Unit,
    onMove: (BookmarkEntity, Long?) -> Unit,
    onAddFolder: (String) -> Unit,
    onRenameFolder: (BookmarkFolderEntity, String) -> Unit,
    onDeleteFolder: (BookmarkFolderEntity) -> Unit
) {
    val colors = HyperTheme.colors

    var query by remember { mutableStateOf("") }
    var showAll by remember { mutableStateOf(true) }
    var selectedFolderId by remember { mutableStateOf<Long?>(null) }

    var showBookmarkEditor by remember { mutableStateOf(false) }
    var editingBookmark by remember { mutableStateOf<BookmarkEntity?>(null) }
    var movingBookmark by remember { mutableStateOf<BookmarkEntity?>(null) }

    var showFolderNameDialog by remember { mutableStateOf(false) }
    var renamingFolder by remember { mutableStateOf<BookmarkFolderEntity?>(null) }
    var deletingFolder by remember { mutableStateOf<BookmarkFolderEntity?>(null) }
    var deletingBookmark by remember { mutableStateOf<BookmarkEntity?>(null) }

    val selectedFolder = folders.firstOrNull { it.id == selectedFolderId }
    val filtered = bookmarks.filter { bookmark ->
        val inFolder = showAll || bookmark.folderId == selectedFolderId
        val matchesQuery = query.isBlank() ||
            bookmark.title.contains(query.trim(), ignoreCase = true) ||
            bookmark.url.contains(query.trim(), ignoreCase = true)
        inFolder && matchesQuery
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            HyperTopBar(
                title = "Bookmarks",
                subtitle = "${bookmarks.size} saved" + if (folders.isNotEmpty()) " • ${folders.size} folders" else "",
                onBack = onBack,
                actions = {
                    IconCircleButton(
                        icon = Icons.Default.Folder,
                        contentDescription = "New folder",
                        onClick = {
                            renamingFolder = null
                            showFolderNameDialog = true
                        },
                        background = colors.secondaryBg
                    )
                    Spacer(Modifier.width(8.dp))
                    IconCircleButton(
                        icon = Icons.Default.Add,
                        contentDescription = "Add bookmark",
                        onClick = {
                            editingBookmark = null
                            showBookmarkEditor = true
                        },
                        background = colors.primary,
                        tint = Color.White
                    )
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
                    placeholder = "Search bookmarks",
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

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FolderChip(
                        label = "All (${bookmarks.size})",
                        selected = showAll,
                        onClick = {
                            showAll = true
                            selectedFolderId = null
                        }
                    )
                    FolderChip(
                        label = "Unsorted (${bookmarks.count { it.folderId == null }})",
                        selected = !showAll && selectedFolderId == null,
                        onClick = {
                            showAll = false
                            selectedFolderId = null
                        }
                    )
                    folders.forEach { folder ->
                        FolderChip(
                            label = "${folder.name} (${bookmarks.count { it.folderId == folder.id }})",
                            selected = !showAll && selectedFolderId == folder.id,
                            onClick = {
                                showAll = false
                                selectedFolderId = folder.id
                            }
                        )
                    }
                }

                if (!showAll && selectedFolder != null) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = selectedFolder.name,
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Rename",
                            color = colors.primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    renamingFolder = selectedFolder
                                    showFolderNameDialog = true
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                        Text(
                            text = "Delete folder",
                            color = colors.error,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { deletingFolder = selectedFolder }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                when {
                    bookmarks.isEmpty() -> {
                        EmptyState(
                            icon = Icons.Default.Bookmark,
                            title = "No bookmarks yet",
                            message = "Save pages you love and organise them into folders. Tap a bookmark to open it instantly.",
                            actionText = "Add bookmark",
                            onAction = {
                                editingBookmark = null
                                showBookmarkEditor = true
                            }
                        )
                    }
                    filtered.isEmpty() -> {
                        EmptyState(
                            icon = Icons.Default.Search,
                            title = "No matches",
                            message = if (query.isNotBlank()) "No bookmarks match \"${query.trim()}\"."
                            else "This folder is empty. Move a bookmark here or add a new one.",
                            actionText = "Add bookmark",
                            onAction = {
                                editingBookmark = null
                                showBookmarkEditor = true
                            }
                        )
                    }
                    else -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            filtered.forEach { bookmark ->
                                val folderName = folders.firstOrNull { it.id == bookmark.folderId }?.name
                                HyperCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    padding = 13.dp,
                                    onClick = { onOpen(bookmark) }
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        SiteIcon(
                                            bytes = bookmark.favicon,
                                            fallback = bookmark.title.ifBlank { bookmark.url },
                                            size = 42.dp
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = bookmark.title.ifBlank { SecurityManager.hostOf(bookmark.url) },
                                                color = colors.textPrimary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = bookmark.url,
                                                color = colors.textSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (!folderName.isNullOrBlank()) {
                                                Spacer(Modifier.height(4.dp))
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Default.Folder,
                                                        contentDescription = null,
                                                        tint = colors.primary,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        text = folderName,
                                                        color = colors.primary,
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(11.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        BookmarkChip(Icons.Default.OpenInNew, "Open", colors.primary) { onOpen(bookmark) }
                                        BookmarkChip(Icons.Default.Edit, "Edit", colors.blue) {
                                            editingBookmark = bookmark
                                            showBookmarkEditor = true
                                        }
                                        BookmarkChip(Icons.Default.FolderOpen, "Move", colors.textSecondary) {
                                            movingBookmark = bookmark
                                        }
                                        BookmarkChip(Icons.Default.Delete, "Delete", colors.error) {
                                            deletingBookmark = bookmark
                                        }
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

    if (showBookmarkEditor) {
        BookmarkEditorDialog(
            initial = editingBookmark,
            folders = folders,
            defaultFolderId = if (!showAll) selectedFolderId else null,
            onDismiss = {
                showBookmarkEditor = false
                editingBookmark = null
            },
            onSave = { title, url, folderId ->
                val existing = editingBookmark
                val finalTitle = title.trim().ifBlank { SecurityManager.hostOf(url).ifBlank { url } }
                if (existing == null) {
                    onAdd(finalTitle, url, folderId)
                } else {
                    onUpdate(existing.copy(title = finalTitle, url = url, folderId = folderId))
                }
                showBookmarkEditor = false
                editingBookmark = null
            }
        )
    }

    movingBookmark?.let { bookmark ->
        ChoiceDialog(
            title = "Move to folder",
            options = buildList {
                add("none" to "Unsorted")
                folders.forEach { folder -> add(folder.id.toString() to folder.name) }
            },
            selectedKey = bookmark.folderId?.toString() ?: "none",
            onSelect = { key ->
                val target = key.toLongOrNull()
                if (target == bookmark.folderId) {
                    onMove(bookmark, target)
                } else {
                    onMove(bookmark, target)
                }
            },
            onDismiss = { movingBookmark = null }
        )
    }

    if (showFolderNameDialog) {
        FolderNameDialog(
            initialName = renamingFolder?.name ?: "",
            title = if (renamingFolder == null) "New folder" else "Rename folder",
            onDismiss = {
                showFolderNameDialog = false
                renamingFolder = null
            },
            onSave = { name ->
                val folder = renamingFolder
                if (name.isNotBlank()) {
                    if (folder == null) onAddFolder(name.trim()) else onRenameFolder(folder, name.trim())
                }
                showFolderNameDialog = false
                renamingFolder = null
            }
        )
    }

    deletingFolder?.let { folder ->
        AlertDialog(
            onDismissRequest = { deletingFolder = null },
            containerColor = colors.card,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text("Delete folder?", color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            },
            text = {
                Text(
                    text = "Bookmarks inside \"${folder.name}\" will be kept and moved to Unsorted.",
                    color = colors.textSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteFolder(folder)
                    if (selectedFolderId == folder.id) {
                        showAll = true
                        selectedFolderId = null
                    }
                    deletingFolder = null
                }) {
                    Text("Delete", color = colors.error, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingFolder = null }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }

    deletingBookmark?.let { bookmark ->
        AlertDialog(
            onDismissRequest = { deletingBookmark = null },
            containerColor = colors.card,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text("Remove bookmark?", color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            },
            text = {
                Text(
                    text = "\"${bookmark.title.ifBlank { bookmark.url }}\" will be removed from your bookmarks.",
                    color = colors.textSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(bookmark)
                    deletingBookmark = null
                }) {
                    Text("Remove", color = colors.error, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingBookmark = null }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun FolderChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = HyperTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Text(
        text = label,
        color = if (selected) colors.textPrimary else colors.textSecondary,
        fontSize = 12.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        maxLines = 1,
        modifier = Modifier
            .clip(shape)
            .background(if (selected) colors.primary.copy(alpha = 0.22f) else colors.card)
            .border(1.dp, if (selected) colors.primary else colors.border, shape)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 9.dp)
    )
}

@Composable
private fun BookmarkEditorDialog(
    initial: BookmarkEntity?,
    folders: List<BookmarkFolderEntity>,
    defaultFolderId: Long?,
    onDismiss: () -> Unit,
    onSave: (title: String, url: String, folderId: Long?) -> Unit
) {
    val colors = HyperTheme.colors
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var url by remember { mutableStateOf(initial?.url ?: "") }
    var folderId by remember { mutableStateOf(initial?.folderId ?: defaultFolderId) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = if (initial == null) "Add bookmark" else "Edit bookmark",
                color = colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; error = null },
                    label = { Text("Title") },
                    singleLine = true,
                    colors = dialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it; error = null },
                    label = { Text("URL") },
                    singleLine = true,
                    colors = dialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Text("Folder", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FolderChip(
                        label = "Unsorted",
                        selected = folderId == null,
                        onClick = { folderId = null }
                    )
                    folders.forEach { folder ->
                        FolderChip(
                            label = folder.name,
                            selected = folderId == folder.id,
                            onClick = { folderId = folder.id }
                        )
                    }
                }
                if (error != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(error ?: "", color = colors.error, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val finalUrl = normalizeBookmarkUrl(url)
                if (finalUrl == null) {
                    error = "Enter a valid website address (for example example.com)."
                } else {
                    onSave(title, finalUrl, folderId)
                }
            }) {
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
private fun FolderNameDialog(
    initialName: String,
    title: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val colors = HyperTheme.colors
    var name by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(title, color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Folder name") },
                singleLine = true,
                colors = dialogFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(name) }, enabled = name.isNotBlank()) {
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
