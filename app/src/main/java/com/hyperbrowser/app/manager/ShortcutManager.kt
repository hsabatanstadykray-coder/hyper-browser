package com.hyperbrowser.app.manager

import com.hyperbrowser.app.data.ShortcutDao
import com.hyperbrowser.app.data.ShortcutEntity
import kotlinx.coroutines.flow.Flow

class ShortcutManager(private val dao: ShortcutDao) {
    val shortcuts: Flow<List<ShortcutEntity>> = dao.observeAll()

    suspend fun ensureDefaults() {
        if (dao.count() > 0) return
        val defaults = listOf(
            "Google" to "https://www.google.com" to "google",
            "YouTube" to "https://www.youtube.com" to "youtube",
            "Facebook" to "https://www.facebook.com" to "facebook",
            "X" to "https://x.com" to "x",
            "Instagram" to "https://www.instagram.com" to "instagram",
            "TikTok" to "https://www.tiktok.com" to "tiktok",
            "WhatsApp" to "https://web.whatsapp.com" to "whatsapp",
            "Amazon" to "https://www.amazon.com" to "amazon"
        ).mapIndexed { index, (pair, icon) ->
            val (name, url) = pair
            ShortcutEntity(name = name, url = url, iconKey = icon, position = index)
        }
        dao.insertAll(defaults)
    }

    suspend fun addShortcut(name: String, url: String, iconKey: String = "custom"): Long {
        val nextPos = dao.maxPosition() + 1
        return dao.insert(ShortcutEntity(name = name.trim(), url = url.trim(), iconKey = iconKey, position = nextPos))
    }

    suspend fun updateShortcut(shortcut: ShortcutEntity) = dao.update(shortcut)

    suspend fun deleteShortcut(shortcut: ShortcutEntity) {
        dao.delete(shortcut)
        normalizePositions()
    }

    suspend fun moveShortcut(shortcut: ShortcutEntity, direction: Int) {
        val list = dao.getAll().toMutableList()
        val index = list.indexOfFirst { it.id == shortcut.id }
        val target = index + direction
        if (index < 0 || target < 0 || target >= list.size) return
        val tmp = list[index]
        list[index] = list[target]
        list[target] = tmp
        dao.updateAll(list.mapIndexed { i, item -> item.copy(position = i) })
    }

    suspend fun normalizePositions() {
        val list = dao.getAll()
        dao.updateAll(list.mapIndexed { i, item -> item.copy(position = i) })
    }

    suspend fun restoreDefaults() {
        dao.clearAll()
        ensureDefaults()
    }
}
