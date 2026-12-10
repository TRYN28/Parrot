package com.parrot.browser

import android.app.Application
import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class BrowserUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val systemDark: Boolean = false,
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val uaProfile: UserAgentProfile = UserAgentProfile.CHROME_MOBILE,
    val adblockEnabled: Boolean = true,
    val youtubeHwAccel: Boolean = true,
    val tabs: List<BrowserTab> = listOf(
        BrowserTab(id = "tab-1", title = "Google", url = "https://www.google.com")
    ),
    val activeTabId: String = "tab-1",
    val activeOverlay: BrowserOverlay = BrowserOverlay.NONE,
    val extensions: List<ExtensionInfo> = emptyList(),
    val bookmarks: List<BookmarkItem> = defaultBookmarks(),
    val history: List<HistoryItem> = emptyList(),
    val accountStatus: AccountStatus = AccountStatus(),
    val statusMessage: String? = null,
    val activePopupUrl: String? = null
) {
    val activeTab: BrowserTab
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()

    val isDarkTheme: Boolean
        get() = when (themeMode) {
            ThemeMode.SYSTEM -> systemDark
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
}

private fun defaultBookmarks(): List<BookmarkItem> = listOf(
    BookmarkItem("Google", "https://www.google.com"),
    BookmarkItem("Bing", "https://www.bing.com"),
    BookmarkItem("Microsoft Rewards", "https://rewards.bing.com"),
    BookmarkItem("YouTube", "https://m.youtube.com"),
    BookmarkItem("Chrome Web Store", "https://chromewebstore.google.com"),
    BookmarkItem("Edge Add-ons", "https://microsoftedge.microsoft.com/addons/Microsoft-Edge-Extensions-Home")
)

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("parrot_prefs", Context.MODE_PRIVATE)
    val extensionsDir: File = File(application.filesDir, "parrot_extensions").apply { mkdirs() }

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    val webViews = mutableMapOf<String, WebView>()

    init {
        refreshExtensions()
        refreshAccountStatus()
    }

    private fun loadInitialState(): BrowserUiState {
        val engineKey = prefs.getString("search_engine", SearchEngine.GOOGLE.key)
        val engine = SearchEngine.entries.firstOrNull { it.key == engineKey } ?: SearchEngine.GOOGLE
        val uaName = prefs.getString("ua_profile", UserAgentProfile.CHROME_MOBILE.name)
        val ua = UserAgentProfile.entries.firstOrNull { it.name == uaName } ?: UserAgentProfile.CHROME_MOBILE
        val themeName = prefs.getString("theme_mode", ThemeMode.SYSTEM.name)
        val theme = ThemeMode.entries.firstOrNull { it.name == themeName } ?: ThemeMode.SYSTEM
        val adblock = prefs.getBoolean("adblock", true)
        val ytHw = prefs.getBoolean("yt_hw_accel", true)
        val savedBookmarks = loadBookmarks()

        return BrowserUiState(
            themeMode = theme,
            searchEngine = engine,
            uaProfile = ua,
            adblockEnabled = adblock,
            youtubeHwAccel = ytHw,
            tabs = listOf(
                BrowserTab(
                    id = "tab-1",
                    title = engine.label,
                    url = engine.homeUrl
                )
            ),
            bookmarks = savedBookmarks
        )
    }

    private fun loadBookmarks(): List<BookmarkItem> {
        val raw = prefs.getString("bookmarks_json", null) ?: return defaultBookmarks()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                BookmarkItem(o.getString("title"), o.getString("url"))
            }
        }.getOrDefault(defaultBookmarks())
    }

    private fun saveBookmarks(list: List<BookmarkItem>) {
        val arr = JSONArray()
        list.forEach { b ->
            arr.put(JSONObject().apply {
                put("title", b.title)
                put("url", b.url)
            })
        }
        prefs.edit().putString("bookmarks_json", arr.toString()).apply()
    }

    fun setSystemDark(isDark: Boolean) {
        _uiState.update { it.copy(systemDark = isDark) }
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString("theme_mode", mode.name).apply()
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun toggleQuickTheme() {
        val next = if (_uiState.value.isDarkTheme) ThemeMode.LIGHT else ThemeMode.DARK
        setThemeMode(next)
    }

    fun setSearchEngine(engine: SearchEngine) {
        prefs.edit().putString("search_engine", engine.key).apply()
        _uiState.update { it.copy(searchEngine = engine) }
    }

    fun setUserAgentProfile(profile: UserAgentProfile) {
        prefs.edit().putString("ua_profile", profile.name).apply()
        _uiState.update { it.copy(uaProfile = profile) }
        val activeWv = webViews[_uiState.value.activeTabId]
        activeWv?.settings?.userAgentString = profile.ua
        activeWv?.reload()
    }

    fun setAdblockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("adblock", enabled).apply()
        _uiState.update { it.copy(adblockEnabled = enabled) }
    }

    fun setYoutubeHwAccel(enabled: Boolean) {
        prefs.edit().putBoolean("yt_hw_accel", enabled).apply()
        _uiState.update { it.copy(youtubeHwAccel = enabled) }
    }

    fun setOverlay(overlay: BrowserOverlay) {
        if (overlay == BrowserOverlay.SETTINGS) {
            refreshAccountStatus()
        } else if (overlay == BrowserOverlay.EXTENSIONS) {
            refreshExtensions()
        }
        _uiState.update { it.copy(activeOverlay = overlay) }
    }

    fun dismissStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun openExtensionPopup(ext: ExtensionInfo) {
        val popup = ext.popupPath ?: return
        val file = File(ext.rootDir, popup)
        if (file.exists()) {
            _uiState.update { it.copy(activePopupUrl = "file://${file.absolutePath}") }
        }
    }

    fun closeExtensionPopup() {
        _uiState.update { it.copy(activePopupUrl = null) }
    }

    fun navigateActiveTab(rawInput: String) {
        val resolved = RustCore.resolveInput(rawInput, _uiState.value.searchEngine.key)
        val tabId = _uiState.value.activeTabId
        _uiState.update { state ->
            state.copy(
                activeOverlay = BrowserOverlay.NONE,
                tabs = state.tabs.map { if (it.id == tabId) it.copy(url = resolved) else it }
            )
        }
        webViews[tabId]?.loadUrl(resolved)
    }

    fun newTab(url: String? = null, isIncognito: Boolean = false) {
        val targetUrl = url ?: _uiState.value.searchEngine.homeUrl
        val id = "tab-${UUID.randomUUID().toString().take(8)}"
        val tab = BrowserTab(
            id = id,
            title = if (isIncognito) "Privada" else "Nueva pestaña",
            url = targetUrl,
            isIncognito = isIncognito
        )
        _uiState.update {
            it.copy(
                tabs = it.tabs + tab,
                activeTabId = id,
                activeOverlay = BrowserOverlay.NONE
            )
        }
    }

    fun selectTab(tabId: String) {
        _uiState.update { it.copy(activeTabId = tabId, activeOverlay = BrowserOverlay.NONE) }
    }

    fun closeTab(tabId: String) {
        val wv = webViews.remove(tabId)
        wv?.stopLoading()
        wv?.destroy()

        _uiState.update { state ->
            val remaining = state.tabs.filterNot { it.id == tabId }
            if (remaining.isEmpty()) {
                val fresh = BrowserTab(
                    id = "tab-${UUID.randomUUID().toString().take(8)}",
                    title = state.searchEngine.label,
                    url = state.searchEngine.homeUrl
                )
                state.copy(tabs = listOf(fresh), activeTabId = fresh.id)
            } else {
                val nextActive = if (state.activeTabId == tabId) remaining.last().id else state.activeTabId
                state.copy(tabs = remaining, activeTabId = nextActive)
            }
        }
    }

    fun toggleDesktopForActiveTab() {
        val tab = _uiState.value.activeTab
        val nextDesktop = !tab.isDesktop
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { if (it.id == tab.id) it.copy(isDesktop = nextDesktop) else it }
            )
        }
        val wv = webViews[tab.id]
        if (wv != null) {
            wv.settings.userAgentString = if (nextDesktop) {
                UserAgentProfile.EDGE_DESKTOP.ua
            } else {
                _uiState.value.uaProfile.ua
            }
            wv.reload()
        }
    }

    fun updateTabProgress(
        tabId: String,
        url: String? = null,
        title: String? = null,
        progress: Int? = null,
        isLoading: Boolean? = null,
        canGoBack: Boolean? = null,
        canGoForward: Boolean? = null
    ) {
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { t ->
                    if (t.id == tabId) {
                        t.copy(
                            url = url ?: t.url,
                            title = title?.takeIf { it.isNotBlank() } ?: t.title,
                            progress = progress ?: t.progress,
                            isLoading = isLoading ?: t.isLoading,
                            canGoBack = canGoBack ?: t.canGoBack,
                            canGoForward = canGoForward ?: t.canGoForward
                        )
                    } else t
                }
            )
        }
    }

    fun recordHistory(title: String, url: String, isIncognito: Boolean) {
        if (isIncognito || url.startsWith("about:") || url.startsWith("file:")) return
        _uiState.update { state ->
            val clean = state.history.filterNot { it.url == url }.take(99)
            state.copy(history = listOf(HistoryItem(title.ifBlank { url }, url, System.currentTimeMillis())) + clean)
        }
    }

    fun clearHistory() {
        _uiState.update { it.copy(history = emptyList(), statusMessage = "Historial limpiado.") }
    }

    fun toggleBookmarkCurrent() {
        val tab = _uiState.value.activeTab
        val existing = _uiState.value.bookmarks.any { it.url == tab.url }
        val next = if (existing) {
            _uiState.value.bookmarks.filterNot { it.url == tab.url }
        } else {
            listOf(BookmarkItem(tab.title.ifBlank { tab.url }, tab.url)) + _uiState.value.bookmarks
        }
        saveBookmarks(next)
        _uiState.update {
            it.copy(
                bookmarks = next,
                statusMessage = if (existing) "Marcador eliminado." else "Guardado en marcadores."
            )
        }
    }

    fun refreshExtensions() {
        viewModelScope.launch(Dispatchers.IO) {
            val json = RustCore.listExtensions(extensionsDir.absolutePath)
            val arr = JSONArray(json)
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val permsArr = o.optJSONArray("permissions") ?: JSONArray()
                val perms = (0 until permsArr.length()).map { p -> permsArr.getString(p) }
                ExtensionInfo(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    version = o.optString("version"),
                    description = o.optString("description"),
                    manifestVersion = o.optInt("manifest_version", 3),
                    enabled = o.optBoolean("enabled", true),
                    permissions = perms,
                    contentScriptCount = o.optInt("content_script_count", 0),
                    popupPath = if (o.isNull("popup_path")) null else o.optString("popup_path"),
                    rootDir = o.optString("root_dir")
                )
            }
            _uiState.update { it.copy(extensions = list) }
        }
    }

    fun installExtensionBytes(bytes: ByteArray) {
        viewModelScope.launch(Dispatchers.IO) {
            val resJson = RustCore.installExtension(extensionsDir.absolutePath, bytes)
            val obj = JSONObject(resJson)
            val msg = if (obj.optBoolean("ok")) {
                val ext = obj.getJSONObject("extension")
                "Extensión '${ext.optString("name")}' instalada con Rust."
            } else {
                obj.optString("error", "No se pudo instalar la extensión.")
            }
            refreshExtensions()
            _uiState.update { it.copy(statusMessage = msg) }
        }
    }

    fun installExtensionFromUrl(url: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.instanceFollowRedirects = true
                conn.setRequestProperty("User-Agent", UserAgentProfile.CHROME_DESKTOP.ua)
                conn.inputStream.use { it.readBytes() }
            }.onSuccess { bytes ->
                installExtensionBytes(bytes)
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = "Error descargando extensión: ${err.message}") }
            }
        }
    }

    fun toggleExtension(id: String, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            RustCore.setExtensionEnabled(extensionsDir.absolutePath, id, enabled)
            refreshExtensions()
        }
    }

    fun removeExtension(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            RustCore.removeExtension(extensionsDir.absolutePath, id)
            refreshExtensions()
        }
    }

    fun refreshAccountStatus() {
        val cm = CookieManager.getInstance()
        val googleCookie = cm.getCookie("https://accounts.google.com").orEmpty()
        val msCookie = cm.getCookie("https://login.live.com").orEmpty() +
            cm.getCookie("https://rewards.bing.com").orEmpty()

        val googleSigned = googleCookie.contains("SID=") || googleCookie.contains("SAPISID=")
        val msSigned = msCookie.contains("MSPAuth=") ||
            msCookie.contains("WLSSC=") ||
            msCookie.contains("MUID=") && msCookie.contains("ANON=")

        _uiState.update {
            it.copy(accountStatus = AccountStatus(googleSignedIn = googleSigned, microsoftSignedIn = msSigned))
        }
    }

    fun goBack() {
        webViews[_uiState.value.activeTabId]?.let { wv ->
            if (wv.canGoBack()) wv.goBack()
        }
    }

    fun goForward() {
        webViews[_uiState.value.activeTabId]?.let { wv ->
            if (wv.canGoForward()) wv.goForward()
        }
    }

    fun reload() {
        webViews[_uiState.value.activeTabId]?.reload()
    }
}
