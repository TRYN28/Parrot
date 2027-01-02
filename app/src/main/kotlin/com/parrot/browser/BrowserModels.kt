package com.parrot.browser

enum class SearchEngine(val key: String, val label: String, val homeUrl: String) {
    GOOGLE("google", "Google", "https://www.google.com"),
    BING("bing", "Bing (Rewards)", "https://www.bing.com"),
    DUCKDUCKGO("duckduckgo", "DuckDuckGo", "https://duckduckgo.com"),
    BRAVE("brave", "Brave Search", "https://search.brave.com"),
    STARTPAGE("startpage", "Startpage", "https://www.startpage.com")
}

enum class UserAgentProfile(val label: String, val ua: String) {
    CHROME_MOBILE(
        "Chrome Móvil",
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    ),
    EDGE_MOBILE(
        "Edge Móvil (Bing/Rewards)",
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36 EdgA/131.0.0.0"
    ),
    CHROME_DESKTOP(
        "Chrome Escritorio",
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    ),
    EDGE_DESKTOP(
        "Edge Escritorio (Rewards PC)",
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 Edg/131.0.0.0"
    )
}

enum class ThemeMode(val label: String) {
    SYSTEM("Sistema"),
    LIGHT("Claro suave"),
    DARK("Oscuro suave")
}

enum class BrowserOverlay {
    NONE,
    TABS,
    EXTENSIONS,
    LIBRARY,
    COLLECTIONS,
    REMOTE,
    PASSWORDS,
    DOWNLOADS,
    SARI,
    SETTINGS
}

data class BrowserTab(
    val id: String,
    val title: String = "Nueva pestaña",
    val url: String = "https://www.google.com",
    val isIncognito: Boolean = false,
    val isDesktop: Boolean = false,
    val isPinned: Boolean = false,
    val isMuted: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val progress: Int = 100,
    val isLoading: Boolean = false,
    val isAtTop: Boolean = true,
    val isSleeping: Boolean = false
)

data class ReadingListItem(
    val id: String,
    val title: String,
    val url: String,
    val read: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

data class CollectionItem(
    val id: String,
    val kind: String, // "link" | "note"
    val title: String,
    val url: String = "",
    val note: String = ""
)

data class CollectionGroup(
    val id: String,
    val name: String,
    val items: List<CollectionItem> = emptyList()
)

data class UserProfile(
    val id: String,
    val name: String,
    val email: String = "",
    val provider: String = "local",
    val avatarColorHex: Long = 0xFF3A6B88,
    val syncEnabled: Boolean = false,
    val avatarDataUrl: String = "",
    val googleAvatarUrl: String = ""
) {
    val effectiveAvatar: String
        get() = avatarDataUrl.ifBlank { googleAvatarUrl }
}

data class ExtensionInfo(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val manifestVersion: Int,
    val enabled: Boolean,
    val permissions: List<String>,
    val contentScriptCount: Int,
    val popupPath: String?,
    val rootDir: String
)

data class BookmarkItem(
    val title: String,
    val url: String
)

data class HistoryItem(
    val title: String,
    val url: String,
    val timestamp: Long
)

data class AccountStatus(
    val googleSignedIn: Boolean = false,
    val microsoftSignedIn: Boolean = false
)

data class SavedCredential(
    val id: String,
    val site: String,
    val username: String,
    val password: String,
    val note: String = ""
)

enum class DownloadStatus {
    DOWNLOADING,
    COMPLETED,
    FAILED,
    CANCELLED
}

enum class DownloadCategory(val label: String) {
    ALL("Todo"),
    AUDIO("Audio"),
    VIDEO("Video"),
    APK("Apps"),
    DOCS("Docs"),
    IMAGES("Imágenes"),
    ARCHIVES("Archivos")
}

data class DownloadEntry(
    val id: String,
    val fileName: String,
    val url: String,
    val timestamp: Long,
    val removed: Boolean = false,
    val localPath: String = "",
    val mimeType: String = "",
    val totalBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val progressPct: Int = 100,
    val speedText: String = "",
    val etaText: String = "",
    val status: DownloadStatus = DownloadStatus.COMPLETED,
    val systemDownloadId: Long = -1L
)

data class ActiveDownloadState(
    val fileName: String,
    val pct: Int,
    val detail: String,
    val id: String = "",
    val speedText: String = "",
    val etaText: String = "",
    val sizeText: String = "",
    val localPath: String = "",
    val mimeType: String = "",
    val isCompleted: Boolean = false,
    val isPaused: Boolean = false
)

data class LongPressContextTarget(
    val url: String,
    val isImage: Boolean = false
)

data class ExternalAppPrompt(
    val appName: String,
    val packageName: String,
    val url: String,
    val host: String
)

data class ReaderArticle(
    val title: String,
    val content: String,
    val url: String
)

data class AppUpdateInfo(
    val version: String,
    val notes: String,
    val apkUrl: String
)
