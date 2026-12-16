package com.hyperbrowser.app.manager

import com.hyperbrowser.app.data.HistoryDao
import com.hyperbrowser.app.data.HistoryEntity
import kotlinx.coroutines.flow.Flow

class HistoryManager(private val dao: HistoryDao) {
    val history: Flow<List<HistoryEntity>> = dao.observeAll()

    suspend fun record(url: String, title: String, favicon: ByteArray?) {
        if (url.isBlank() || url.startsWith("about:") || url.startsWith("javascript:")) return
        dao.insert(
            HistoryEntity(
                url = url,
                title = title.ifBlank { url },
                favicon = favicon
            )
        )
    }

    suspend fun deleteById(id: Long) = dao.deleteById(id)

    suspend fun clearAll() = dao.clearAll()

    suspend fun clearSince(since: Long) = dao.clearSince(since)

    suspend fun clearBefore(before: Long) = dao.clearBefore(before)

    suspend fun search(query: String): List<HistoryEntity> {
        if (query.isBlank()) return emptyList()
        return dao.search(query.trim())
    }
}
