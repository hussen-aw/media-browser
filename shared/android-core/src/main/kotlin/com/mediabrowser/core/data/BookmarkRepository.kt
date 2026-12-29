package com.mediabrowser.core.data

import android.content.Context
import com.mediabrowser.core.browser.UrlNormalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class BookmarkTile(
    val id: String,
    val title: String,
    val url: String,
    val accentHex: Long = 0xFF6366F1
)

@Serializable
data class HistoryEntry(
    val url: String,
    val title: String,
    val visitedAt: Long = System.currentTimeMillis()
)

class BookmarkRepository(context: Context? = null) {

    private val prefs = context?.getSharedPreferences("mb_bookmarks_store", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val _bookmarks = MutableStateFlow(loadBookmarks())
    val bookmarks: StateFlow<List<BookmarkTile>> = _bookmarks.asStateFlow()

    private val _history = MutableStateFlow(loadHistory())
    val history: StateFlow<List<HistoryEntry>> = _history.asStateFlow()

    fun isBookmarked(url: String): Boolean {
        val normalized = UrlNormalizer.normalize(url)
        return _bookmarks.value.any { it.url.equals(normalized, ignoreCase = true) }
    }

    fun toggleBookmark(title: String, url: String) {
        val normalized = UrlNormalizer.normalize(url)
        if (isBookmarked(normalized)) {
            removeBookmarkByUrl(normalized)
        } else {
            addBookmark(title, normalized)
        }
    }

    fun addBookmark(title: String, url: String) {
        val cleanUrl = UrlNormalizer.normalize(url)
        val displayTitle = title.trim().ifBlank { UrlNormalizer.displayHost(cleanUrl) }
        val palette = listOf(0xFF6366F1, 0xFF0EA5E9, 0xFF10B981, 0xFF8B5CF6, 0xFFF43F5E, 0xFFEA580C)
        val accent = palette[Math.abs(cleanUrl.hashCode()) % palette.size]
        val item = BookmarkTile(
            id = System.currentTimeMillis().toString(),
            title = displayTitle,
            url = cleanUrl,
            accentHex = accent
        )
        val updated = listOf(item) + _bookmarks.value.filterNot { it.url.equals(cleanUrl, ignoreCase = true) }
        _bookmarks.value = updated
        persistBookmarks(updated)
    }

    fun removeBookmarkByUrl(url: String) {
        val updated = _bookmarks.value.filterNot { it.url.equals(url, ignoreCase = true) }
        _bookmarks.value = updated
        persistBookmarks(updated)
    }

    fun recordVisit(url: String, title: String?) {
        if (url.isBlank() || url == "about:blank") return
        val cleanTitle = title?.trim().takeUnless { it.isNullOrBlank() } ?: UrlNormalizer.displayHost(url)
        val entry = HistoryEntry(url = url, title = cleanTitle)
        val updated = (listOf(entry) + _history.value.filterNot { it.url == url }).take(12)
        _history.value = updated
        persistHistory(updated)
    }

    private fun loadBookmarks(): List<BookmarkTile> {
        val raw = prefs?.getString(KEY_BOOKMARKS, null)
        if (!raw.isNullOrBlank()) {
            runCatching { return json.decodeFromString<List<BookmarkTile>>(raw) }
        }
        return DEFAULT_BOOKMARKS
    }

    private fun loadHistory(): List<HistoryEntry> {
        val raw = prefs?.getString(KEY_HISTORY, null)
        if (!raw.isNullOrBlank()) {
            runCatching { return json.decodeFromString<List<HistoryEntry>>(raw) }
        }
        return emptyList()
    }

    private fun persistBookmarks(items: List<BookmarkTile>) {
        prefs?.edit()?.putString(KEY_BOOKMARKS, json.encodeToString(items))?.apply()
    }

    private fun persistHistory(items: List<HistoryEntry>) {
        prefs?.edit()?.putString(KEY_HISTORY, json.encodeToString(items))?.apply()
    }

    companion object {
        private const val KEY_BOOKMARKS = "bookmarks_v1"
        private const val KEY_HISTORY = "history_v1"

        private val DEFAULT_BOOKMARKS = listOf(
            BookmarkTile("1", "Google", "https://www.google.de", 0xFF3B82F6),
            BookmarkTile("2", "YouTube", "https://m.youtube.com", 0xFFEF4444),
            BookmarkTile("3", "ARD Mediathek", "https://www.ardmediathek.de", 0xFF2563EB),
            BookmarkTile("4", "ZDF Mediathek", "https://www.zdf.de", 0xFFEA580C),
            BookmarkTile("5", "Arte TV", "https://www.arte.tv/de/", 0xFFE11D48)
        )
    }
}
