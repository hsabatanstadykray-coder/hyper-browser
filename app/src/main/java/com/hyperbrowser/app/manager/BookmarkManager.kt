package com.hyperbrowser.app.manager

import com.hyperbrowser.app.data.BookmarkDao
import com.hyperbrowser.app.data.BookmarkEntity
import com.hyperbrowser.app.data.BookmarkFolderDao
import com.hyperbrowser.app.data.BookmarkFolderEntity
import kotlinx.coroutines.flow.Flow

class BookmarkManager(
    private val bookmarkDao: BookmarkDao,
    private val folderDao: BookmarkFolderDao
) {
    val bookmarks: Flow<List<BookmarkEntity>> = bookmarkDao.observeAll()
    val folders: Flow<List<BookmarkFolderEntity>> = folderDao.observeAll()

    suspend fun addBookmark(
        title: String,
        url: String,
        folderId: Long? = null,
        favicon: ByteArray? = null
    ): Long = bookmarkDao.insert(
        BookmarkEntity(
            title = title.ifBlank { url },
            url = url,
            folderId = folderId,
            favicon = favicon
        )
    )

    suspend fun updateBookmark(bookmark: BookmarkEntity) = bookmarkDao.update(bookmark)

    suspend fun deleteBookmark(bookmark: BookmarkEntity) = bookmarkDao.delete(bookmark)

    suspend fun deleteByUrl(url: String) = bookmarkDao.deleteByUrl(url)

    suspend fun findByUrl(url: String): BookmarkEntity? = bookmarkDao.findByUrl(url)

    suspend fun moveBookmark(bookmark: BookmarkEntity, folderId: Long?) =
        bookmarkDao.update(bookmark.copy(folderId = folderId))

    suspend fun addFolder(name: String): Long =
        folderDao.insert(BookmarkFolderEntity(name = name.trim()))

    suspend fun renameFolder(folder: BookmarkFolderEntity, name: String) =
        folderDao.update(folder.copy(name = name.trim()))

    suspend fun deleteFolder(folder: BookmarkFolderEntity) {
        bookmarkDao.clearFolder(folder.id)
        folderDao.delete(folder)
    }

    suspend fun countInFolder(folderId: Long?): Int = bookmarkDao.countInFolder(folderId)
}
