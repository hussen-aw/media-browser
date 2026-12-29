package com.mediabrowser.core.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BookmarkTile(
    val id: String,
    val title: String,
    val url: String,
    val accentHex: Long = 0xFF6366F1
)

class BookmarkRepository {
    private val _bookmarks = MutableStateFlow(
        listOf(
            BookmarkTile("1", "ARD Mediathek", "https://www.ardmediathek.de", 0xFF2563EB),
            BookmarkTile("2", "ZDF Mediathek", "https://www.zdf.de", 0xFFEA580C),
            BookmarkTile("3", "Arte TV", "https://www.arte.tv/de/", 0xFFE11D48),
            BookmarkTile("4", "YouTube", "https://m.youtube.com", 0xFFDC2626)
        )
    )
    val bookmarks: StateFlow<List<BookmarkTile>> = _bookmarks.asStateFlow()

    fun addBookmark(title: String, url: String) {
        val cleanUrl = if (url.startsWith("http")) url else "https://$url"
        val item = BookmarkTile(
            id = System.currentTimeMillis().toString(),
            title = title.ifBlank { cleanUrl },
            url = cleanUrl
        )
        _bookmarks.value = listOf(item) + _bookmarks.value.filterNot { it.url == cleanUrl }
    }
}
