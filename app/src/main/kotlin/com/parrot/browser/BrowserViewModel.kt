package com.parrot.browser

import android.app.Activity
import android.app.Application
import android.app.DownloadManager
import android.app.role.RoleManager
import android.os.Environment
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import java.net.URLDecoder
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.os.Bundle
import java.net.URLEncoder
import java.util.Locale
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.util.Base64
import java.io.ByteArrayOutputStream
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.provider.Settings
import android.view.PixelCopy
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    val abMode: Int = 1,
    val abEngineNetwork: Boolean = true,
    val abEngineYtSkip: Boolean = true,
    val abEngineDom: Boolean = true,
    val abEnginePlayerStrip: Boolean = true,
    val abEnginePopups: Boolean = true,
    val abWhitelist: List<String> = emptyList(),
    val abBlockedCount: Long = 0L,
    val homeThemeId: String = "default",
    val homeBgMode: String = "aurora",
    val homeBgImagePath: String = "",
    val homeBgMediaUrl: String = "",
    val homeBgMediaType: String = "",
    val homeBgResolvedVideoUrl: String = "",
    val homeBgResolvedUa: String = "",
    val homeBgMuted: Boolean = true,
    val homeBgOrientationHint: String? = null,
    val themeFrameColorHex: Long = 0L,
    val pinnedSites: List<BookmarkItem> = defaultBookmarks(),
    val homeFavicons: Map<String, ImageBitmap> = emptyMap(),
    val youtubeHwAccel: Boolean = true,
    val backgroundPlaybackEnabled: Boolean = true,
    val autoPipOnLeave: Boolean = true,
    val isInPipMode: Boolean = false,
    val isFullscreenMode: Boolean = false,
    val isPipPlaying: Boolean = false,
    val hasActiveMedia: Boolean = false,
    val isMediaMuted: Boolean = false,
    val isRepeatEnabled: Boolean = false,
    val developerMode: Boolean = false,
    val textZoom: Int = 100,
    val blockThirdPartyCookies: Boolean = false,
    val doNotTrack: Boolean = true,
    val findBarVisible: Boolean = false,
    val findQuery: String = "",
    val findCurrentMatch: Int = 0,
    val findTotalMatches: Int = 0,
    val readerArticle: ReaderArticle? = null,
    val tabs: List<BrowserTab> = listOf(
        BrowserTab(id = "tab-1", title = "Inicio", url = "parrot://newtab")
    ),
    val closedTabs: List<BrowserTab> = emptyList(),
    val activeTabId: String = "tab-1",
    val tabPreviews: Map<String, ImageBitmap> = emptyMap(),
    val activeOverlay: BrowserOverlay = BrowserOverlay.NONE,
    val extensions: List<ExtensionInfo> = emptyList(),
    val bookmarks: List<BookmarkItem> = defaultBookmarks(),
    val history: List<HistoryItem> = emptyList(),
    val downloads: List<DownloadEntry> = emptyList(),
    val credentials: List<SavedCredential> = emptyList(),
    val accountStatus: AccountStatus = AccountStatus(),
    val statusMessage: String? = null,
    val activePopupExt: ExtensionInfo? = null,
    val availableUpdate: AppUpdateInfo? = null,
    val updateDownloadProgress: Int? = null,
    val updateDismissed: Boolean = false,
    val isDefaultBrowser: Boolean = false,
    val defaultBrowserPromptDismissed: Boolean = false,
    val showDefaultExtIcon: Boolean = true,
    val homeStyle: String = "chrome",
    val ytDownloadSheetVisible: Boolean = false,
    val ytDownloadLoading: Boolean = false,
    val ytDownloadTitle: String = "",
    val ytDownloadUrl: String = "",
    val ytAudioOptions: List<Pair<String, String>> = emptyList(),
    val ytVideoOptions: List<Pair<String, String>> = emptyList(),
    val ytDownloadError: String? = null,
    val activeDownload: ActiveDownloadState? = null,
    val activeDownloadPopupVisible: Boolean = false,
    val rewardsAutoEnabled: Boolean = false,
    val rewardsDailyNotifEnabled: Boolean = true,
    val rewardsMobileSearches: Int = 20,
    val rewardsDesktopSearches: Int = 10,
    val rewardsDelaySeconds: Int = 8,
    val rewardsRunningProgress: String? = null,
    val readingList: List<ReadingListItem> = emptyList(),
    val collections: List<CollectionGroup> = emptyList(),
    val profiles: List<UserProfile> = defaultProfiles(),
    val activeProfileId: String = "default",
    val startupMode: String = "new_tab",
    val isReadingAloud: Boolean = false,
    val siteInfoSheetVisible: Boolean = false,
    val qrDialogUrl: String? = null,
    val qrBitmap: ImageBitmap? = null,
    val remoteControlEnabled: Boolean = false,
    val remoteAccount: String = "",
    val remoteDevices: List<RemoteDesktopDevice> = emptyList(),
    val remoteScanning: Boolean = false,
    val connectedRemoteDevice: RemoteDesktopDevice? = null,
    val remotePin: String = "",
    val remotePinPromptDevice: RemoteDesktopDevice? = null,
    val remoteStatus: RemotePlayerStatus = RemotePlayerStatus(),
    val remoteThumbBitmap: ImageBitmap? = null,
    val remoteResultThumbs: Map<String, ImageBitmap> = emptyMap(),
    val remoteSearching: Boolean = false,
    val longPressTarget: LongPressContextTarget? = null,
    val externalAppPrompt: ExternalAppPrompt? = null,
    val sariMessages: List<SariChatMessage> = emptyList(),
    val sariThreads: List<SariChatThread> = emptyList(),
    val sariActiveThreadId: String = "",
    val sariAttachments: List<SariAttachment> = emptyList(),
    val sariLoading: Boolean = false,
    val sariStatus: String = "En línea",
    val sariLiveSteps: List<SariWorkStep> = emptyList(),
    val sariEtaSecs: Int = 0,
    val sariWorkStartedMs: Long = 0L,
    val sariPersona: String = "femenina",
    val sariCallActive: Boolean = false,
    val sariCallMinimized: Boolean = false,
    val sariStudyMode: Boolean = false,
    val sariCallSubtitle: String = "Escuchándote... habla con naturalidad",
    val sariMicActive: Boolean = false,
    val sariSpeaking: Boolean = false,
    val sariVoiceRms: Float = 0f,
    val sariPartialTranscript: String = "",
    val sariCameraPreview: ImageBitmap? = null,
    val sariCameraDataUrl: String? = null,
    val discordActivityEnabled: Boolean = true,
    val discordWebhookUrl: String = "",
    val listenRoomCode: String = "",
    val listenRoomRole: String = "",
    val listenRoomStatus: String = "",
    val listenJoinRequests: List<ListenJoinRequest> = emptyList(),
    val omniboxSearchSuggestions: List<String> = emptyList()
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

private fun defaultProfiles(): List<UserProfile> = listOf(
    UserProfile(id = "default", name = "Principal", email = "", provider = "local", avatarColorHex = 0xFF3A6B88, syncEnabled = false)
)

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
    private val hibernatedTabBundles = HashMap<String, Bundle>()
    private val hibernatedTabScrollY = HashMap<String, Int>()
    private val tabLruOrder = LinkedHashSet<String>()
    @Volatile private var activeMediaTabId: String = ""

    private var lastAutoUpdateCheckMs: Long = 0L
    private var rewardsJob: Job? = null
    private var tts: TextToSpeech? = null
    private var ttsReady: Boolean = false
    private var sariMediaPlayer: MediaPlayer? = null
    private var sariVadSession: SariVoiceEngine.ContinuousVadSession? = null
    private var sariAutoSendVoice: Boolean = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private var remotePollJob: Job? = null
    private var lastRemoteThumbUrl: String = ""
    private var listenRoomJob: Job? = null
    private var lastListenSyncUrl: String = ""
    private var lastDiscordWebhookTitle: String = ""
    private val pausedDownloadIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val cancelledDownloadIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val dismissedExternalAppHosts = mutableSetOf<String>()
    private val cachedBrowserPackages: Set<String> by lazy {
        val pm = getApplication<Application>().packageManager
        val dummy = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.example.com"))
        pm.queryIntentActivities(dummy, PackageManager.MATCH_DEFAULT_ONLY)
            .mapNotNull { it.activityInfo?.packageName }
            .toSet()
    }

    init {
        installBundledAdDockIfNeeded(application)
        ParrotMusicServer.start(application) { title, artist, url, platform, thumbnail, playing ->
            if (title.isNotBlank()) {
                val sub = if (artist.isNotBlank()) "$artist · $platform" else platform
                lastIntegratedMusicTitle = title
                lastIntegratedMusicSubtitle = sub
                lastIntegratedMusicArtwork = thumbnail
                lastIntegratedMusicUrl = url
                _uiState.update { it.copy(hasActiveMedia = true, isPipPlaying = playing) }
                val s = _uiState.value
                if (s.backgroundPlaybackEnabled) {
                    ParrotMediaService.update(
                        context = application,
                        title = title,
                        isPlaying = playing,
                        isMuted = s.isMediaMuted,
                        isRepeat = s.isRepeatEnabled,
                        artworkUrl = thumbnail,
                        subtitle = sub
                    )
                }
                val wh = s.discordWebhookUrl
                if (playing && wh.isNotBlank()) {
                    viewModelScope.launch(Dispatchers.IO) {
                        ParrotDiscordListenSync.postDiscordWebhookActivity(wh, title, platform, url, s.listenRoomCode)
                    }
                }
            }
        }
        refreshExtensions()
        refreshAccountStatus()
        refreshDefaultBrowserStatus()
        _uiState.update {
            val savedStartup = prefs.getString("startup_mode", "new_tab") ?: "new_tab"
            val restoredTabs = if (savedStartup == "continue") loadSavedSessionTabs() else emptyList()
            it.copy(
                defaultBrowserPromptDismissed = prefs.getBoolean("default_browser_prompt_dismissed", false),
                showDefaultExtIcon = prefs.getBoolean("show_default_ext_toolbar_icon", true),
                homeStyle = prefs.getString("home_style", "chrome") ?: "chrome",
                startupMode = savedStartup,
                readingList = loadReadingList(),
                collections = loadCollections(),
                profiles = loadProfiles(),
                activeProfileId = prefs.getString("active_profile_id", "default") ?: "default",
                remoteControlEnabled = prefs.getBoolean("remote_control_enabled", false),
                remoteAccount = prefs.getString("remote_account", "") ?: "",
                sariPersona = prefs.getString("sari_persona", "femenina") ?: "femenina",
                sariThreads = loadSariThreads(),
                discordActivityEnabled = prefs.getBoolean("discord_activity_enabled", true),
                discordWebhookUrl = prefs.getString("discord_webhook_url", "") ?: "",
                downloads = loadSavedDownloads(),
                tabs = if (restoredTabs.isNotEmpty()) restoredTabs else it.tabs,
                activeTabId = if (restoredTabs.isNotEmpty()) restoredTabs.first().id else it.activeTabId
            )
        }
        checkForUpdates(manual = false)
        ParrotExtBridge.initYtDlAsync(application)
        loadHomeFavicons()
        if (_uiState.value.homeBgMode == "media" && _uiState.value.homeBgMediaType == "youtube" && _uiState.value.homeBgMediaUrl.isNotBlank()) {
            setHomeBgFromUrl(_uiState.value.homeBgMediaUrl)
        }
        RewardsReminderReceiver.scheduleDaily(application, _uiState.value.rewardsDailyNotifEnabled)
    }

    fun refreshDefaultBrowserStatus() {
        val app = getApplication<Application>()
        val isDefault = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = app.getSystemService(RoleManager::class.java)
                roleManager?.isRoleHeld(RoleManager.ROLE_BROWSER) == true
            } else {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"))
                val resolved = app.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
                resolved?.activityInfo?.packageName == app.packageName
            }
        }.getOrDefault(false)
        _uiState.update { it.copy(isDefaultBrowser = isDefault) }
    }

    fun createDefaultBrowserIntent(): Intent {
        val app = getApplication<Application>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = app.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_BROWSER)) {
                return roleManager.createRequestRoleIntent(RoleManager.ROLE_BROWSER)
            }
        }
        return Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
    }

    fun dismissDefaultBrowserPrompt() {
        prefs.edit().putBoolean("default_browser_prompt_dismissed", true).apply()
        _uiState.update { it.copy(defaultBrowserPromptDismissed = true) }
    }

    fun checkForUpdatesIfStale() {
        val now = System.currentTimeMillis()
        if (_uiState.value.availableUpdate == null && now - lastAutoUpdateCheckMs > 120_000L) {
            checkForUpdates(manual = false)
        }
    }

    fun currentAppVersionName(): String {
        val app = getApplication<Application>()
        return runCatching {
            app.packageManager.getPackageInfo(app.packageName, 0).versionName ?: "1.0.0"
        }.getOrDefault("1.0.0")
    }

    fun checkForUpdates(manual: Boolean = false) {
        lastAutoUpdateCheckMs = System.currentTimeMillis()
        viewModelScope.launch(Dispatchers.IO) {
            var attempt = 0
            while (attempt < 2) {
                val outcome = runCatching {
                    val conn = URL("https://api.github.com/repos/TRYN28/Parrot/releases/latest")
                        .openConnection() as HttpURLConnection
                    conn.connectTimeout = 10000
                    conn.readTimeout = 10000
                    conn.setRequestProperty("Accept", "application/vnd.github+json")
                    conn.setRequestProperty("User-Agent", "Parrot-Android-Updater")
                    if (conn.responseCode !in 200..299) {
                        error("HTTP ${conn.responseCode}")
                    }
                    val text = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(text)
                    val tag = json.optString("tag_name").trim().removePrefix("v")
                    val body = json.optString("body", "")
                    val assets = json.optJSONArray("assets") ?: JSONArray()
                    var apkUrl = ""
                    for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        val dl = a.optString("browser_download_url")
                        if (dl.endsWith(".apk", ignoreCase = true)) {
                            apkUrl = dl
                            break
                        }
                    }
                    Triple(tag, body, apkUrl)
                }

                if (outcome.isSuccess) {
                    val (remoteVer, notes, apkUrl) = outcome.getOrThrow()
                    val localVer = currentAppVersionName()
                    if (apkUrl.isNotBlank() && isRemoteNewer(remoteVer, localVer)) {
                        _uiState.update {
                            it.copy(
                                availableUpdate = AppUpdateInfo(remoteVer, notes, apkUrl),
                                updateDismissed = false
                            )
                        }
                    } else if (manual) {
                        _uiState.update {
                            it.copy(statusMessage = "Parrot ya está actualizado (v$localVer).")
                        }
                    }
                    return@launch
                } else {
                    attempt++
                    if (!manual && attempt < 2) {
                        kotlinx.coroutines.delay(3000)
                    } else if (manual) {
                        _uiState.update {
                            it.copy(statusMessage = "No se pudo comprobar actualizaciones ahora.")
                        }
                        return@launch
                    }
                }
            }
        }
    }

    private fun isRemoteNewer(remote: String, local: String): Boolean {
        val rParts = remote.split(".").map { it.toIntOrNull() ?: 0 }
        val lParts = local.split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }

    fun dismissUpdateBanner() {
        _uiState.update { it.copy(updateDismissed = true) }
    }

    fun downloadAndInstallUpdate() {
        val update = _uiState.value.availableUpdate ?: return
        val app = getApplication<Application>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !app.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${app.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            app.startActivity(permIntent)
            _uiState.update {
                it.copy(statusMessage = "Activa 'Permitir desde esta fuente' y vuelve a tocar Instalar.")
            }
            return
        }

        if (_uiState.value.updateDownloadProgress != null) return

        ParrotDownloadService.downloadScope.launch {
            _uiState.update { it.copy(updateDownloadProgress = 0) }
            val notifTitle = "Actualizando Parrot v${update.version}"
            ParrotDownloadService.beginTask(app, notifTitle, "Conectando...", 0)
            try {
                runCatching {
                    val updatesDir = File(app.cacheDir, "updates").apply { mkdirs() }
                    val apkFile = File(updatesDir, "Parrot-update.apk")
                    if (apkFile.exists()) apkFile.delete()

                    val conn = URL(update.apkUrl).openConnection() as HttpURLConnection
                    conn.instanceFollowRedirects = true
                    conn.connectTimeout = 20000
                    conn.readTimeout = 45000
                    val total = conn.contentLengthLong.coerceAtLeast(1L)

                    conn.inputStream.use { input ->
                        apkFile.outputStream().use { output ->
                            val buf = ByteArray(32 * 1024)
                            var downloaded = 0L
                            var read: Int
                            while (input.read(buf).also { read = it } != -1) {
                                output.write(buf, 0, read)
                                downloaded += read
                                val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                                _uiState.update { it.copy(updateDownloadProgress = pct) }
                                ParrotDownloadService.updateProgress(
                                    app,
                                    notifTitle,
                                    "$pct% · ${formatBytes(downloaded)} de ${formatBytes(total)}",
                                    pct
                                )
                            }
                        }
                    }
                    apkFile
                }.onSuccess { apkFile ->
                    _uiState.update { it.copy(updateDownloadProgress = null) }
                    val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", apkFile)
                    val installIntent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    ParrotDownloadService.notifyCompleted(
                        app,
                        "Parrot v${update.version} listo para instalar",
                        "Toca aquí para instalar la actualización",
                        installIntent
                    )
                    runCatching { app.startActivity(installIntent) }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            updateDownloadProgress = null,
                            statusMessage = "Error descargando actualización: ${err.message}"
                        )
                    }
                }
            } finally {
                ParrotDownloadService.endTask(app)
            }
        }
    }

    private fun installBundledAdDockIfNeeded(app: Application) {
        // Ad blocking is now 100% native inside Parrot (5 engines) — remove legacy bundled extension if present.
        val targetDir = File(extensionsDir, "addocks_ext")
        if (targetDir.exists()) {
            runCatching { targetDir.deleteRecursively() }
        }
    }

    fun setAbMode(mode: Int) {
        val m = mode.coerceIn(1, 5)
        prefs.edit().putInt("ab_mode", m).apply()
        _uiState.update { it.copy(abMode = m) }
        reload()
    }

    fun setAbEngine(engine: String, enabled: Boolean) {
        prefs.edit().putBoolean("ab_eng_$engine", enabled).apply()
        _uiState.update { st ->
            when (engine) {
                "network" -> st.copy(abEngineNetwork = enabled)
                "yt_skip" -> st.copy(abEngineYtSkip = enabled)
                "dom" -> st.copy(abEngineDom = enabled)
                "player" -> st.copy(abEnginePlayerStrip = enabled)
                "popups" -> st.copy(abEnginePopups = enabled)
                else -> st
            }
        }
    }

    fun toggleAbWhitelistForActiveTab() {
        val host = runCatching { Uri.parse(_uiState.value.activeTab.url).host.orEmpty().lowercase() }.getOrDefault("")
        if (host.isBlank()) return
        val cur = _uiState.value.abWhitelist
        val next = if (cur.contains(host)) cur.filterNot { it == host } else cur + host
        prefs.edit().putString("ab_whitelist", next.joinToString(",")).apply()
        _uiState.update { it.copy(abWhitelist = next) }
        reload()
    }

    fun recordAdBlocked(count: Int) {
        if (count <= 0) return
        _uiState.update { it.copy(abBlockedCount = it.abBlockedCount + count) }
    }

    fun onSpaNavigationChanged(url: String, title: String) {
        val clean = url.trim()
        if (clean.isBlank()) return
        val activeId = _uiState.value.activeTabId
        updateTabProgress(tabId = activeId, url = clean, title = title.ifBlank { clean })
    }

    fun openVideoDownloadForUrl(url: String) {
        val clean = url.trim().ifBlank { _uiState.value.activeTab.url }
        val activeId = _uiState.value.activeTabId
        updateTabProgress(tabId = activeId, url = clean)
        openYouTubeDownloadSheet(clean)
    }

    fun setHomeTheme(themeId: String, frameHex: Long) {
        prefs.edit()
            .putString("home_theme_id", themeId)
            .putLong("theme_frame_hex", frameHex)
            .apply()
        _uiState.update { it.copy(homeThemeId = themeId, themeFrameColorHex = frameHex) }
    }

    fun setHomeBgMode(mode: String) {
        prefs.edit().putString("home_bg_mode", mode).apply()
        _uiState.update { it.copy(homeBgMode = mode, homeBgOrientationHint = null) }
    }

    fun setHomeBgMuted(muted: Boolean) {
        prefs.edit().putBoolean("home_bg_muted", muted).apply()
        _uiState.update { it.copy(homeBgMuted = muted) }
    }

    private fun extractDominantThemeColorHex(bmp: Bitmap): Long {
        val scaled = Bitmap.createScaledBitmap(bmp, 16, 16, true)
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var cnt = 0L
        for (y in 0 until 16) {
            for (x in 0 until 16) {
                val p = scaled.getPixel(x, y)
                val a = (p ushr 24) and 0xFF
                if (a < 40) continue
                rSum += (p ushr 16) and 0xFF
                gSum += (p ushr 8) and 0xFF
                bSum += p and 0xFF
                cnt++
            }
        }
        if (cnt == 0L) return 0xFF1A222B
        val r = ((rSum / cnt) * 0.30 + 16).toInt().coerceIn(14, 95)
        val g = ((gSum / cnt) * 0.30 + 16).toInt().coerceIn(14, 95)
        val b = ((bSum / cnt) * 0.30 + 18).toInt().coerceIn(16, 105)
        return (0xFFL shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
    }

    fun setHomeBgFromUrl(rawUrl: String) {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return
        val norm = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "https://$trimmed"
        val low = norm.lowercase()
        val mType = when {
            low.contains("youtube.com/watch") || low.contains("youtu.be/") || low.contains("youtube.com/shorts/") -> "youtube"
            low.endsWith(".mp4") || low.endsWith(".webm") || low.endsWith(".mov") || low.contains(".mp4?") || low.contains(".webm?") -> "video"
            low.endsWith(".gif") || low.endsWith(".png") || low.endsWith(".jpg") || low.endsWith(".jpeg") || low.endsWith(".webp") || low.contains(".gif?") || low.contains(".webp?") -> "image"
            else -> "web"
        }
        val hint = if (mType == "youtube" && !low.contains("/shorts/")) {
            "Este enlace de YouTube es horizontal. En Android se recomienda un enlace vertical (ej. Shorts) para mejor ajuste."
        } else null
        prefs.edit()
            .putString("home_bg_mode", "media")
            .putString("home_bg_media_url", norm)
            .putString("home_bg_media_type", mType)
            .apply()
        _uiState.update {
            it.copy(
                homeBgMode = "media",
                homeBgMediaUrl = norm,
                homeBgMediaType = mType,
                homeBgResolvedVideoUrl = if (mType == "video") norm else "",
                homeBgResolvedUa = "",
                homeBgOrientationHint = hint
            )
        }
        // Resolve direct YouTube video stream (avoids embed Error 150/153) + auto-detect dominant color
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                var ytId = ""
                if (mType == "youtube") {
                    val uri = Uri.parse(norm)
                    ytId = when {
                        uri.host?.contains("youtu.be") == true -> uri.pathSegments.firstOrNull()
                        uri.path?.contains("/shorts/") == true -> uri.pathSegments.getOrNull(1)
                        else -> uri.getQueryParameter("v")
                    }.orEmpty()
                    if (ytId.isNotBlank()) {
                        val resolved = ParrotExtBridge.resolveDirectYouTubeVideoStream(ytId)
                        if (resolved != null) {
                            _uiState.update {
                                it.copy(homeBgResolvedVideoUrl = resolved.first, homeBgResolvedUa = resolved.second)
                            }
                        }
                    }
                }
                val sampleUrl = if (mType == "youtube" && ytId.isNotBlank()) {
                    "https://i.ytimg.com/vi/$ytId/hqdefault.jpg"
                } else if (mType == "image") norm else ""
                if (sampleUrl.isNotBlank()) {
                    val conn = URL(sampleUrl).openConnection() as HttpURLConnection
                    conn.connectTimeout = 7000
                    conn.readTimeout = 7000
                    if (conn.responseCode in 200..299) {
                        val bmp = conn.inputStream.use { BitmapFactory.decodeStream(it) }
                        if (bmp != null) {
                            val frameHex = extractDominantThemeColorHex(bmp)
                            val imgHint = if (mType == "image" && bmp.width > bmp.height * 1.15f) {
                                "Esta imagen/GIF es horizontal. En Android se recomienda un fondo vertical para mejor ajuste."
                            } else hint
                            setHomeTheme("auto_wallpaper", frameHex)
                            _uiState.update { it.copy(homeBgOrientationHint = imgHint) }
                        }
                    }
                }
            }
        }
    }

    fun setHomeBgImageFromUri(uri: Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val mime = app.contentResolver.getType(uri).orEmpty().lowercase()
                val isVideo = mime.startsWith("video/")
                val ext = when {
                    mime.contains("mp4") -> "mp4"
                    mime.contains("webm") -> "webm"
                    mime.contains("gif") -> "gif"
                    mime.contains("webp") -> "webp"
                    mime.contains("png") -> "png"
                    isVideo -> "mp4"
                    else -> "jpg"
                }
                app.filesDir.listFiles()?.filter { it.name.startsWith("home_bg_media.") }?.forEach { it.delete() }
                val dest = File(app.filesDir, "home_bg_media.$ext")
                app.contentResolver.openInputStream(uri)?.use { inp ->
                    dest.outputStream().use { out -> inp.copyTo(out) }
                }
                var hint: String? = null
                var autoFrameHex: Long? = null
                if (isVideo) {
                    val mmr = android.media.MediaMetadataRetriever()
                    runCatching {
                        mmr.setDataSource(dest.absolutePath)
                        val w = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                        val h = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                        val rot = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                        val effW = if (rot == 90 || rot == 270) h else w
                        val effH = if (rot == 90 || rot == 270) w else h
                        if (effW > effH && effW > 0 && effH > 0) {
                            hint = "Este video es horizontal. En Android se recomienda subir un video vertical para mejor ajuste."
                        }
                        val frame = mmr.getFrameAtTime(0)
                        if (frame != null) {
                            autoFrameHex = extractDominantThemeColorHex(frame)
                        }
                    }
                    runCatching { mmr.release() }
                } else {
                    val bmp = BitmapFactory.decodeFile(dest.absolutePath)
                    if (bmp != null) {
                        if (bmp.width > bmp.height * 1.15f) {
                            hint = "Esta imagen/GIF es horizontal. En Android se recomienda formato vertical para mejor ajuste."
                        }
                        autoFrameHex = extractDominantThemeColorHex(bmp)
                    }
                }
                val fileUrl = "file://${dest.absolutePath}?t=${System.currentTimeMillis()}"
                val mType = if (isVideo) "video" else "image"
                prefs.edit()
                    .putString("home_bg_image_path", dest.absolutePath)
                    .putString("home_bg_media_url", fileUrl)
                    .putString("home_bg_media_type", mType)
                    .putString("home_bg_mode", "media")
                    .apply()
                if (autoFrameHex != null) {
                    setHomeTheme("auto_wallpaper", autoFrameHex!!)
                }
                _uiState.update {
                    it.copy(
                        homeBgImagePath = dest.absolutePath,
                        homeBgMediaUrl = fileUrl,
                        homeBgMediaType = mType,
                        homeBgResolvedVideoUrl = if (isVideo) dest.absolutePath else "",
                        homeBgResolvedUa = "",
                        homeBgMode = "media",
                        homeBgOrientationHint = hint
                    )
                }
            }
        }
    }

    fun pinHomeSite(title: String, rawUrl: String) {
        val cleanUrl = rawUrl.trim().let { if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it" }
        val cleanTitle = title.trim().ifBlank { runCatching { Uri.parse(cleanUrl).host?.removePrefix("www.") ?: cleanUrl }.getOrDefault(cleanUrl) }
        val cur = _uiState.value.pinnedSites.filterNot { it.url.equals(cleanUrl, ignoreCase = true) }
        val next = cur + BookmarkItem(cleanTitle, cleanUrl)
        savePinnedSites(next)
        _uiState.update { it.copy(pinnedSites = next) }
        loadHomeFavicons()
    }

    fun unpinHomeSite(url: String) {
        val next = _uiState.value.pinnedSites.filterNot { it.url.equals(url, ignoreCase = true) }
        savePinnedSites(next)
        _uiState.update { it.copy(pinnedSites = next) }
    }

    private fun savePinnedSites(list: List<BookmarkItem>) {
        val arr = JSONArray()
        list.forEach { b ->
            arr.put(JSONObject().put("title", b.title).put("url", b.url))
        }
        prefs.edit().putString("pinned_sites_json", arr.toString()).apply()
    }

    private fun loadPinnedSites(): List<BookmarkItem> {
        val raw = prefs.getString("pinned_sites_json", null) ?: return defaultBookmarks()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                BookmarkItem(o.optString("title", "Sitio"), o.optString("url", "https://www.google.com"))
            }
        }.getOrDefault(defaultBookmarks()).ifEmpty { defaultBookmarks() }
    }

    fun loadHomeFavicons() {
        val domains = _uiState.value.pinnedSites.mapNotNull { site ->
            runCatching { Uri.parse(site.url).host.orEmpty() }.getOrNull()?.takeIf { it.isNotBlank() }
        }
        ensureFaviconsForDomains(domains)
    }

    fun ensureFaviconsForDomains(domains: List<String>) {
        domains.distinct().forEach { rawHost ->
            val host = rawHost.trim().lowercase()
            if (host.isBlank() || _uiState.value.homeFavicons.containsKey(host)) return@forEach
            viewModelScope.launch(Dispatchers.IO) {
                val bmp = runCatching {
                    val conn = URL("https://www.google.com/s2/favicons?domain=$host&sz=128")
                        .openConnection() as HttpURLConnection
                    conn.connectTimeout = 6000
                    conn.readTimeout = 6000
                    conn.setRequestProperty("User-Agent", "ParrotBrowser/2.8")
                    if (conn.responseCode in 200..299) {
                        conn.inputStream.use { BitmapFactory.decodeStream(it) }
                    } else null
                }.getOrNull()
                if (bmp != null) {
                    _uiState.update { st -> st.copy(homeFavicons = st.homeFavicons + (host to bmp.asImageBitmap())) }
                }
            }
        }
    }

    fun toggleFullscreenMode() {
        _uiState.update { it.copy(isFullscreenMode = !it.isFullscreenMode) }
    }

    fun setFullscreenMode(enabled: Boolean) {
        _uiState.update { it.copy(isFullscreenMode = enabled) }
    }

    private fun splitCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (c == '"') {
                if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                    cur.append('"')
                    i++
                } else {
                    inQuotes = !inQuotes
                }
            } else if (c == ',' && !inQuotes) {
                out.add(cur.toString())
                cur.setLength(0)
            } else {
                cur.append(c)
            }
            i++
        }
        out.add(cur.toString())
        return out
    }

    fun importPasswordsFromCsvUri(uri: Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val msg = runCatching {
                val text = app.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("No se pudo leer el archivo CSV.")
                val lines = text.lines().filter { it.isNotBlank() }
                if (lines.isEmpty()) error("El archivo CSV está vacío.")
                val headers = splitCsvLine(lines.first()).map { it.trim().trimStart('\uFEFF').lowercase() }
                val urlIdx = headers.indexOfFirst { it in listOf("url", "origin", "site") }
                val userIdx = headers.indexOfFirst { it in listOf("username", "user", "email", "login") }
                val passIdx = headers.indexOfFirst { it in listOf("password", "pass") }
                val nameIdx = headers.indexOfFirst { it in listOf("name", "title", "note") }
                if (userIdx < 0 || passIdx < 0) error("El CSV no contiene columnas 'username' y 'password'.")

                val existing = _uiState.value.credentials.toMutableList()
                var added = 0
                val domains = mutableListOf<String>()
                for (i in 1 until lines.size) {
                    val cols = splitCsvLine(lines[i])
                    val user = cols.getOrNull(userIdx)?.trim().orEmpty()
                    val pass = cols.getOrNull(passIdx).orEmpty()
                    if (user.isBlank() || pass.isBlank()) continue
                    val rawUrl = if (urlIdx >= 0) cols.getOrNull(urlIdx).orEmpty() else ""
                    val site = rawUrl.substringAfter("://").substringBefore("/").trim().lowercase()
                    if (site.isBlank()) continue
                    val note = if (nameIdx >= 0) cols.getOrNull(nameIdx)?.trim().orEmpty() else ""
                    if (existing.none { it.site.equals(site, true) && it.username.equals(user, true) }) {
                        existing.add(SavedCredential(UUID.randomUUID().toString(), site, user, pass, note))
                        domains.add(site)
                        added++
                    }
                }
                saveCredentials(existing)
                _uiState.update { it.copy(credentials = existing) }
                ensureFaviconsForDomains(domains)
                "Se importaron $added contraseñas clasificadas por sitio web."
            }.getOrElse { it.message ?: "Error al importar el CSV." }
            _uiState.update { it.copy(statusMessage = msg) }
        }
    }

    fun importSessionCookiesFromUri(uri: Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val msg = runCatching {
                val raw = app.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("No se pudo leer el archivo.")
                val trimmed = raw.trim()
                val cm = CookieManager.getInstance()
                cm.setAcceptCookie(true)
                var added = 0
                val cookiesArr = when {
                    trimmed.startsWith("{") -> {
                        val obj = JSONObject(trimmed)
                        obj.optJSONArray("bookmarks")?.let { bArr ->
                            val curBms = _uiState.value.bookmarks.toMutableList()
                            for (i in 0 until bArr.length()) {
                                val b = bArr.getJSONObject(i)
                                val u = b.optString("url")
                                val t = b.optString("title", u)
                                if (u.startsWith("http") && curBms.none { it.url.equals(u, true) }) {
                                    curBms.add(BookmarkItem(t, u))
                                }
                            }
                            saveBookmarks(curBms)
                            _uiState.update { it.copy(bookmarks = curBms) }
                        }
                        obj.optJSONArray("cookies")
                    }
                    trimmed.startsWith("[") -> JSONArray(trimmed)
                    else -> null
                }
                if (cookiesArr != null) {
                    for (i in 0 until cookiesArr.length()) {
                        val c = cookiesArr.getJSONObject(i)
                        val name = c.optString("name").trim()
                        val value = c.optString("value")
                        val domain = c.optString("domain").trim()
                        val path = c.optString("path", "/").ifBlank { "/" }
                        val secure = c.optBoolean("secure", false)
                        val httpOnly = c.optBoolean("httpOnly", c.optBoolean("http_only", false))
                        if (name.isBlank() || domain.isBlank()) continue
                        val cleanHost = domain.trimStart('.')
                        val url = "${if (secure) "https" else "http"}://$cleanHost$path"
                        val sb = StringBuilder("$name=$value; Domain=$domain; Path=$path")
                        if (secure) sb.append("; Secure")
                        if (httpOnly) sb.append("; HttpOnly")
                        cm.setCookie(url, sb.toString())
                        added++
                    }
                } else {
                    // Netscape cookies.txt
                    trimmed.lines().forEach { line ->
                        val l = line.trim()
                        if (l.isEmpty() || (l.startsWith("#") && !l.startsWith("#HttpOnly_"))) return@forEach
                        val httpOnly = l.startsWith("#HttpOnly_")
                        val cols = l.removePrefix("#HttpOnly_").split('\t')
                        if (cols.size >= 7) {
                            val domain = cols[0].trim()
                            val path = cols[2].trim().ifBlank { "/" }
                            val secure = cols[3].trim().equals("TRUE", true)
                            val name = cols[5].trim()
                            val value = cols[6]
                            if (domain.isNotBlank() && name.isNotBlank()) {
                                val url = "${if (secure) "https" else "http"}://${domain.trimStart('.')}$path"
                                val sb = StringBuilder("$name=$value; Domain=$domain; Path=$path")
                                if (secure) sb.append("; Secure")
                                if (httpOnly) sb.append("; HttpOnly")
                                cm.setCookie(url, sb.toString())
                                added++
                            }
                        }
                    }
                }
                cm.flush()
                if (added == 0) error("No se encontraron cookies válidas (usa JSON o cookies.txt).")
                Handler(Looper.getMainLooper()).post { reload() }
                "Se importaron $added cookies de sesión en Parrot Android."
            }.getOrElse { it.message ?: "No se pudo importar las cookies." }
            _uiState.update { it.copy(statusMessage = msg) }
        }
    }

    fun exportSessionCookiesToUri(uri: Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val msg = runCatching {
                val st = _uiState.value
                val cm = CookieManager.getInstance()
                val hosts = (listOf(st.activeTab.url, "https://www.google.com", "https://www.youtube.com", "https://accounts.google.com") +
                    st.bookmarks.map { it.url } + st.pinnedSites.map { it.url }).distinct()
                val cookiesArr = JSONArray()
                hosts.forEach { u ->
                    val host = runCatching { Uri.parse(u).host.orEmpty() }.getOrDefault("")
                    if (host.isBlank()) return@forEach
                    val raw = cm.getCookie(u).orEmpty()
                    raw.split(";").forEach { pair ->
                        val idx = pair.indexOf('=')
                        if (idx > 0) {
                            val k = pair.substring(0, idx).trim()
                            val v = pair.substring(idx + 1).trim()
                            if (k.isNotBlank()) {
                                cookiesArr.put(
                                    JSONObject()
                                        .put("name", k)
                                        .put("value", v)
                                        .put("domain", ".$host")
                                        .put("path", "/")
                                        .put("secure", u.startsWith("https"))
                                        .put("httpOnly", false)
                                )
                            }
                        }
                    }
                }
                val bmsArr = JSONArray()
                st.bookmarks.forEach { b -> bmsArr.put(JSONObject().put("title", b.title).put("url", b.url)) }
                val bundle = JSONObject()
                    .put("format", "parrot-session-v1")
                    .put("exported_from", "Parrot Android")
                    .put("exported_at", System.currentTimeMillis() / 1000L)
                    .put("bookmarks", bmsArr)
                    .put("cookies", cookiesArr)
                app.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(bundle.toString(2).toByteArray(Charsets.UTF_8))
                } ?: error("No se pudo escribir el archivo.")
                "Sesión exportada (${cookiesArr.length()} cookies y ${bmsArr.length()} marcadores)."
            }.getOrElse { it.message ?: "Error exportando sesión." }
            _uiState.update { it.copy(statusMessage = msg) }
        }
    }

    fun exportFullBackupToUri(uri: Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val msg = runCatching {
                val st = _uiState.value
                val credsArr = JSONArray()
                st.credentials.forEach { c ->
                    credsArr.put(JSONObject().put("id", c.id).put("site", c.site).put("username", c.username).put("password", c.password).put("note", c.note))
                }
                val bmsArr = JSONArray()
                st.bookmarks.forEach { b -> bmsArr.put(JSONObject().put("title", b.title).put("url", b.url)) }
                val pinsArr = JSONArray()
                st.pinnedSites.forEach { b -> pinsArr.put(JSONObject().put("title", b.title).put("url", b.url)) }
                val backup = JSONObject()
                    .put("format", "parrot-android-backup-v1")
                    .put("credentials", credsArr)
                    .put("bookmarks", bmsArr)
                    .put("pinned_sites", pinsArr)
                app.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(backup.toString(2).toByteArray(Charsets.UTF_8))
                } ?: error("No se pudo guardar el respaldo.")
                "Respaldo guardado (${st.credentials.size} claves, ${st.bookmarks.size} marcadores)."
            }.getOrElse { it.message ?: "Error guardando respaldo." }
            _uiState.update { it.copy(statusMessage = msg) }
        }
    }

    fun importFullBackupFromUri(uri: Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val msg = runCatching {
                val raw = app.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("No se pudo leer el respaldo.")
                val obj = JSONObject(raw)
                var cAdded = 0
                obj.optJSONArray("credentials")?.let { arr ->
                    val list = _uiState.value.credentials.toMutableList()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val s = o.optString("site")
                        val u = o.optString("username")
                        val p = o.optString("password")
                        if (s.isNotBlank() && u.isNotBlank() && list.none { it.site.equals(s, true) && it.username.equals(u, true) }) {
                            list.add(SavedCredential(o.optString("id", UUID.randomUUID().toString()), s, u, p, o.optString("note", "")))
                            cAdded++
                        }
                    }
                    saveCredentials(list)
                    _uiState.update { it.copy(credentials = list) }
                }
                var bAdded = 0
                obj.optJSONArray("bookmarks")?.let { arr ->
                    val list = _uiState.value.bookmarks.toMutableList()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val u = o.optString("url")
                        val t = o.optString("title", u)
                        if (u.startsWith("http") && list.none { it.url.equals(u, true) }) {
                            list.add(BookmarkItem(t, u))
                            bAdded++
                        }
                    }
                    saveBookmarks(list)
                    _uiState.update { it.copy(bookmarks = list) }
                }
                "Respaldo restaurado ($cAdded claves y $bAdded marcadores nuevos)."
            }.getOrElse { it.message ?: "El archivo no es un respaldo válido de Parrot." }
            _uiState.update { it.copy(statusMessage = msg) }
        }
    }

    private fun copyAssetDir(context: Context, assetPath: String, destDir: File) {
        val assets = context.assets.list(assetPath) ?: return
        if (assets.isEmpty()) {
            destDir.parentFile?.mkdirs()
            context.assets.open(assetPath).use { input ->
                destDir.outputStream().use { output -> input.copyTo(output) }
            }
        } else {
            destDir.mkdirs()
            assets.forEach { child ->
                copyAssetDir(context, "$assetPath/$child", File(destDir, child))
            }
        }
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
        val bgPlayback = prefs.getBoolean("bg_playback", true)
        val autoPip = prefs.getBoolean("auto_pip", true)
        val devMode = prefs.getBoolean("dev_mode", false)
        val textZoom = prefs.getInt("text_zoom", 100)
        val block3p = prefs.getBoolean("block_3p_cookies", false)
        val dnt = prefs.getBoolean("do_not_track", true)
        val rwAuto = prefs.getBoolean("rewards_auto", false)
        val rwNotif = prefs.getBoolean("rewards_notif", true)
        val rwMobile = prefs.getInt("rewards_mobile_count", 20)
        val rwDesktop = prefs.getInt("rewards_desktop_count", 10)
        val rwDelay = prefs.getInt("rewards_delay_sec", 8)
        val savedBookmarks = loadBookmarks()
        val savedCreds = loadCredentials()
        val abMode = prefs.getInt("ab_mode", 1).coerceIn(1, 5)
        val abNet = prefs.getBoolean("ab_eng_network", true)
        val abYt = prefs.getBoolean("ab_eng_yt_skip", true)
        val abDom = prefs.getBoolean("ab_eng_dom", true)
        val abPl = prefs.getBoolean("ab_eng_player", true)
        val abPop = prefs.getBoolean("ab_eng_popups", true)
        val abWl = (prefs.getString("ab_whitelist", "") ?: "").split(",").filter { it.isNotBlank() }
        val hTheme = prefs.getString("home_theme_id", "default") ?: "default"
        val hBg = prefs.getString("home_bg_mode", "aurora") ?: "aurora"
        val hBgImg = prefs.getString("home_bg_image_path", "") ?: ""
        val hBgMediaUrl = prefs.getString("home_bg_media_url", "") ?: ""
        val hBgMediaType = prefs.getString("home_bg_media_type", "") ?: ""
        val hBgMuted = prefs.getBoolean("home_bg_muted", true)
        val hFrame = prefs.getLong("theme_frame_hex", 0L)
        val savedPinned = loadPinnedSites()

        return BrowserUiState(
            themeMode = theme,
            searchEngine = engine,
            uaProfile = ua,
            adblockEnabled = adblock,
            abMode = abMode,
            abEngineNetwork = abNet,
            abEngineYtSkip = abYt,
            abEngineDom = abDom,
            abEnginePlayerStrip = abPl,
            abEnginePopups = abPop,
            abWhitelist = abWl,
            homeThemeId = hTheme,
            homeBgMode = hBg,
            homeBgImagePath = hBgImg,
            homeBgMediaUrl = hBgMediaUrl,
            homeBgMediaType = hBgMediaType,
            homeBgMuted = hBgMuted,
            themeFrameColorHex = hFrame,
            pinnedSites = savedPinned,
            youtubeHwAccel = ytHw,
            backgroundPlaybackEnabled = bgPlayback,
            autoPipOnLeave = autoPip,
            developerMode = devMode,
            textZoom = textZoom,
            blockThirdPartyCookies = block3p,
            doNotTrack = dnt,
            rewardsAutoEnabled = rwAuto,
            rewardsDailyNotifEnabled = rwNotif,
            rewardsMobileSearches = rwMobile,
            rewardsDesktopSearches = rwDesktop,
            rewardsDelaySeconds = rwDelay,
            tabs = listOf(
                BrowserTab(
                    id = "tab-1",
                    title = "Inicio",
                    url = "parrot://newtab"
                )
            ),
            bookmarks = savedBookmarks,
            credentials = savedCreds
        )
    }

    private fun loadCredentials(): List<SavedCredential> {
        val raw = prefs.getString("credentials_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                SavedCredential(
                    id = o.getString("id"),
                    site = o.getString("site"),
                    username = o.getString("username"),
                    password = o.getString("password"),
                    note = o.optString("note", "")
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun saveCredentials(list: List<SavedCredential>) {
        val arr = JSONArray()
        list.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("site", c.site)
                put("username", c.username)
                put("password", c.password)
                put("note", c.note)
            })
        }
        prefs.edit().putString("credentials_json", arr.toString()).apply()
    }

    fun addCredential(site: String, username: String, password: String, note: String) {
        if (site.isBlank() || username.isBlank() || password.isBlank()) return
        val item = SavedCredential(
            id = UUID.randomUUID().toString().take(8),
            site = site.trim(),
            username = username.trim(),
            password = password,
            note = note.trim()
        )
        val next = listOf(item) + _uiState.value.credentials
        saveCredentials(next)
        _uiState.update {
            it.copy(credentials = next, statusMessage = "Credencial guardada para ${item.site}.")
        }
    }

    fun deleteCredential(id: String) {
        val next = _uiState.value.credentials.filterNot { it.id == id }
        saveCredentials(next)
        _uiState.update { it.copy(credentials = next) }
    }

    fun autofillCredential(cred: SavedCredential) {
        val tabId = _uiState.value.activeTabId
        val wv = webViews[tabId] ?: return
        val userJson = JSONObject.quote(cred.username)
        val passJson = JSONObject.quote(cred.password)
        val js = """
            (function(){
              var setVal=function(el,val){
                if(!el)return false;
                var setter=Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype,'value').set;
                setter.call(el,val);
                el.dispatchEvent(new Event('input',{bubbles:true}));
                el.dispatchEvent(new Event('change',{bubbles:true}));
                return true;
              };
              var passEl=document.querySelector('input[type="password"]');
              var userEl=document.querySelector('input[type="email"],input[name*="user"],input[name*="email"],input[name*="login"],input[autocomplete="username"],input[type="text"]');
              var uOk=setVal(userEl,$userJson);
              var pOk=setVal(passEl,$passJson);
              return uOk||pOk;
            })();
        """.trimIndent()
        wv.evaluateJavascript(js, null)
        _uiState.update {
            it.copy(
                activeOverlay = BrowserOverlay.NONE,
                statusMessage = "Autocompletado aplicado (${cred.username})."
            )
        }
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

    fun setHomeStyle(style: String) {
        prefs.edit().putString("home_style", style).apply()
        _uiState.update { it.copy(homeStyle = style) }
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

    fun setDeveloperMode(enabled: Boolean) {
        prefs.edit().putBoolean("dev_mode", enabled).apply()
        _uiState.update { it.copy(developerMode = enabled) }
    }

    fun setBackgroundPlaybackEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("bg_playback", enabled).apply()
        _uiState.update { it.copy(backgroundPlaybackEnabled = enabled) }
        syncMediaNotification()
    }

    fun onWebMediaPlaybackStateChanged(hasMedia: Boolean, isPlaying: Boolean) {
        val prev = _uiState.value
        if (isPlaying) {
            activeMediaTabId = prev.activeTabId
        } else if (!hasMedia && activeMediaTabId == prev.activeTabId) {
            activeMediaTabId = ""
        }
        if (prev.hasActiveMedia == hasMedia && prev.isPipPlaying == isPlaying) return
        _uiState.update { it.copy(hasActiveMedia = hasMedia, isPipPlaying = isPlaying) }
        syncMediaNotification()
    }

    fun shouldKeepTabAliveInBackground(tabId: String): Boolean {
        val st = _uiState.value
        if (!st.backgroundPlaybackEnabled) return false
        val tabUrl = st.tabs.firstOrNull { it.id == tabId }?.url.orEmpty()
        if (tabUrl.contains("127.0.0.1:${ParrotMusicServer.PORT}") && lastIntegratedMusicTitle.isNotBlank()) {
            return true
        }
        return st.hasActiveMedia && st.isPipPlaying && (activeMediaTabId == tabId || (activeMediaTabId.isBlank() && st.activeTabId == tabId))
    }

    fun restoreHibernatedTabIfPresent(tabId: String, wv: WebView): Boolean {
        val saved = hibernatedTabBundles.remove(tabId)
        val savedY = hibernatedTabScrollY.remove(tabId) ?: 0
        if (saved != null && !saved.isEmpty) {
            val restored = runCatching { wv.restoreState(saved) != null }.getOrDefault(false)
            if (restored) {
                if (savedY > 0) {
                    wv.postDelayed({ runCatching { wv.scrollTo(0, savedY) } }, 320L)
                }
                return true
            }
        }
        return false
    }

    fun onTabFocused(tabId: String) {
        tabLruOrder.remove(tabId)
        tabLruOrder.add(tabId)
        if (_uiState.value.tabs.any { it.id == tabId && it.isSleeping }) {
            _uiState.update { st ->
                st.copy(tabs = st.tabs.map { if (it.id == tabId) it.copy(isSleeping = false) else it })
            }
        }
        enforceAndroidTabMemoryBudget(aggressive = false)
    }

    /**
     * Constant-RAM O(1) Tab Virtualizer for Android (50+ tabs without draining RAM!):
     * - Pauses all non-visible, non-music WebViews so Chromium releases GPU tile buffers immediately.
     * - Keeps AT MOST 1 paused warm background WebView (or 0 under OS memory pressure),
     *   saving back/forward history & scroll state before destroying older inactive WebViews!
     */
    fun enforceAndroidTabMemoryBudget(aggressive: Boolean = false) {
        mainHandler.post {
            val st = _uiState.value
            val activeId = st.activeTabId
            val activeIsInternal = st.activeTab.url.startsWith("parrot://")
            val maxWarmInactive = if (aggressive || webViews.size > 2) 0 else 1

            val inactiveCandidates = ArrayList<String>()
            for ((id, wv) in webViews) {
                val isVisibleActive = (id == activeId && !activeIsInternal)
                if (isVisibleActive) {
                    runCatching {
                        wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                        wv.onResume()
                    }
                    continue
                }
                if (shouldKeepTabAliveInBackground(id)) {
                    runCatching { wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, false) }
                    continue
                }
                runCatching {
                    wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_WAIVED, true)
                    wv.onPause()
                }
                inactiveCandidates.add(id)
            }

            if (inactiveCandidates.size > maxWarmInactive) {
                val lruSnapshot = tabLruOrder.toList()
                // Sort oldest-accessed first so we evict the least-recently-used background tabs
                inactiveCandidates.sortBy { id ->
                    val idx = lruSnapshot.indexOf(id)
                    if (idx < 0) -1 else idx
                }
                val evictCount = (inactiveCandidates.size - maxWarmInactive).coerceAtLeast(0)
                val evictedSet = HashSet<String>(evictCount)
                for (i in 0 until evictCount) {
                    val eid = inactiveCandidates[i]
                    val wv = webViews.remove(eid) ?: continue
                    runCatching {
                        val b = Bundle()
                        wv.saveState(b)
                        hibernatedTabBundles[eid] = b
                        hibernatedTabScrollY[eid] = wv.scrollY
                        wv.onPause()
                        wv.stopLoading()
                        wv.loadUrl("about:blank")
                        wv.clearCache(false)
                        wv.removeAllViews()
                        wv.destroy()
                    }
                    evictedSet.add(eid)
                }
                if (evictedSet.isNotEmpty()) {
                    _uiState.update { cur ->
                        cur.copy(
                            tabs = cur.tabs.map { t ->
                                if (t.id in evictedSet) t.copy(isSleeping = true) else t
                            }
                        )
                    }
                }
            }
        }
    }

    fun activateBackgroundAudioNow() {
        val next = !_uiState.value.backgroundPlaybackEnabled
        setBackgroundPlaybackEnabled(next)
        if (next) {
            val wv = webViews[_uiState.value.activeTabId]
            wv?.evaluateJavascript(
                """
                (function(){
                  var m = Array.from(document.querySelectorAll('video,audio'));
                  var active = m.find(function(x){ return !x.ended; });
                  if (active && active.paused) { try { active.play(); } catch(e){} }
                })();
                """.trimIndent(),
                null
            )
            _uiState.update {
                it.copy(statusMessage = "Segundo plano activado: puedes salir de Parrot y la música seguirá.")
            }
        } else {
            _uiState.update { it.copy(statusMessage = "Reproducción en segundo plano desactivada.") }
        }
    }

    fun setAutoPipOnLeave(enabled: Boolean) {
        prefs.edit().putBoolean("auto_pip", enabled).apply()
        _uiState.update { it.copy(autoPipOnLeave = enabled) }
    }

    fun setInPipMode(inPip: Boolean) {
        _uiState.update { it.copy(isInPipMode = inPip, activeOverlay = if (inPip) BrowserOverlay.NONE else it.activeOverlay) }
    }

    fun prepareActiveVideoForPip() {
        val wv = webViews[_uiState.value.activeTabId] ?: return
        requestMediaAudioFocus()
        if (_uiState.value.backgroundPlaybackEnabled) {
            ParrotMediaService.start(
                getApplication(),
                _uiState.value.activeTab.title,
                extractYoutubeArtworkUrl(_uiState.value.activeTab.url)
            )
        }
        val js = """
            (function(){
              if (!HTMLMediaElement.prototype.__parrotPausePatched) {
                HTMLMediaElement.prototype.__parrotPausePatched = true;
                var origPause = HTMLMediaElement.prototype.pause;
                HTMLMediaElement.prototype.pause = function() {
                  if (window.__parrotKeepPlaying && !window.__parrotAllowPause) {
                    return;
                  }
                  return origPause.apply(this, arguments);
                };
              }
              if (!window.__parrotWatchdog) {
                window.__parrotWatchdog = setInterval(function(){
                  if (!window.__parrotKeepPlaying) return;
                  var vids = Array.from(document.querySelectorAll('video,audio'));
                  var active = vids.find(function(x){ return !x.ended; });
                  if (active && active.paused) {
                    try { active.play(); } catch(e){}
                  }
                }, 600);
              }
              var vids = Array.from(document.querySelectorAll('video'));
              var v = vids.find(function(x){ return !x.paused && !x.ended; }) || vids[0];
              if (!v) return;
              var wasPlaying = !v.paused && !v.ended;
              window.__parrotAllowPause = false;
              window.__parrotKeepPlaying = wasPlaying;
              if (!window.__parrotPipSaved) {
                var ancestors = [];
                var p = v.parentElement;
                while (p && p !== document.documentElement) {
                  ancestors.push({ el: p, style: p.getAttribute('style') || '' });
                  p = p.parentElement;
                }
                window.__parrotPipSaved = {
                  el: v,
                  style: v.getAttribute('style') || '',
                  ancestors: ancestors
                };
              }
              window.__parrotPipSaved.ancestors.forEach(function(item){
                item.el.style.setProperty('transform', 'none', 'important');
                item.el.style.setProperty('contain', 'none', 'important');
                item.el.style.setProperty('overflow', 'visible', 'important');
                item.el.style.setProperty('z-index', '2147483646', 'important');
              });
              v.setAttribute('style', 'position:fixed !important; inset:0 !important; top:0 !important; left:0 !important; width:100vw !important; height:100vh !important; max-width:none !important; max-height:none !important; z-index:2147483647 !important; background:#000 !important; object-fit:contain !important; display:block !important; visibility:visible !important; opacity:1 !important; transform:none !important;');
              if (wasPlaying) {
                [100, 300, 600, 1200].forEach(function(ms){
                  setTimeout(function(){
                    if (window.__parrotKeepPlaying && v.paused && !v.ended) {
                      try { v.play(); } catch(e){}
                    }
                  }, ms);
                });
              }
            })();
        """.trimIndent()
        wv.evaluateJavascript(js, null)
        _uiState.update { it.copy(isPipPlaying = true) }
    }

    private fun requestMediaAudioFocus() {
        runCatching {
            val am = getApplication<Application>().getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .build()
            am.requestAudioFocus(req)
        }
    }

    fun ensureMediaResumedAfterTransition() {
        val wv = webViews[_uiState.value.activeTabId] ?: return
        wv.onResume()
        wv.resumeTimers()
        val js = """
            (function(){
              if (!window.__parrotKeepPlaying) return;
              var vids = Array.from(document.querySelectorAll('video,audio'));
              var v = vids.find(function(x){ return !x.ended; });
              if (v && v.paused) {
                try { v.play(); } catch(e){}
              }
            })();
        """.trimIndent()
        wv.evaluateJavascript(js, null)
    }

    @Volatile private var lastIntegratedMusicTitle: String = ""
    @Volatile private var lastIntegratedMusicSubtitle: String = ""
    @Volatile private var lastIntegratedMusicArtwork: String = ""
    @Volatile private var lastIntegratedMusicUrl: String = ""

    private fun resolveMediaWebView(): WebView? {
        val active = webViews[_uiState.value.activeTabId]
        val activeUrl = _uiState.value.activeTab.url
        if (active != null && (activeUrl.contains("127.0.0.1:${ParrotMusicServer.PORT}") || activeUrl.contains("youtube.com") || activeUrl.contains("spotify.com"))) {
            return active
        }
        val musicTab = _uiState.value.tabs.firstOrNull { it.url.contains("127.0.0.1:${ParrotMusicServer.PORT}") }
        if (musicTab != null) {
            webViews[musicTab.id]?.let { return it }
        }
        return active
    }

    fun playActiveMediaNow() {
        val wv = resolveMediaWebView() ?: return
        requestMediaAudioFocus()
        wv.onResume()
        wv.resumeTimers()
        val js = """
            (function(){
              if (typeof window.parrotMusicAction === 'function') {
                window.parrotMusicAction('play');
                return;
              }
              if (!HTMLMediaElement.prototype.__parrotPausePatched) {
                HTMLMediaElement.prototype.__parrotPausePatched = true;
                var origPause = HTMLMediaElement.prototype.pause;
                HTMLMediaElement.prototype.pause = function() {
                  if (window.__parrotKeepPlaying && !window.__parrotAllowPause) {
                    return;
                  }
                  return origPause.apply(this, arguments);
                };
              }
              if (!window.__parrotWatchdog) {
                window.__parrotWatchdog = setInterval(function(){
                  if (!window.__parrotKeepPlaying) return;
                  var vids = Array.from(document.querySelectorAll('video,audio'));
                  var active = vids.find(function(x){ return !x.ended; });
                  if (active && active.paused) {
                    try { active.play(); } catch(e){}
                  }
                }, 600);
              }
              window.__parrotAllowPause = false;
              window.__parrotKeepPlaying = true;
              var vids = Array.from(document.querySelectorAll('video,audio'));
              var v = vids.find(function(x){ return !x.ended; }) || vids[0];
              if (v) {
                try { v.play(); } catch(e){}
              }
            })();
        """.trimIndent()
        wv.evaluateJavascript(js, null)
        _uiState.update { it.copy(isPipPlaying = true) }
        syncMediaNotification()
    }

    fun pauseActiveMediaNow() {
        val wv = resolveMediaWebView() ?: return
        val js = """
            (function(){
              if (typeof window.parrotMusicAction === 'function') {
                window.parrotMusicAction('pause');
                return;
              }
              window.__parrotKeepPlaying = false;
              window.__parrotAllowPause = true;
              var vids = Array.from(document.querySelectorAll('video,audio'));
              vids.forEach(function(v){
                try { v.pause(); } catch(e){}
              });
              setTimeout(function(){ window.__parrotAllowPause = false; }, 300);
            })();
        """.trimIndent()
        wv.evaluateJavascript(js, null)
        _uiState.update { it.copy(isPipPlaying = false) }
        syncMediaNotification()
    }

    fun onMediaTitleChanged(rawTitle: String) {
        val clean = rawTitle.trim()
            .removeSuffix(" - YouTube")
            .removeSuffix(" - YouTube Music")
            .trim()
        if (clean.isBlank()) return
        val tabId = _uiState.value.activeTabId
        val prevTitle = _uiState.value.activeTab.title
        if (clean == prevTitle) return
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { if (it.id == tabId) it.copy(title = clean) else it }
            )
        }
        syncMediaNotification()
    }

    fun nextMediaTrack() {
        val wv = resolveMediaWebView() ?: return
        wv.onResume()
        wv.resumeTimers()
        val js = """
            (function(){
              if (typeof window.parrotMusicAction === 'function') {
                window.parrotMusicAction('next');
                return;
              }
              var selectors = [
                '.ytp-next-button',
                'a.ytp-next-button',
                '[aria-label*="Siguiente" i]',
                '[aria-label*="Next" i]',
                '[data-testid="control-button-skip-forward"]',
                'button[title*="Next" i]'
              ];
              for (var i = 0; i < selectors.length; i++) {
                var btn = document.querySelector(selectors[i]);
                if (btn) { btn.click(); break; }
              }
              var extractTitle = function(){
                var md = (navigator.mediaSession && navigator.mediaSession.metadata && navigator.mediaSession.metadata.title) || '';
                var domEl = document.querySelector('h2.slim-video-information-title, ytm-slim-video-metadata-section-renderer h2, ytmusic-player-bar .title, #movie_player .ytp-title-link');
                var domT = (domEl && domEl.innerText) ? domEl.innerText.trim() : '';
                return (md || domT || document.title || '').trim();
              };
              var pushTitle = function(){
                var t = extractTitle();
                if (t && window.ParrotExtBridge) window.ParrotExtBridge.onMediaTitleChanged(t);
              };
              [350, 850, 1500, 2400, 3500].forEach(function(ms){ setTimeout(pushTitle, ms); });
            })();
        """.trimIndent()
        wv.evaluateJavascript(js, null)
    }

    fun previousMediaTrack() {
        val wv = resolveMediaWebView() ?: return
        wv.onResume()
        wv.resumeTimers()
        val js = """
            (function(){
              if (typeof window.parrotMusicAction === 'function') {
                window.parrotMusicAction('prev');
                return;
              }
              var v = document.querySelector('video,audio');
              if (v && v.currentTime > 4) {
                v.currentTime = 0;
              } else {
                var selectors = [
                  '.ytp-prev-button',
                  '[aria-label*="Anterior" i]',
                  '[aria-label*="Previous" i]',
                  '[data-testid="control-button-skip-back"]',
                  'button[title*="Previous" i]'
                ];
                var clicked = false;
                for (var i = 0; i < selectors.length; i++) {
                  var btn = document.querySelector(selectors[i]);
                  if (btn) { btn.click(); clicked = true; break; }
                }
                if (!clicked && window.history.length > 1) { window.history.back(); }
              }
              var extractTitle = function(){
                var md = (navigator.mediaSession && navigator.mediaSession.metadata && navigator.mediaSession.metadata.title) || '';
                var domEl = document.querySelector('h2.slim-video-information-title, ytm-slim-video-metadata-section-renderer h2, ytmusic-player-bar .title, #movie_player .ytp-title-link');
                var domT = (domEl && domEl.innerText) ? domEl.innerText.trim() : '';
                return (md || domT || document.title || '').trim();
              };
              var pushTitle = function(){
                var t = extractTitle();
                if (t && window.ParrotExtBridge) window.ParrotExtBridge.onMediaTitleChanged(t);
              };
              [350, 850, 1500, 2400, 3500].forEach(function(ms){ setTimeout(pushTitle, ms); });
            })();
        """.trimIndent()
        wv.evaluateJavascript(js, null)
    }

    fun toggleRepeatMode() {
        val nextRepeat = !_uiState.value.isRepeatEnabled
        val wv = webViews[_uiState.value.activeTabId]
        wv?.evaluateJavascript(
            """
            (function(){
              var loopOn = ${if (nextRepeat) "true" else "false"};
              document.querySelectorAll('video,audio').forEach(function(m){ m.loop = loopOn; });
              var btn = document.querySelector('[data-testid="control-button-repeat"], [aria-label*="Repetir" i], [aria-label*="Repeat" i]');
              if (btn) { btn.click(); }
            })();
            """.trimIndent(),
            null
        )
        _uiState.update { it.copy(isRepeatEnabled = nextRepeat) }
        syncMediaNotification()
    }

    fun toggleMuteMedia() {
        val nextMuted = !_uiState.value.isMediaMuted
        val wv = webViews[_uiState.value.activeTabId]
        wv?.evaluateJavascript(
            """
            (function(){
              var muteOn = ${if (nextMuted) "true" else "false"};
              document.querySelectorAll('video,audio').forEach(function(m){
                m.muted = muteOn;
              });
            })();
            """.trimIndent(),
            null
        )
        _uiState.update { it.copy(isMediaMuted = nextMuted) }
        syncMediaNotification()
    }

    fun syncMediaNotification() {
        val s = _uiState.value
        if (s.backgroundPlaybackEnabled && s.hasActiveMedia) {
            val isIntegrated = s.activeTab.url.contains("127.0.0.1:${ParrotMusicServer.PORT}") ||
                (lastIntegratedMusicTitle.isNotBlank() && s.tabs.any { it.url.contains("127.0.0.1:${ParrotMusicServer.PORT}") } && !s.activeTab.url.contains("youtube.com"))
            if (isIntegrated && lastIntegratedMusicTitle.isNotBlank()) {
                ParrotMediaService.update(
                    context = getApplication(),
                    title = lastIntegratedMusicTitle,
                    isPlaying = s.isPipPlaying,
                    isMuted = s.isMediaMuted,
                    isRepeat = s.isRepeatEnabled,
                    artworkUrl = lastIntegratedMusicArtwork,
                    subtitle = lastIntegratedMusicSubtitle
                )
                broadcastAndroidListenActivityIfNeeded(lastIntegratedMusicUrl, lastIntegratedMusicTitle, s.isPipPlaying)
            } else {
                val platform = ParrotDiscordListenSync.detectPlatform(s.activeTab.url)
                val cleanTitle = s.activeTab.title
                    .removeSuffix(" - YouTube")
                    .removeSuffix(" - YouTube Music")
                    .trim()
                    .ifBlank { s.activeTab.title }
                val sub = if (platform != "Parrot Browser") platform else "Parrot Browser"
                ParrotMediaService.update(
                    context = getApplication(),
                    title = cleanTitle,
                    isPlaying = s.isPipPlaying,
                    isMuted = s.isMediaMuted,
                    isRepeat = s.isRepeatEnabled,
                    artworkUrl = extractYoutubeArtworkUrl(s.activeTab.url),
                    subtitle = sub
                )
                broadcastAndroidListenActivityIfNeeded(s.activeTab.url, cleanTitle, s.isPipPlaying)
            }
        } else {
            ParrotMediaService.stop(getApplication())
        }
    }

    private fun extractYoutubeArtworkUrl(url: String): String {
        if (url.isBlank()) return ""
        val uri = runCatching { android.net.Uri.parse(url) }.getOrNull() ?: return ""
        val host = uri.host?.lowercase().orEmpty()
        val videoId = when {
            host.contains("youtu.be") -> uri.lastPathSegment
            host.contains("youtube.com") -> {
                uri.getQueryParameter("v")
                    ?: uri.pathSegments.let { segs ->
                        val idx = segs.indexOfFirst { it == "shorts" || it == "embed" || it == "live" }
                        if (idx >= 0 && idx + 1 < segs.size) segs[idx + 1] else null
                    }
            }
            else -> null
        }?.takeIf { it.isNotBlank() } ?: return ""
        return "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
    }

    fun restoreVideoFromPip() {
        val wv = webViews[_uiState.value.activeTabId] ?: return
        val js = """
            (function(){
              window.__parrotKeepPlaying = false;
              window.__parrotAllowPause = true;
              var s = window.__parrotPipSaved;
              if (s && s.el) {
                if (s.style) {
                  s.el.setAttribute('style', s.style);
                } else {
                  s.el.removeAttribute('style');
                }
                (s.ancestors || []).forEach(function(item){
                  try {
                    if (item.style) {
                      item.el.setAttribute('style', item.style);
                    } else {
                      item.el.removeAttribute('style');
                    }
                  } catch(e){}
                });
              }
              window.__parrotPipSaved = null;
              try { window.dispatchEvent(new Event('resize')); } catch(e){}
            })();
        """.trimIndent()
        wv.evaluateJavascript(js, null)
    }

    fun isMediaSiteUrl(url: String): Boolean {
        val u = url.lowercase()
        return u.contains("youtube.com") ||
            u.contains("youtu.be") ||
            u.contains("music.youtube") ||
            u.contains("spotify.com") ||
            u.contains("deezer.com") ||
            u.contains("soundcloud.com") ||
            u.contains("twitch.tv") ||
            u.contains("vimeo.com") ||
            u.contains("kick.com") ||
            u.contains("dailymotion.com") ||
            u.contains("tidal.com") ||
            u.contains("bandcamp.com") ||
            u.contains("mixcloud.com") ||
            u.contains("music.apple.com") ||
            u.contains("music.amazon") ||
            u.contains("bilibili.com") ||
            u.contains("tiktok.com")
    }

    fun setTextZoom(zoom: Int) {
        prefs.edit().putInt("text_zoom", zoom).apply()
        _uiState.update { it.copy(textZoom = zoom) }
        webViews.values.forEach { it.settings.textZoom = zoom }
    }

    fun setBlockThirdPartyCookies(block: Boolean) {
        prefs.edit().putBoolean("block_3p_cookies", block).apply()
        _uiState.update { it.copy(blockThirdPartyCookies = block) }
        val cm = CookieManager.getInstance()
        webViews.values.forEach { cm.setAcceptThirdPartyCookies(it, !block) }
    }

    fun setDoNotTrack(enabled: Boolean) {
        prefs.edit().putBoolean("do_not_track", enabled).apply()
        _uiState.update { it.copy(doNotTrack = enabled) }
    }

    fun setRewardsAutoEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("rewards_auto", enabled).apply()
        _uiState.update { it.copy(rewardsAutoEnabled = enabled) }
    }

    fun setRewardsDailyNotifEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("rewards_notif", enabled).apply()
        _uiState.update { it.copy(rewardsDailyNotifEnabled = enabled) }
        RewardsReminderReceiver.scheduleDaily(getApplication(), enabled)
    }

    fun setRewardsMobileSearches(count: Int) {
        prefs.edit().putInt("rewards_mobile_count", count).apply()
        _uiState.update { it.copy(rewardsMobileSearches = count) }
    }

    fun setRewardsDesktopSearches(count: Int) {
        prefs.edit().putInt("rewards_desktop_count", count).apply()
        _uiState.update { it.copy(rewardsDesktopSearches = count) }
    }

    fun setRewardsDelaySeconds(sec: Int) {
        prefs.edit().putInt("rewards_delay_sec", sec).apply()
        _uiState.update { it.copy(rewardsDelaySeconds = sec) }
    }

    fun startRewardsAutoSearch() {
        if (rewardsJob?.isActive == true) return
        val s = _uiState.value
        val totalMobile = s.rewardsMobileSearches
        val totalDesktop = s.rewardsDesktopSearches
        val total = totalMobile + totalDesktop
        if (total <= 0) return

        val topics = listOf(
            "clima hoy", "noticias tecnologia", "recetas rapidas", "resultados futbol",
            "historia del cine", "astronomia planetas", "musica pop 2026", "cursos gratis programacion",
            "mejores libros", "consejos productividad", "energia solar", "viajes baratos",
            "receta pasta casera", "idiomas faciles", "fotografia nocturna", "salud y sueno",
            "economia mundial", "robots inteligentes", "arquitectura moderna", "juegos indie",
            "cafe especialidad", "ejercicios en casa", "cuidado plantas", "peliculas estreno",
            "inventos recientes", "curiosidades ciencia", "museos famosos", "arte digital",
            "parques nacionales", "receta pan artesanal", "teclado mecanico", "monitores 4k",
            "baterias estado solido", "telescopio espacial", "oceanos profundos", "aves exoticas"
        ).shuffled()

        _uiState.update { it.copy(activeOverlay = BrowserOverlay.NONE) }
        val tabId = _uiState.value.activeTabId
        val delayMs = (s.rewardsDelaySeconds.coerceAtLeast(3)) * 1000L

        rewardsJob = viewModelScope.launch(Dispatchers.Main) {
            var done = 0
            // 1. Mobile searches with Edge Mobile UA
            if (totalMobile > 0) {
                webViews[tabId]?.settings?.userAgentString = UserAgentProfile.EDGE_MOBILE.ua
                for (i in 0 until totalMobile) {
                    done++
                    val q = "${topics[done % topics.size]} ${(100..999).random()}"
                    _uiState.update { it.copy(rewardsRunningProgress = "Rewards Móvil ($done/$total): $q") }
                    val url = RustCore.resolveInput(q, SearchEngine.BING.key)
                    webViews[tabId]?.loadUrl(url)
                    delay(delayMs)
                }
            }
            // 2. Desktop searches with Edge Desktop UA
            if (totalDesktop > 0) {
                webViews[tabId]?.settings?.userAgentString = UserAgentProfile.EDGE_DESKTOP.ua
                for (i in 0 until totalDesktop) {
                    done++
                    val q = "${topics[done % topics.size]} ${(100..999).random()}"
                    _uiState.update { it.copy(rewardsRunningProgress = "Rewards PC ($done/$total): $q") }
                    val url = RustCore.resolveInput(q, SearchEngine.BING.key)
                    webViews[tabId]?.loadUrl(url)
                    delay(delayMs)
                }
                // Restore user's configured UA
                webViews[tabId]?.settings?.userAgentString = _uiState.value.uaProfile.ua
            }

            // 3. Open Rewards dashboard & claim available cards
            _uiState.update { it.copy(rewardsRunningProgress = "Abriendo Rewards para reclamar tareas...") }
            webViews[tabId]?.loadUrl("https://rewards.bing.com")
            delay(3500)
            claimRewardsTasksOnCurrentPage()
            _uiState.update {
                it.copy(
                    rewardsRunningProgress = null,
                    statusMessage = "Rewards completado: $total búsquedas y reclamo de tareas ejecutado."
                )
            }
        }
    }

    fun stopRewardsAutoSearch() {
        rewardsJob?.cancel()
        rewardsJob = null
        val tabId = _uiState.value.activeTabId
        webViews[tabId]?.settings?.userAgentString = _uiState.value.uaProfile.ua
        _uiState.update {
            it.copy(
                rewardsRunningProgress = null,
                statusMessage = "Automatización de Rewards detenida."
            )
        }
    }

    fun claimRewardsTasksNow() {
        val tabId = _uiState.value.activeTabId
        val curUrl = _uiState.value.activeTab.url
        _uiState.update { it.copy(activeOverlay = BrowserOverlay.NONE) }
        if (!curUrl.contains("rewards.bing.com")) {
            viewModelScope.launch(Dispatchers.Main) {
                webViews[tabId]?.loadUrl("https://rewards.bing.com")
                delay(3500)
                claimRewardsTasksOnCurrentPage()
            }
        } else {
            claimRewardsTasksOnCurrentPage()
        }
    }

    private fun claimRewardsTasksOnCurrentPage() {
        val wv = webViews[_uiState.value.activeTabId] ?: return
        val js = """
            (function(){
              var clicked = 0;
              var cards = Array.from(document.querySelectorAll('a.ds-card-sec, mee-card a, [data-bi-id*="daily" i], [data-bi-id*="offer" i], a[href*="rewards.bing.com/redeem"], .actionLink a'));
              cards.forEach(function(el, idx){
                var text = (el.innerText || el.getAttribute('aria-label') || '').toLowerCase();
                var done = el.querySelector('.mee-icon-SkypeCircleCheck, [class*="check" i]');
                if (!done && (text.includes('+') || text.includes('punto') || text.includes('point') || text.includes('claim') || text.includes('reclamar') || el.classList.contains('ds-card-sec'))) {
                  setTimeout(function(){ try { el.click(); } catch(e){} }, idx * 900);
                  clicked++;
                }
              });
              return clicked;
            })();
        """.trimIndent()
        wv.evaluateJavascript(js) { res ->
            val count = res?.toIntOrNull() ?: 0
            _uiState.update {
                it.copy(statusMessage = if (count > 0) "Reclamando $count tarea(s) en Microsoft Rewards..." else "Panel de Microsoft Rewards abierto.")
            }
        }
    }

    fun toggleFindBar() {
        val next = !_uiState.value.findBarVisible
        if (!next) {
            webViews[_uiState.value.activeTabId]?.clearMatches()
        }
        _uiState.update {
            it.copy(
                findBarVisible = next,
                findQuery = if (next) it.findQuery else "",
                findCurrentMatch = 0,
                findTotalMatches = 0
            )
        }
    }

    fun updateFindQuery(query: String) {
        _uiState.update { it.copy(findQuery = query) }
        val wv = webViews[_uiState.value.activeTabId] ?: return
        if (query.isBlank()) {
            wv.clearMatches()
            _uiState.update { it.copy(findCurrentMatch = 0, findTotalMatches = 0) }
        } else {
            wv.findAllAsync(query)
        }
    }

    fun findNext(forward: Boolean) {
        webViews[_uiState.value.activeTabId]?.findNext(forward)
    }

    fun updateFindMatches(activeOrdinal: Int, count: Int) {
        _uiState.update {
            it.copy(
                findCurrentMatch = if (count > 0) activeOrdinal + 1 else 0,
                findTotalMatches = count
            )
        }
    }

    fun recordDownload(fileName: String, url: String, localPath: String = "", mimeType: String = "", totalBytes: Long = 0L) {
        val cleanName = sanitizeDisplayFileName(fileName, mimeType)
        val entry = DownloadEntry(
            id = UUID.randomUUID().toString().take(8),
            fileName = cleanName,
            url = url,
            timestamp = System.currentTimeMillis(),
            localPath = localPath,
            mimeType = mimeType,
            totalBytes = totalBytes,
            downloadedBytes = totalBytes,
            progressPct = 100,
            status = DownloadStatus.COMPLETED
        )
        _uiState.update {
            val next = listOf(entry) + it.downloads
            saveDownloads(next)
            it.copy(
                downloads = next,
                statusMessage = "Descargado: $cleanName"
            )
        }
    }

    fun startManagedDownload(
        url: String,
        userAgent: String = "",
        contentDisposition: String = "",
        mimeType: String = ""
    ) {
        val ctx = getApplication<Application>()
        val cleanName = resolveCleanFileName(url, contentDisposition, mimeType)
        val resolvedMime = mimeType.takeIf { it.isNotBlank() && it != "application/octet-stream" }
            ?: guessMimeFromFileName(cleanName)
        val entryId = "dl-${System.currentTimeMillis()}"
        pausedDownloadIds.remove(entryId)
        cancelledDownloadIds.remove(entryId)

        val dlDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        runCatching { dlDir.mkdirs() }
        var outFile = File(dlDir, cleanName)
        if (outFile.exists()) {
            val base = cleanName.substringBeforeLast('.', cleanName)
            val ext = cleanName.substringAfterLast('.', "").takeIf { it.isNotBlank() && it != base }
            var idx = 1
            while (outFile.exists() && idx < 50) {
                outFile = File(dlDir, if (ext != null) "$base ($idx).$ext" else "$base ($idx)")
                idx++
            }
        }
        val finalName = outFile.name
        val targetPath = outFile.absolutePath

        val initialEntry = DownloadEntry(
            id = entryId,
            fileName = finalName,
            url = url,
            timestamp = System.currentTimeMillis(),
            localPath = targetPath,
            mimeType = resolvedMime,
            progressPct = 1,
            speedText = "Conectando...",
            etaText = "",
            status = DownloadStatus.DOWNLOADING
        )

        _uiState.update { st ->
            val next = listOf(initialEntry) + st.downloads
            saveDownloads(next)
            st.copy(
                downloads = next,
                activeDownload = ActiveDownloadState(
                    fileName = finalName,
                    pct = 1,
                    detail = "Conectando...",
                    id = entryId,
                    speedText = "Conectando...",
                    localPath = targetPath,
                    mimeType = resolvedMime,
                    isCompleted = false,
                    isPaused = false
                ),
                activeDownloadPopupVisible = true
            )
        }

        // Background-safe streaming downloader with ForegroundService (dataSync), WakeLock, Pause/Resume & Cancel
        ParrotDownloadService.downloadScope.launch {
            ParrotDownloadService.beginTask(ctx, finalName, "Conectando...", 1)
            try {
            val outcome = runCatching {
                val cookies = CookieManager.getInstance().getCookie(url).orEmpty()
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 20_000
                    readTimeout = 45_000
                    if (userAgent.isNotBlank()) setRequestProperty("User-Agent", userAgent)
                    else setRequestProperty("User-Agent", UserAgentProfile.CHROME_MOBILE.ua)
                    if (cookies.isNotBlank()) setRequestProperty("Cookie", cookies)
                }
                if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
                val totBytes = conn.contentLengthLong.coerceAtLeast(0L)
                var dlBytes = 0L
                var lastBytes = 0L
                var lastTime = System.currentTimeMillis()
                val buf = ByteArray(32_768)
                var cancelled = false

                conn.inputStream.use { input ->
                    outFile.outputStream().use { output ->
                        while (true) {
                            if (cancelledDownloadIds.contains(entryId)) {
                                cancelled = true
                                break
                            }
                            while (pausedDownloadIds.contains(entryId)) {
                                if (cancelledDownloadIds.contains(entryId)) {
                                    cancelled = true
                                    break
                                }
                                delay(180L)
                            }
                            if (cancelled) break
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            dlBytes += read

                            val now = System.currentTimeMillis()
                            if (now - lastTime >= 260L) {
                                val dtSec = ((now - lastTime).coerceAtLeast(100L)) / 1000.0
                                val bps = ((dlBytes - lastBytes).coerceAtLeast(0L) / dtSec).toLong()
                                lastBytes = dlBytes
                                lastTime = now
                                val pct = if (totBytes > 0L) ((dlBytes * 100L) / totBytes).toInt().coerceIn(1, 99)
                                else ((_uiState.value.activeDownload?.pct ?: 5) + 3).coerceAtMost(92)
                                val speedStr = if (bps > 0L) formatSpeed(bps) else "Descargando..."
                                val sizeStr = if (totBytes > 0L) "${formatBytes(dlBytes)} de ${formatBytes(totBytes)}" else formatBytes(dlBytes)
                                val etaStr = if (totBytes > dlBytes && bps > 0L) formatEta((totBytes - dlBytes) / bps) else ""
                                val detailLine = listOf(speedStr, sizeStr, etaStr).filter { it.isNotBlank() }.joinToString(" · ")

                                ParrotDownloadService.updateProgress(
                                    ctx,
                                    finalName,
                                    detailLine.ifBlank { "$pct% descargado" },
                                    pct
                                )
                                updateDownloadEntry(entryId) { e ->
                                    e.copy(
                                        totalBytes = totBytes,
                                        downloadedBytes = dlBytes,
                                        progressPct = pct,
                                        speedText = speedStr,
                                        etaText = etaStr,
                                        status = DownloadStatus.DOWNLOADING
                                    )
                                }
                                _uiState.update { st ->
                                    if (st.activeDownload?.id == entryId) {
                                        st.copy(
                                            activeDownload = st.activeDownload.copy(
                                                pct = pct,
                                                detail = detailLine.ifBlank { "Descargando..." },
                                                speedText = speedStr,
                                                etaText = etaStr,
                                                sizeText = sizeStr,
                                                isPaused = pausedDownloadIds.contains(entryId)
                                            )
                                        )
                                    } else st
                                }
                            }
                        }
                    }
                }
                if (cancelled) {
                    runCatching { outFile.delete() }
                    -1L
                } else {
                    runCatching {
                        android.media.MediaScannerConnection.scanFile(ctx, arrayOf(targetPath), arrayOf(resolvedMime), null)
                    }
                    if (totBytes > 0L) totBytes else dlBytes
                }
            }

            outcome.onSuccess { finalSize ->
                if (finalSize < 0L) {
                    updateDownloadEntry(entryId) { it.copy(status = DownloadStatus.CANCELLED, speedText = "", etaText = "") }
                    if (_uiState.value.activeDownload?.id == entryId) {
                        _uiState.update { it.copy(activeDownload = null, activeDownloadPopupVisible = false) }
                    }
                } else {
                    updateDownloadEntry(entryId) { e ->
                        e.copy(
                            totalBytes = finalSize,
                            downloadedBytes = finalSize,
                            progressPct = 100,
                            speedText = "",
                            etaText = "",
                            status = DownloadStatus.COMPLETED
                        )
                    }
                    val openIntent = runCatching {
                        val fileUri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", outFile)
                        Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(fileUri, resolvedMime.ifBlank { "*/*" })
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                    }.getOrNull()
                    ParrotDownloadService.notifyCompleted(
                        ctx,
                        finalName,
                        "Descarga completada · ${formatBytes(finalSize)}",
                        openIntent
                    )
                    _uiState.update { st ->
                        st.copy(
                            activeDownload = ActiveDownloadState(
                                fileName = finalName,
                                pct = 100,
                                detail = "Completado · ${formatBytes(finalSize)}",
                                id = entryId,
                                sizeText = formatBytes(finalSize),
                                localPath = targetPath,
                                mimeType = resolvedMime,
                                isCompleted = true,
                                isPaused = false
                            ),
                            activeDownloadPopupVisible = true
                        )
                    }
                    delay(12_000L)
                    if (_uiState.value.activeDownload?.id == entryId) {
                        _uiState.update { it.copy(activeDownload = null, activeDownloadPopupVisible = false) }
                    }
                }
            }.onFailure { err ->
                runCatching { outFile.delete() }
                updateDownloadEntry(entryId) { it.copy(status = DownloadStatus.FAILED, speedText = "", etaText = "") }
                _uiState.update {
                    it.copy(
                        activeDownload = null,
                        activeDownloadPopupVisible = false,
                        statusMessage = "Error al descargar $finalName: ${err.message}"
                    )
                }
            }
            pausedDownloadIds.remove(entryId)
            cancelledDownloadIds.remove(entryId)
            } finally {
                ParrotDownloadService.endTask(ctx)
            }
        }
    }

    fun togglePauseDownload(id: String) {
        val nowPaused = if (pausedDownloadIds.contains(id)) {
            pausedDownloadIds.remove(id)
            false
        } else {
            pausedDownloadIds.add(id)
            true
        }
        _uiState.update { st ->
            if (st.activeDownload?.id == id) {
                st.copy(
                    activeDownload = st.activeDownload.copy(
                        isPaused = nowPaused,
                        detail = if (nowPaused) "En pausa · ${st.activeDownload.sizeText}" else "Reanudando..."
                    )
                )
            } else st
        }
    }

    private fun updateDownloadEntry(id: String, transform: (DownloadEntry) -> DownloadEntry) {
        _uiState.update { st ->
            val next = st.downloads.map { if (it.id == id) transform(it) else it }
            saveDownloads(next)
            st.copy(downloads = next)
        }
    }

    fun cancelDownload(id: String) {
        cancelledDownloadIds.add(id)
        pausedDownloadIds.remove(id)
        val target = _uiState.value.downloads.firstOrNull { it.id == id }
        if (target != null && target.systemDownloadId > 0L) {
            runCatching {
                val dm = getApplication<Application>().getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                dm.remove(target.systemDownloadId)
            }
        }
        updateDownloadEntry(id) { it.copy(status = DownloadStatus.CANCELLED, speedText = "", etaText = "") }
        if (_uiState.value.activeDownload?.id == id) {
            _uiState.update { it.copy(activeDownload = null, activeDownloadPopupVisible = false, statusMessage = "Descarga cancelada") }
        }
    }

    private fun resolveDownloadContentUri(entry: DownloadEntry): Pair<Uri, String>? {
        val ctx = getApplication<Application>()
        val fallbackMime = entry.mimeType.ifBlank { guessMimeFromFileName(entry.fileName) }.ifBlank { "*/*" }

        // 1. Try DownloadManager's own content:// URI first (works cleanly on Android 10-15 Scoped Storage)
        if (entry.systemDownloadId > 0L) {
            runCatching {
                val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val dmUri = dm.getUriForDownloadedFile(entry.systemDownloadId)
                if (dmUri != null) {
                    val dmMime = dm.getMimeTypeForDownloadedFile(entry.systemDownloadId).orEmpty().ifBlank { fallbackMime }
                    return dmUri to dmMime
                }
            }
        }

        // 2. Try local file candidates via FileProvider (now configured for external_storage + external_app_files + cache)
        val pubDownloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val candidates = listOfNotNull(
            entry.localPath.takeIf { it.isNotBlank() }?.let { File(it) },
            File(pubDownloads, entry.fileName),
            File(File(pubDownloads, "Parrot"), entry.fileName),
            File(File(pubDownloads, "Sari"), entry.fileName),
            ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.let { File(it, entry.fileName) },
            ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.let { File(File(it, "Sari"), entry.fileName) }
        )
        for (f in candidates) {
            if (f.exists() && f.isFile) {
                val uri = runCatching { FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f) }.getOrNull()
                if (uri != null) return uri to fallbackMime
            }
        }

        // 3. Query MediaStore.Downloads by DISPLAY_NAME on Android 10+ (API 29+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                ctx.contentResolver.query(
                    android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    arrayOf(android.provider.MediaStore.Downloads._ID, android.provider.MediaStore.Downloads.MIME_TYPE),
                    "${android.provider.MediaStore.Downloads.DISPLAY_NAME} = ?",
                    arrayOf(entry.fileName),
                    "${android.provider.MediaStore.Downloads.DATE_MODIFIED} DESC"
                )?.use { c ->
                    if (c.moveToFirst()) {
                        val id = c.getLong(0)
                        val m = c.getString(1).orEmpty().ifBlank { fallbackMime }
                        val uri = android.content.ContentUris.withAppendedId(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, id)
                        return uri to m
                    }
                }
            }
        }
        return null
    }

    fun openDownloadedFile(entry: DownloadEntry) {
        val ctx = getApplication<Application>()
        val resolved = resolveDownloadContentUri(entry)
        if (resolved == null) {
            _uiState.update { it.copy(statusMessage = "No se encontró el archivo ${entry.fileName} en el almacenamiento.") }
            return
        }
        val (uri, rawMime) = resolved
        val isApk = entry.fileName.lowercase(Locale.ROOT).endsWith(".apk") ||
            rawMime.equals("application/vnd.android.package-archive", ignoreCase = true)
        val mime = if (isApk) "application/vnd.android.package-archive" else rawMime

        if (isApk && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ctx.packageManager.canRequestPackageInstalls()) {
            _uiState.update { it.copy(statusMessage = "Activa el permiso para instalar apps desde Parrot y vuelve a tocar el APK.") }
            runCatching {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${ctx.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(permIntent)
            }
            return
        }

        // Open directly with default app / installer (or Android app chooser if multiple options exist) — NEVER bounce to Android Downloads!
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val directOpened = runCatching {
            ctx.startActivity(viewIntent)
            true
        }.getOrDefault(false)
        if (directOpened) return

        // Fallback: let user pick any compatible app directly via system chooser
        val chooserOpened = runCatching {
            val anyIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "*/*")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(anyIntent, "Abrir ${entry.fileName}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
        if (!chooserOpened) {
            _uiState.update { it.copy(statusMessage = "No hay una app instalada para abrir ${entry.fileName}.") }
        }
    }

    fun shareDownloadedFile(entry: DownloadEntry) {
        val ctx = getApplication<Application>()
        val resolved = resolveDownloadContentUri(entry) ?: return
        val (uri, mime) = resolved
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(intent, "Compartir ${entry.fileName}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun resolveCleanFileName(url: String, contentDisposition: String, mimeType: String): String {
        // 1. Check RFC 5987 filename*=UTF-8''... or standard filename="..."
        val cdName = Regex("filename\\*=(?:UTF-8''|utf-8'')([^;\\r\\n]+)", RegexOption.IGNORE_CASE)
            .find(contentDisposition)?.groupValues?.getOrNull(1)?.let { raw ->
                runCatching { URLDecoder.decode(raw.trim().trim('"'), "UTF-8") }.getOrNull()
            }
            ?: Regex("filename\\s*=\\s*\"?([^\";\\r\\n]+)\"?", RegexOption.IGNORE_CASE)
                .find(contentDisposition)?.groupValues?.getOrNull(1)?.trim()

        val guessed = cdName?.takeIf { it.isNotBlank() }
            ?: runCatching { URLUtil.guessFileName(url, contentDisposition, mimeType) }.getOrNull()
            ?: "archivo"

        return sanitizeDisplayFileName(guessed, mimeType)
    }

    private fun sanitizeDisplayFileName(rawName: String, mimeType: String): String {
        val decoded = runCatching { URLDecoder.decode(rawName, "UTF-8") }.getOrDefault(rawName)
        val noQuery = decoded.substringBefore("?").substringBefore("#").substringAfterLast("/")
        var clean = noQuery.replace(Regex("[\\\\/:*?\"<>|\\r\\n]+"), "_").trim().trim('.')
        val extFromMime = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)?.lowercase()

        // Detect gibberish/token filenames (e.g. 38+ chars with no spaces and random hash)
        val base = clean.substringBeforeLast('.', clean)
        val ext = clean.substringAfterLast('.', "").lowercase().takeIf { it.length in 1..6 && it != base.lowercase() }
        val looksLikeHash = base.length > 36 && !base.contains(' ') && base.count { it.isLetterOrDigit() } > 30
        if (clean.isBlank() || clean.equals("download", true) || clean.equals("downloadfile.bin", true) || looksLikeHash) {
            val finalExt = ext ?: extFromMime ?: "bin"
            val prefix = when {
                mimeType.startsWith("audio/") || finalExt in listOf("mp3", "m4a", "wav", "flac", "opus") -> "Audio"
                mimeType.startsWith("video/") || finalExt in listOf("mp4", "mkv", "webm") -> "Video"
                mimeType.startsWith("image/") || finalExt in listOf("png", "jpg", "jpeg", "webp") -> "Imagen"
                finalExt == "apk" -> "Aplicacion"
                finalExt == "pdf" -> "Documento"
                finalExt in listOf("zip", "rar", "7z") -> "Archivo"
                else -> "Descarga"
            }
            val stamp = (System.currentTimeMillis() / 1000L) % 100000L
            clean = "${prefix}_$stamp.$finalExt"
        } else if (ext == null && !extFromMime.isNullOrBlank()) {
            clean = "$clean.$extFromMime"
        }
        return clean.take(90)
    }

    private fun guessMimeFromFileName(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "apk" -> "application/vnd.android.package-archive"
            "pdf" -> "application/pdf"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "wav" -> "audio/wav"
            "flac" -> "audio/flac"
            "opus", "ogg" -> "audio/ogg"
            "mp4" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            "zip" -> "application/zip"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        }
    }

    private fun formatBytes(bytes: Long): String {
        val b = bytes.coerceAtLeast(0L)
        return when {
            b >= 1_048_576L -> "%.1f MB".format(b / 1_048_576.0)
            b >= 1024L -> "%d KB".format(b / 1024L)
            else -> "$b B"
        }
    }

    private fun formatSpeed(bytesPerSec: Long): String = when {
        bytesPerSec >= 1_048_576L -> "%.1f MB/s".format(bytesPerSec / 1_048_576.0)
        bytesPerSec >= 1024L -> "%d KB/s".format(bytesPerSec / 1024L)
        else -> "$bytesPerSec B/s"
    }

    private fun formatEta(seconds: Long): String = when {
        seconds < 60L -> "${seconds.coerceAtLeast(1)} s restantes"
        else -> "${seconds / 60} min ${seconds % 60} s"
    }

    private fun saveDownloads(list: List<DownloadEntry>) {
        val arr = JSONArray()
        list.take(80).forEach { d ->
            arr.put(JSONObject().apply {
                put("id", d.id)
                put("fileName", d.fileName)
                put("url", d.url)
                put("timestamp", d.timestamp)
                put("removed", d.removed)
                put("localPath", d.localPath)
                put("mimeType", d.mimeType)
                put("totalBytes", d.totalBytes)
                put("status", d.status.name)
            })
        }
        prefs.edit().putString("downloads_json", arr.toString()).apply()
    }

    private fun loadSavedDownloads(): List<DownloadEntry> = runCatching {
        val raw = prefs.getString("downloads_json", "[]") ?: "[]"
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val st = runCatching { DownloadStatus.valueOf(o.optString("status", "COMPLETED")) }.getOrDefault(DownloadStatus.COMPLETED)
            DownloadEntry(
                id = o.optString("id", "dl-$i"),
                fileName = o.optString("fileName", "Archivo"),
                url = o.optString("url"),
                timestamp = o.optLong("timestamp", 0L),
                removed = o.optBoolean("removed", false),
                localPath = o.optString("localPath"),
                mimeType = o.optString("mimeType"),
                totalBytes = o.optLong("totalBytes", 0L),
                downloadedBytes = o.optLong("totalBytes", 0L),
                progressPct = if (st == DownloadStatus.COMPLETED) 100 else 0,
                status = if (st == DownloadStatus.DOWNLOADING) DownloadStatus.FAILED else st
            )
        }
    }.getOrDefault(emptyList())

    fun setLongPressTarget(target: LongPressContextTarget?) {
        _uiState.update { it.copy(longPressTarget = target) }
    }

    // ==================== INSTALLED APP DEEP-LINK & PLAY STORE DETECTION ====================
    fun isPlayStoreAutoOpenUrl(url: String): Boolean {
        val low = url.lowercase()
        if (low.startsWith("market://")) return true
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val host = uri.host?.lowercase().orEmpty()
        if (host != "play.google.com") return false
        val path = uri.path?.lowercase().orEmpty()
        // Keep account/settings/billing pages inside Parrot browser
        val excludedPaths = listOf(
            "/store/account",
            "/store/paymentmethods",
            "/store/myplayactivity",
            "/settings",
            "/wishlist",
            "/library",
            "/redeem"
        )
        if (excludedPaths.any { path.startsWith(it) }) return false
        return path.isEmpty() || path == "/" || path.startsWith("/store")
    }

    fun tryOpenInPlayStore(url: String): Boolean {
        val ctx = getApplication<Application>()
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                setPackage("com.android.vending")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(ctx.packageManager) != null) {
                ctx.startActivity(intent)
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }

    fun handleUrlForInstalledApps(url: String): Boolean {
        if (url.isBlank() || url.startsWith("parrot://") || url.startsWith("about:")) return false

        // 1. Auto-open Google Play Store immediately for store URLs (except account/settings)
        if (isPlayStoreAutoOpenUrl(url)) {
            if (tryOpenInPlayStore(url)) {
                _uiState.update { it.copy(externalAppPrompt = null) }
                return true
            }
            return false
        }

        // 2. Handle intent:// links safely
        if (url.startsWith("intent://")) {
            val ctx = getApplication<Application>()
            val parsed = runCatching { Intent.parseUri(url, Intent.URI_INTENT_SCHEME) }.getOrNull()
            if (parsed != null) {
                val pkg = parsed.`package`
                if (pkg == "com.android.vending") {
                    runCatching {
                        parsed.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        ctx.startActivity(parsed)
                    }
                    return true
                }
                val resolved = parsed.resolveActivity(ctx.packageManager)
                if (resolved != null && resolved.packageName != ctx.packageName) {
                    val label = runCatching {
                        val ai = ctx.packageManager.getApplicationInfo(resolved.packageName, 0)
                        ctx.packageManager.getApplicationLabel(ai).toString()
                    }.getOrDefault(resolved.packageName)
                    val fallback = parsed.getStringExtra("browser_fallback_url")
                    _uiState.update {
                        it.copy(
                            externalAppPrompt = ExternalAppPrompt(
                                appName = label,
                                packageName = resolved.packageName,
                                url = url,
                                host = resolved.packageName
                            )
                        )
                    }
                    if (!fallback.isNullOrBlank()) {
                        navigateActiveTab(fallback)
                    }
                    return true
                }
            }
            return true
        }

        // 3. Detect ANY installed non-browser native app registered for this https/http URL
        if (url.startsWith("http://") || url.startsWith("https://")) {
            val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
            val host = uri.host?.lowercase().orEmpty()
            if (host.isBlank() || host in dismissedExternalAppHosts) return false
            // Never nag on OAuth login or search engine pages
            if (host.contains("accounts.google") || host.contains("login.live") || host.contains("login.microsoftonline")) {
                return false
            }
            val ctx = getApplication<Application>()
            val pm = ctx.packageManager
            val viewIntent = Intent(Intent.ACTION_VIEW, uri)
            val candidates = runCatching {
                pm.queryIntentActivities(viewIntent, PackageManager.MATCH_DEFAULT_ONLY)
            }.getOrDefault(emptyList())
            val nativeApp = candidates.firstOrNull { ri ->
                val pkg = ri.activityInfo?.packageName ?: return@firstOrNull false
                pkg != ctx.packageName && pkg !in cachedBrowserPackages && pkg != "com.android.vending"
            }
            if (nativeApp != null) {
                val pkg = nativeApp.activityInfo.packageName
                val label = runCatching {
                    nativeApp.loadLabel(pm).toString().takeIf { it.isNotBlank() }
                }.getOrNull() ?: pkg
                _uiState.update {
                    it.copy(
                        externalAppPrompt = ExternalAppPrompt(
                            appName = label,
                            packageName = pkg,
                            url = url,
                            host = host
                        )
                    )
                }
            } else {
                // Clear stale prompt when navigating to a regular website
                val curPrompt = _uiState.value.externalAppPrompt
                if (curPrompt != null && curPrompt.host != host) {
                    _uiState.update { it.copy(externalAppPrompt = null) }
                }
            }
        }
        return false
    }

    fun confirmOpenExternalApp() {
        val prompt = _uiState.value.externalAppPrompt ?: return
        val ctx = getApplication<Application>()
        _uiState.update { it.copy(externalAppPrompt = null) }
        runCatching {
            val intent = if (prompt.url.startsWith("intent://")) {
                Intent.parseUri(prompt.url, Intent.URI_INTENT_SCHEME).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                Intent(Intent.ACTION_VIEW, Uri.parse(prompt.url)).apply {
                    setPackage(prompt.packageName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            ctx.startActivity(intent)
        }.onFailure {
            _uiState.update { it.copy(statusMessage = "No se pudo abrir ${prompt.appName}.") }
        }
    }

    fun dismissExternalAppPrompt() {
        val prompt = _uiState.value.externalAppPrompt
        if (prompt != null) {
            dismissedExternalAppHosts.add(prompt.host)
        }
        _uiState.update { it.copy(externalAppPrompt = null) }
    }

    fun cleanTrackingUrl(rawUrl: String): String = runCatching {
        val uri = Uri.parse(rawUrl)
        val blocked = setOf("fbclid", "gclid", "si", "igshid", "mc_cid", "mc_eid", "ref", "ref_src")
        val names = uri.queryParameterNames.filterNot { k ->
            val low = k.lowercase()
            low.startsWith("utm_") || low in blocked
        }
        val b = uri.buildUpon().clearQuery()
        names.forEach { k ->
            uri.getQueryParameters(k).forEach { v -> b.appendQueryParameter(k, v) }
        }
        b.build().toString()
    }.getOrDefault(rawUrl)

    fun clearBrowsingDataGranular(
        clearHistory: Boolean,
        clearCookies: Boolean,
        clearCache: Boolean,
        clearDownloads: Boolean
    ) {
        if (clearCookies) {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
            WebStorage.getInstance().deleteAllData()
        }
        if (clearCache) {
            webViews.values.forEach { it.clearCache(true) }
        }
        _uiState.update { st ->
            val nextDl = if (clearDownloads) emptyList() else st.downloads
            if (clearDownloads) saveDownloads(emptyList())
            st.copy(
                history = if (clearHistory) emptyList() else st.history,
                downloads = nextDl,
                statusMessage = "Datos seleccionados eliminados."
            )
        }
    }

    fun clearDownloads() {
        saveDownloads(emptyList())
        _uiState.update { it.copy(downloads = emptyList()) }
    }

    fun removeDownload(id: String) {
        _uiState.update { st ->
            val target = st.downloads.find { it.id == id }
            val next = if (target?.removed == true) {
                st.downloads.filterNot { it.id == id }
            } else {
                st.downloads.map { if (it.id == id) it.copy(removed = true) else it }
            }
            saveDownloads(next)
            st.copy(downloads = next)
        }
    }

    fun openDownloadsTab() {
        val existing = _uiState.value.tabs.firstOrNull { it.url == "parrot://downloads" }
        if (existing != null) {
            _uiState.update { it.copy(activeTabId = existing.id, activeOverlay = BrowserOverlay.NONE) }
            return
        }
        val id = "tab-${System.currentTimeMillis()}"
        val tab = BrowserTab(id = id, title = "Descargas", url = "parrot://downloads")
        _uiState.update {
            it.copy(
                tabs = it.tabs + tab,
                activeTabId = id,
                activeOverlay = BrowserOverlay.NONE
            )
        }
    }

    fun openDownloadsFolder() {
        runCatching {
            val ctx = getApplication<Application>()
            val intent = android.content.Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(intent)
        }.onFailure {
            _uiState.update { it.copy(statusMessage = "Carpeta: Descargas/AdDock") }
        }
    }

    fun openReaderMode() {
        val tab = _uiState.value.activeTab
        val wv = webViews[tab.id] ?: return
        val js = """
            (function(){
              var title = document.title || '';
              var art = document.querySelector('article') || document.querySelector('main') || document.body;
              var paras = Array.from(art.querySelectorAll('p, h1, h2, h3, li'))
                .map(function(el){ return (el.innerText || '').trim(); })
                .filter(function(t){ return t.length > 25; });
              var text = paras.length > 0 ? paras.join('\n\n') : (art.innerText || '').slice(0, 12000);
              return JSON.stringify({title: title, content: text});
            })();
        """.trimIndent()
        wv.evaluateJavascript(js) { raw ->
            runCatching {
                val decoded = JSONObject("{\"v\":$raw}").getString("v")
                val obj = JSONObject(decoded)
                val title = obj.optString("title").ifBlank { tab.title }
                val content = obj.optString("content").ifBlank { "No se encontró texto principal para modo lectura." }
                _uiState.update {
                    it.copy(readerArticle = ReaderArticle(title = title, content = content, url = tab.url))
                }
            }
        }
    }

    fun closeReaderMode() {
        _uiState.update { it.copy(readerArticle = null) }
    }

    fun shareCurrentPage(context: Context) {
        val tab = _uiState.value.activeTab
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, tab.title)
            putExtra(Intent.EXTRA_TEXT, tab.url)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Compartir enlace"))
    }

    fun clearAllBrowsingData() {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
        webViews.values.forEach { it.clearCache(true) }
        _uiState.update {
            it.copy(
                history = emptyList(),
                accountStatus = AccountStatus(),
                statusMessage = "Caché, cookies e historial eliminados."
            )
        }
    }

    fun exportBackupJson(): String {
        val root = JSONObject()
        val bmArr = JSONArray()
        _uiState.value.bookmarks.forEach {
            bmArr.put(JSONObject().put("title", it.title).put("url", it.url))
        }
        val credArr = JSONArray()
        _uiState.value.credentials.forEach {
            credArr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("site", it.site)
                    .put("username", it.username)
                    .put("password", it.password)
                    .put("note", it.note)
            )
        }
        root.put("bookmarks", bmArr)
        root.put("credentials", credArr)
        return root.toString(2)
    }

    fun setOverlay(overlay: BrowserOverlay) {
        if (overlay == BrowserOverlay.TABS) {
            captureTabPreview(_uiState.value.activeTabId)
        } else if (overlay == BrowserOverlay.SETTINGS) {
            refreshAccountStatus()
            refreshDefaultBrowserStatus()
        } else if (overlay == BrowserOverlay.EXTENSIONS) {
            refreshExtensions()
        }
        _uiState.update { it.copy(activeOverlay = overlay) }
    }

    fun captureTabPreview(tabId: String = _uiState.value.activeTabId) {
        val wv = webViews[tabId] ?: return
        if (wv.width <= 0 || wv.height <= 0) return
        // Compact 240px RGB_565 preview capped to 10 recent tabs (saves ~45 MB Java Bitmap heap on 50+ tabs!)
        val targetWidth = 240
        val scale = targetWidth.toFloat() / wv.width.toFloat()
        val targetHeight = (wv.height * scale).toInt().coerceIn(150, 420)
        captureTabPreviewCanvasFallback(tabId, wv, targetWidth, targetHeight, scale)
    }

    private fun captureTabPreviewCanvasFallback(
        tabId: String,
        wv: WebView,
        targetWidth: Int,
        targetHeight: Int,
        scale: Float
    ) {
        try {
            val bmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.RGB_565)
            val canvas = Canvas(bmp)
            canvas.scale(scale, scale)
            canvas.translate(-wv.scrollX.toFloat(), -wv.scrollY.toFloat())
            wv.draw(canvas)
            val img = bmp.asImageBitmap()
            _uiState.update { state ->
                val merged = LinkedHashMap<String, ImageBitmap>()
                state.tabPreviews.forEach { (k, v) -> if (k != tabId) merged[k] = v }
                merged[tabId] = img
                while (merged.size > 10) {
                    val oldestKey = merged.keys.firstOrNull() ?: break
                    merged.remove(oldestKey)
                }
                state.copy(tabPreviews = merged)
            }
        } catch (_: Throwable) {
        }
    }

    fun dismissStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun setShowDefaultExtIcon(enabled: Boolean) {
        prefs.edit().putBoolean("show_default_ext_toolbar_icon", enabled).apply()
        _uiState.update { it.copy(showDefaultExtIcon = enabled) }
    }

    fun openDefaultExtensionPopup() {
        val target = _uiState.value.extensions.firstOrNull { it.id == "addocks_ext" && it.popupPath != null }
            ?: _uiState.value.extensions.firstOrNull { it.enabled && it.popupPath != null }
        if (target != null) {
            openExtensionPopup(target)
        } else {
            setOverlay(BrowserOverlay.EXTENSIONS)
        }
    }

    fun isYouTubeWatchUrl(url: String): Boolean = ParrotExtBridge.isSupportedMediaUrl(url)

    fun openYouTubeDownloadSheet(url: String = _uiState.value.activeTab.url) {
        _uiState.update {
            it.copy(
                ytDownloadSheetVisible = true,
                ytDownloadLoading = true,
                ytDownloadUrl = url,
                ytDownloadTitle = _uiState.value.activeTab.title,
                ytDownloadError = null,
                ytAudioOptions = emptyList(),
                ytVideoOptions = emptyList()
            )
        }
        ParrotExtBridge.initYtDlAsync(getApplication())
        viewModelScope.launch(Dispatchers.IO) {
            val bridge = ParrotExtBridge(getApplication(), this@BrowserViewModel)
            val raw = kotlinx.coroutines.withTimeoutOrNull(7_000L) { bridge.fetchYouTubeFormats(url) }
                ?: JSONObject().put("ok", false).put("error", "Tiempo de espera agotado. Intenta de nuevo.").toString()
            val json = runCatching { JSONObject(raw) }.getOrNull()
            if (json != null && json.optBoolean("ok", false)) {
                val audioList = mutableListOf<Pair<String, String>>()
                json.optJSONArray("audioOptions")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        audioList.add(o.optString("id") to o.optString("label"))
                    }
                }
                val videoList = mutableListOf<Pair<String, String>>()
                json.optJSONArray("videoOptions")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        videoList.add(o.optString("id") to o.optString("label"))
                    }
                }
                _uiState.update {
                    it.copy(
                        ytDownloadLoading = false,
                        ytDownloadTitle = json.optString("title", it.ytDownloadTitle),
                        ytAudioOptions = audioList,
                        ytVideoOptions = videoList
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        ytDownloadLoading = false,
                        ytDownloadError = json?.optString("error") ?: "No se pudieron obtener los formatos."
                    )
                }
            }
        }
    }

    fun closeYouTubeDownloadSheet() {
        _uiState.update { it.copy(ytDownloadSheetVisible = false) }
    }

    fun dismissActiveDownloadPopup() {
        _uiState.update { it.copy(activeDownloadPopupVisible = false) }
    }

    fun startYouTubeMediaDownload(optionId: String) {
        val url = _uiState.value.ytDownloadUrl
        val rawTitle = _uiState.value.ytDownloadTitle.ifBlank { _uiState.value.activeTab.title }.replace(" - YouTube", "").trim().ifBlank { "Multimedia" }
        val ext = when (optionId) {
            "audio_min", "audio_320" -> "mp3"
            "audio_128" -> "m4a"
            "audio_opus" -> "opus"
            "audio_flac" -> "flac"
            "audio_wav" -> "wav"
            else -> "mp4"
        }
        val displayName = "$rawTitle.$ext"
        _uiState.update {
            it.copy(
                ytDownloadSheetVisible = false,
                activeDownload = ActiveDownloadState(displayName, 1, "Iniciando descarga..."),
                activeDownloadPopupVisible = true
            )
        }
        val app = getApplication<Application>()
        ParrotDownloadService.downloadScope.launch {
            ParrotDownloadService.beginTask(app, displayName, "Preparando descarga...", 1)
            try {
                val bridge = ParrotExtBridge(app, this@BrowserViewModel)
                val raw = bridge.downloadYouTubeMedia(url, optionId, "none") { pct, detail ->
                    val clamped = pct.coerceIn(0, 100)
                    ParrotDownloadService.updateProgress(app, displayName, detail.ifBlank { "$clamped%" }, clamped)
                    _uiState.update { st ->
                        st.copy(activeDownload = ActiveDownloadState(displayName, clamped, detail))
                    }
                }
                val json = runCatching { JSONObject(raw) }.getOrNull()
                val ok = json?.optBoolean("ok", false) == true
                val msg = if (ok) {
                    "Descargado en ${json.optString("file", "Descargas/AdDock")}"
                } else {
                    json?.optString("error") ?: "Error al iniciar la descarga."
                }
                if (ok) {
                    ParrotDownloadService.notifyCompleted(app, displayName, msg)
                }
                _uiState.update {
                    it.copy(
                        statusMessage = msg,
                        activeDownload = if (ok) ActiveDownloadState(displayName, 100, "Completado") else null,
                        activeDownloadPopupVisible = ok
                    )
                }
                if (ok) {
                    kotlinx.coroutines.delay(12_000L)
                    _uiState.update { it.copy(activeDownload = null, activeDownloadPopupVisible = false) }
                }
            } finally {
                ParrotDownloadService.endTask(app)
            }
        }
    }

    fun openExtensionPopup(ext: ExtensionInfo) {
        val popup = ext.popupPath ?: return
        val file = File(ext.rootDir, popup)
        if (file.exists()) {
            _uiState.update { it.copy(activePopupExt = ext) }
        } else {
            _uiState.update { it.copy(statusMessage = "No se encontró el popup de la extensión.") }
        }
    }

    fun closeExtensionPopup() {
        _uiState.update { it.copy(activePopupExt = null) }
    }

    fun reloadExtension(ext: ExtensionInfo) {
        refreshExtensions()
        webViews[_uiState.value.activeTabId]?.reload()
        _uiState.update { it.copy(statusMessage = "Extensión '${ext.name}' recargada.") }
    }

    fun installUnpackedFolder(treeUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val app = getApplication<Application>()
                val docId = DocumentsContract.getTreeDocumentId(treeUri)
                val id = "unpacked_${UUID.randomUUID().toString().take(6)}"
                val targetDir = File(extensionsDir, id).apply { mkdirs() }
                copyDocumentTree(app, treeUri, docId, targetDir)

                val manifestFile = File(targetDir, "manifest.json")
                if (!manifestFile.exists()) {
                    targetDir.deleteRecursively()
                    error("La carpeta seleccionada no contiene manifest.json")
                }
                val manifest = JSONObject(manifestFile.readText())
                val cleanId = manifest.optString("name", id)
                    .lowercase()
                    .replace(Regex("[^a-z0-9]+"), "_")
                    .trim('_')
                    .ifBlank { id }
                val finalDir = File(extensionsDir, cleanId)
                if (finalDir.exists() && finalDir != targetDir) finalDir.deleteRecursively()
                targetDir.renameTo(finalDir)

                val meta = JSONObject().apply {
                    put("id", cleanId)
                    put("enabled", true)
                    put("content_root", finalDir.absolutePath)
                }
                File(finalDir, "parrot_meta.json").writeText(meta.toString())
                manifest.optString("name", cleanId)
            }.onSuccess { extName ->
                refreshExtensions()
                _uiState.update { it.copy(statusMessage = "Extensión descomprimida '$extName' cargada.") }
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = "Error al cargar carpeta: ${err.message}") }
            }
        }
    }

    private fun copyDocumentTree(
        context: Context,
        treeUri: Uri,
        parentDocId: String,
        destDir: File
    ) {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        context.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            ),
            null,
            null,
            null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val childId = cursor.getString(0)
                val name = cursor.getString(1)
                val mime = cursor.getString(2)
                val outTarget = File(destDir, name)
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    outTarget.mkdirs()
                    copyDocumentTree(context, treeUri, childId, outTarget)
                } else {
                    val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                    context.contentResolver.openInputStream(fileUri)?.use { input ->
                        outTarget.outputStream().use { output -> input.copyTo(output) }
                    }
                }
            }
        }
    }

    private fun interceptYouTubeUrl(url: String): String? {
        val low = url.lowercase()
        if (low.contains("classic=1") || low.contains("studio.youtube.com") || low.contains("music.youtube.com") ||
            low.contains("accounts.google.com") || low.contains("/embed/") || low.contains("/account") || low.contains("/signin")
        ) return null
        val port = ParrotMusicServer.PORT
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
        val host = uri.host?.lowercase().orEmpty()
        if (host == "youtu.be") {
            val id = uri.lastPathSegment.orEmpty()
            if (id.length >= 8) return "http://127.0.0.1:$port/player?mode=youtube&v=$id"
        }
        if (host == "youtube.com" || host == "www.youtube.com" || host == "m.youtube.com") {
            val path = uri.path.orEmpty()
            if (path.startsWith("/shorts/")) {
                val id = path.removePrefix("/shorts/").substringBefore("/")
                return if (id.length >= 8) "http://127.0.0.1:$port/player?mode=youtube&shorts=1&v=$id"
                else "http://127.0.0.1:$port/player?mode=youtube&shorts=1"
            }
            val v = uri.getQueryParameter("v").orEmpty()
            if (v.length >= 8) return "http://127.0.0.1:$port/player?mode=youtube&v=$v"
            val sq = uri.getQueryParameter("search_query").orEmpty()
            if (sq.isNotBlank()) return "http://127.0.0.1:$port/player?mode=youtube&q=${Uri.encode(sq)}"
            if (path.startsWith("/@")) {
                val ch = path.removePrefix("/@").substringBefore("/")
                if (ch.isNotBlank()) return "http://127.0.0.1:$port/player?mode=youtube&ch=${Uri.encode(ch)}"
            }
            if (path.isBlank() || path == "/") {
                return "http://127.0.0.1:$port/player?mode=youtube"
            }
        }
        return null
    }

    fun navigateActiveTab(rawInput: String) {
        val low = rawInput.trim().lowercase()
        val rawResolved = when (low) {
            "parrot://youtube", "parrot://yt" -> "http://127.0.0.1:${ParrotMusicServer.PORT}/player?mode=youtube"
            "parrot://ytmusic", "parrot://youtubemusic" -> "http://127.0.0.1:${ParrotMusicServer.PORT}/player?mode=ytmusic"
            "parrot://spotify" -> "http://127.0.0.1:${ParrotMusicServer.PORT}/player?mode=spotify"
            else -> RustCore.resolveInput(rawInput, _uiState.value.searchEngine.key)
        }
        val resolved = interceptYouTubeUrl(rawResolved) ?: rawResolved
        val tabId = _uiState.value.activeTabId
        _uiState.update { state ->
            state.copy(
                activeOverlay = BrowserOverlay.NONE,
                tabs = state.tabs.map { if (it.id == tabId) it.copy(url = resolved) else it }
            )
        }
        webViews[tabId]?.let { wv ->
            val tab = _uiState.value.tabs.firstOrNull { it.id == tabId }
            wv.settings.userAgentString = desktopUserAgentFor(
                url = resolved,
                defaultUa = _uiState.value.uaProfile.ua,
                isDesktop = tab?.isDesktop == true
            )
            wv.loadUrl(resolved)
        }
    }

    fun newTab(url: String? = null, isIncognito: Boolean = false) {
        captureTabPreview(_uiState.value.activeTabId)
        val targetUrl = url ?: "parrot://newtab"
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
        onTabFocused(id)
    }

    fun selectTab(tabId: String) {
        if (tabId != _uiState.value.activeTabId) {
            captureTabPreview(_uiState.value.activeTabId)
        }
        _uiState.update { it.copy(activeTabId = tabId, activeOverlay = BrowserOverlay.NONE) }
        onTabFocused(tabId)
    }

    fun closeTab(tabId: String) {
        val closingTab = _uiState.value.tabs.firstOrNull { it.id == tabId }
        hibernatedTabBundles.remove(tabId)
        hibernatedTabScrollY.remove(tabId)
        tabLruOrder.remove(tabId)
        if (activeMediaTabId == tabId) activeMediaTabId = ""
        val wv = webViews.remove(tabId)
        wv?.onPause()
        wv?.stopLoading()
        wv?.loadUrl("about:blank")
        wv?.removeAllViews()
        wv?.destroy()

        _uiState.update { state ->
            val nextClosed = if (closingTab != null && !closingTab.isIncognito) {
                (listOf(closingTab) + state.closedTabs).take(10)
            } else {
                state.closedTabs
            }
            val nextPreviews = state.tabPreviews - tabId
            val remaining = state.tabs.filterNot { it.id == tabId }
            if (remaining.isEmpty()) {
                val fresh = BrowserTab(
                    id = "tab-${UUID.randomUUID().toString().take(8)}",
                    title = state.searchEngine.label,
                    url = state.searchEngine.homeUrl
                )
                state.copy(tabs = listOf(fresh), activeTabId = fresh.id, closedTabs = nextClosed, tabPreviews = nextPreviews)
            } else {
                val nextActive = if (state.activeTabId == tabId) remaining.last().id else state.activeTabId
                state.copy(tabs = remaining, activeTabId = nextActive, closedTabs = nextClosed, tabPreviews = nextPreviews)
            }
        }
    }

    fun reopenLastClosedTab() {
        val last = _uiState.value.closedTabs.firstOrNull() ?: return
        _uiState.update { it.copy(closedTabs = it.closedTabs.drop(1)) }
        newTab(url = last.url, isIncognito = false)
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
        canGoForward: Boolean? = null,
        isAtTop: Boolean? = null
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
                            canGoForward = canGoForward ?: t.canGoForward,
                            isAtTop = isAtTop ?: t.isAtTop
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

    fun openExternalLink(url: String) {
        val clean = url.trim()
        if (!clean.startsWith("http://", ignoreCase = true) && !clean.startsWith("https://", ignoreCase = true)) return
        val cur = _uiState.value
        val active = cur.activeTab
        if (active.url == clean) {
            _uiState.update { it.copy(activeOverlay = BrowserOverlay.NONE) }
            return
        }
        if (active.url == "parrot://newtab" || active.url.isBlank()) {
            _uiState.update { it.copy(activeOverlay = BrowserOverlay.NONE) }
            navigateActiveTab(clean)
        } else {
            newTab(url = clean, isIncognito = false)
            _uiState.update { it.copy(activeOverlay = BrowserOverlay.NONE) }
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

    // ==================== READING LIST (Chrome / Edge) ====================
    private fun loadReadingList(): List<ReadingListItem> = runCatching {
        val raw = prefs.getString("reading_list_json", "[]") ?: "[]"
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            ReadingListItem(
                id = o.optString("id", "rl-$i"),
                title = o.optString("title"),
                url = o.optString("url"),
                read = o.optBoolean("read", false),
                timestamp = o.optLong("timestamp", 0L)
            )
        }
    }.getOrDefault(emptyList())

    private fun saveReadingList(list: List<ReadingListItem>) {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("title", r.title)
                put("url", r.url)
                put("read", r.read)
                put("timestamp", r.timestamp)
            })
        }
        prefs.edit().putString("reading_list_json", arr.toString()).apply()
    }

    fun addUrlToReadingList(title: String, url: String) {
        if (!url.startsWith("http")) {
            _uiState.update { it.copy(statusMessage = "Enlace no válido para Lista de lectura.") }
            return
        }
        if (_uiState.value.readingList.any { it.url == url }) {
            _uiState.update { it.copy(statusMessage = "Esta página ya está en tu Lista de lectura.") }
            return
        }
        val item = ReadingListItem(
            id = "rl-${System.currentTimeMillis()}",
            title = title.ifBlank { url },
            url = url,
            read = false,
            timestamp = System.currentTimeMillis()
        )
        val next = listOf(item) + _uiState.value.readingList
        saveReadingList(next)
        _uiState.update { it.copy(readingList = next, statusMessage = "Guardado en Lista de lectura.") }
    }

    fun addCurrentToReadingList() {
        val tab = _uiState.value.activeTab
        addUrlToReadingList(tab.title, tab.url)
    }

    fun toggleReadingListRead(id: String) {
        val next = _uiState.value.readingList.map { if (it.id == id) it.copy(read = !it.read) else it }
        saveReadingList(next)
        _uiState.update { it.copy(readingList = next) }
    }

    fun removeReadingListItem(id: String) {
        val next = _uiState.value.readingList.filterNot { it.id == id }
        saveReadingList(next)
        _uiState.update { it.copy(readingList = next) }
    }

    // ==================== COLLECTIONS (Edge) ====================
    private fun loadCollections(): List<CollectionGroup> = runCatching {
        val raw = prefs.getString("collections_json", "[]") ?: "[]"
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val itemsArr = o.optJSONArray("items") ?: JSONArray()
            val items = (0 until itemsArr.length()).map { j ->
                val itObj = itemsArr.getJSONObject(j)
                CollectionItem(
                    id = itObj.optString("id", "ci-$j"),
                    kind = itObj.optString("kind", "link"),
                    title = itObj.optString("title"),
                    url = itObj.optString("url"),
                    note = itObj.optString("note")
                )
            }
            CollectionGroup(id = o.optString("id", "col-$i"), name = o.optString("name"), items = items)
        }
    }.getOrDefault(emptyList())

    private fun saveCollections(cols: List<CollectionGroup>) {
        val arr = JSONArray()
        cols.forEach { c ->
            val itemsArr = JSONArray()
            c.items.forEach { it ->
                itemsArr.put(JSONObject().apply {
                    put("id", it.id)
                    put("kind", it.kind)
                    put("title", it.title)
                    put("url", it.url)
                    put("note", it.note)
                })
            }
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("items", itemsArr)
            })
        }
        prefs.edit().putString("collections_json", arr.toString()).apply()
    }

    fun createCollection(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val next = listOf(CollectionGroup(id = "col-${System.currentTimeMillis()}", name = clean)) + _uiState.value.collections
        saveCollections(next)
        _uiState.update { it.copy(collections = next, statusMessage = "Colección '$clean' creada.") }
    }

    fun deleteCollection(id: String) {
        val next = _uiState.value.collections.filterNot { it.id == id }
        saveCollections(next)
        _uiState.update { it.copy(collections = next) }
    }

    fun addCurrentPageToCollection(collectionId: String) {
        val tab = _uiState.value.activeTab
        if (!tab.url.startsWith("http")) {
            _uiState.update { it.copy(statusMessage = "Abre una página web primero.") }
            return
        }
        val item = CollectionItem(
            id = "ci-${System.currentTimeMillis()}",
            kind = "link",
            title = tab.title.ifBlank { tab.url },
            url = tab.url
        )
        val next = _uiState.value.collections.map { c ->
            if (c.id == collectionId) c.copy(items = listOf(item) + c.items) else c
        }
        saveCollections(next)
        _uiState.update { it.copy(collections = next, statusMessage = "Página añadida a la colección.") }
    }

    fun addNoteToCollection(collectionId: String, note: String) {
        val clean = note.trim()
        if (clean.isEmpty()) return
        val item = CollectionItem(
            id = "cn-${System.currentTimeMillis()}",
            kind = "note",
            title = "Nota",
            note = clean
        )
        val next = _uiState.value.collections.map { c ->
            if (c.id == collectionId) c.copy(items = listOf(item) + c.items) else c
        }
        saveCollections(next)
        _uiState.update { it.copy(collections = next, statusMessage = "Nota guardada.") }
    }

    fun removeCollectionItem(collectionId: String, itemId: String) {
        val next = _uiState.value.collections.map { c ->
            if (c.id == collectionId) c.copy(items = c.items.filterNot { it.id == itemId }) else c
        }
        saveCollections(next)
        _uiState.update { it.copy(collections = next) }
    }

    fun openAllInCollection(collectionId: String) {
        val col = _uiState.value.collections.firstOrNull { it.id == collectionId } ?: return
        val links = col.items.filter { it.kind == "link" && it.url.startsWith("http") }.take(8)
        if (links.isEmpty()) return
        links.forEach { link -> newTab(url = link.url, isIncognito = false) }
        setOverlay(BrowserOverlay.NONE)
    }

    // ==================== ADVANCED TAB ACTIONS ====================
    fun togglePinTab(tabId: String) {
        _uiState.update { st ->
            val updated = st.tabs.map { if (it.id == tabId) it.copy(isPinned = !it.isPinned) else it }
            val sorted = updated.sortedByDescending { it.isPinned }
            st.copy(tabs = sorted)
        }
        saveSessionTabs()
    }

    fun duplicateTab(tabId: String) {
        val src = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return
        newTab(url = src.url, isIncognito = src.isIncognito)
        _uiState.update { it.copy(statusMessage = "Pestaña duplicada.") }
    }

    fun toggleMuteTab(tabId: String) {
        var nowMuted = false
        _uiState.update { st ->
            st.copy(tabs = st.tabs.map { t ->
                if (t.id == tabId) {
                    nowMuted = !t.isMuted
                    t.copy(isMuted = nowMuted)
                } else t
            })
        }
        val js = "document.querySelectorAll('video,audio').forEach(function(m){m.muted=${nowMuted};});"
        webViews[tabId]?.evaluateJavascript(js, null)
        _uiState.update { it.copy(statusMessage = if (nowMuted) "Sitio silenciado." else "Sonido activado.") }
    }

    fun closeOtherTabs(keepId: String) {
        val st = _uiState.value
        val toRemove = st.tabs.filter { it.id != keepId && !it.isPinned }
        toRemove.forEach { t ->
            webViews.remove(t.id)?.destroy()
        }
        val kept = st.tabs.filter { it.id == keepId || it.isPinned }
        _uiState.update {
            it.copy(
                tabs = kept,
                activeTabId = keepId,
                closedTabs = (it.closedTabs + toRemove).takeLast(15),
                statusMessage = if (toRemove.isNotEmpty()) "${toRemove.size} pestaña(s) cerrada(s)." else null
            )
        }
        saveSessionTabs()
    }

    // ==================== IN-PAGE GOOGLE TRANSLATE ====================
    fun translateActivePage() {
        val wv = webViews[_uiState.value.activeTabId] ?: run {
            _uiState.update { it.copy(statusMessage = "Abre una página web para traducirla.") }
            return
        }
        _uiState.update { it.copy(statusMessage = "Traduciendo página al español...") }
        val extractJs = """
            (function(){
              var nodes = [];
              var walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT, null);
              var n;
              while ((n = walker.nextNode()) && nodes.length < 180) {
                var p = n.parentElement;
                if (!p) continue;
                var tag = p.tagName;
                if (tag === 'SCRIPT' || tag === 'STYLE' || tag === 'NOSCRIPT' || tag === 'CODE' || tag === 'PRE') continue;
                var t = (n.nodeValue || '').trim();
                if (t.length >= 3 && t.length <= 360) nodes.push(n);
              }
              window.__parrotTransNodes = nodes;
              return JSON.stringify(nodes.map(function(x){ return x.nodeValue.trim(); }));
            })();
        """.trimIndent()
        wv.evaluateJavascript(extractJs) { raw ->
            viewModelScope.launch(Dispatchers.IO) {
                val texts = runCatching {
                    val decoded = JSONTokenerUnwrap(raw)
                    val arr = JSONArray(decoded)
                    (0 until arr.length()).map { arr.optString(it) }
                }.getOrDefault(emptyList())
                if (texts.isEmpty()) {
                    _uiState.update { it.copy(statusMessage = "No se encontró texto traducible en esta página.") }
                    return@launch
                }
                val translated = mutableListOf<String>()
                val chunkSize = 25
                val sep = "\n|||\n"
                for (i in texts.indices step chunkSize) {
                    val chunk = texts.subList(i, minOf(i + chunkSize, texts.size))
                    val joined = chunk.joinToString(sep)
                    val resChunk = runCatching {
                        val enc = URLEncoder.encode(joined, "UTF-8")
                        val conn = URL("https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=es&dt=t&q=$enc")
                            .openConnection() as HttpURLConnection
                        conn.connectTimeout = 8000
                        conn.readTimeout = 8000
                        conn.setRequestProperty("User-Agent", UserAgentProfile.CHROME_MOBILE.ua)
                        val body = conn.inputStream.bufferedReader().readText()
                        val root = JSONArray(body)
                        val segs = root.getJSONArray(0)
                        val sb = StringBuilder()
                        for (k in 0 until segs.length()) {
                            sb.append(segs.getJSONArray(k).optString(0))
                        }
                        sb.toString().split(Regex("\\s*\\|\\|\\|\\s*"))
                    }.getOrNull()
                    if (resChunk != null && resChunk.size == chunk.size) {
                        translated.addAll(resChunk)
                    } else {
                        translated.addAll(chunk)
                    }
                }
                val arrJson = JSONArray(translated).toString()
                Handler(Looper.getMainLooper()).post {
                    val applyJs = """
                        (function(arr){
                          var nodes = window.__parrotTransNodes || [];
                          for (var i = 0; i < Math.min(nodes.length, arr.length); i++) {
                            if (arr[i]) nodes[i].nodeValue = arr[i];
                          }
                        })($arrJson);
                    """.trimIndent()
                    wv.evaluateJavascript(applyJs, null)
                    _uiState.update { it.copy(statusMessage = "Página traducida al español.") }
                }
            }
        }
    }

    private fun JSONTokenerUnwrap(raw: String?): String {
        if (raw.isNullOrBlank() || raw == "null") return "[]"
        return if (raw.startsWith("\"") && raw.endsWith("\"")) {
            JSONObject("{\"v\":$raw}").optString("v", "[]")
        } else raw
    }

    // ==================== READ ALOUD (Edge Native TTS) ====================
    fun toggleReadAloud() {
        if (_uiState.value.isReadingAloud) {
            stopReadAloud()
            return
        }
        val wv = webViews[_uiState.value.activeTabId] ?: run {
            _uiState.update { it.copy(statusMessage = "Abre una página web para leer en voz alta.") }
            return
        }
        val js = "(function(){ var el = document.querySelector('article, main') || document.body; return (el && el.innerText ? el.innerText : '').replace(/\\s+/g,' ').trim().slice(0, 3800); })();"
        wv.evaluateJavascript(js) { raw ->
            val text = runCatching {
                if (raw.isNullOrBlank() || raw == "null") "" else JSONObject("{\"v\":$raw}").optString("v", "")
            }.getOrDefault("")
            if (text.length < 10) {
                _uiState.update { it.copy(statusMessage = "No hay suficiente texto para leer en esta página.") }
                return@evaluateJavascript
            }
            speakText(text)
        }
    }

    private fun speakText(text: String) {
        val startSpeak = {
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _uiState.update { it.copy(isReadingAloud = true) }
                }
                override fun onDone(utteranceId: String?) {
                    _uiState.update { it.copy(isReadingAloud = false) }
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _uiState.update { it.copy(isReadingAloud = false) }
                }
            })
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "parrot_read_aloud")
            _uiState.update { it.copy(isReadingAloud = true, statusMessage = "Leyendo página en voz alta...") }
        }
        if (tts != null && ttsReady) {
            startSpeak()
        } else {
            tts = TextToSpeech(getApplication()) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    tts?.language = Locale.getDefault()
                    startSpeak()
                } else {
                    _uiState.update { it.copy(statusMessage = "No se pudo iniciar la síntesis de voz.") }
                }
            }
        }
    }

    fun stopReadAloud() {
        runCatching { tts?.stop() }
        _uiState.update { it.copy(isReadingAloud = false) }
    }

    // ==================== SITE INFO & QR SHARE ====================
    fun setSiteInfoSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(siteInfoSheetVisible = visible) }
    }

    fun clearCurrentSiteCookies() {
        val url = _uiState.value.activeTab.url
        val host = runCatching { Uri.parse(url).host.orEmpty() }.getOrDefault("")
        if (host.isNotBlank()) {
            val cm = CookieManager.getInstance()
            val raw = cm.getCookie(url).orEmpty()
            raw.split(";").forEach { part ->
                val name = part.substringBefore("=").trim()
                if (name.isNotEmpty()) {
                    cm.setCookie("https://$host", "$name=; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/")
                }
            }
            cm.flush()
            WebStorage.getInstance().deleteOrigin("https://$host")
            _uiState.update { it.copy(siteInfoSheetVisible = false, statusMessage = "Cookies de $host limpiadas.") }
            reload()
        }
    }

    fun openQrForUrl(targetUrl: String) {
        val url = targetUrl.takeIf { it.startsWith("http") } ?: "https://github.com/TRYN28/Parrot"
        _uiState.update { it.copy(siteInfoSheetVisible = false, qrDialogUrl = url, qrBitmap = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val bmp = runCatching {
                val enc = URLEncoder.encode(url, "UTF-8")
                val conn = URL("https://api.qrserver.com/v1/create-qr-code/?size=280x280&margin=8&data=$enc")
                    .openConnection() as HttpURLConnection
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                conn.inputStream.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            if (bmp != null) {
                _uiState.update { it.copy(qrBitmap = bmp.asImageBitmap()) }
            }
        }
    }

    fun openQrForCurrentPage() {
        openQrForUrl(_uiState.value.activeTab.url)
    }

    fun closeQrDialog() {
        _uiState.update { it.copy(qrDialogUrl = null, qrBitmap = null) }
    }

    // ==================== PROFILES & STARTUP MODE ====================
    private fun loadProfiles(): List<UserProfile> = runCatching {
        val raw = prefs.getString("profiles_json", "") ?: ""
        if (raw.isBlank()) return defaultProfiles()
        val arr = JSONArray(raw)
        if (arr.length() == 0) return defaultProfiles()
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            UserProfile(
                id = o.optString("id", "prof-$i"),
                name = o.optString("name", "Principal"),
                email = o.optString("email"),
                provider = o.optString("provider", "local"),
                avatarColorHex = o.optLong("color", 0xFF3A6B88),
                syncEnabled = o.optBoolean("sync", false),
                avatarDataUrl = o.optString("avatar_data", ""),
                googleAvatarUrl = o.optString("google_avatar", "")
            )
        }
    }.getOrDefault(defaultProfiles())

    private fun saveProfiles(list: List<UserProfile>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("email", p.email)
                put("provider", p.provider)
                put("color", p.avatarColorHex)
                put("sync", p.syncEnabled)
                put("avatar_data", p.avatarDataUrl)
                put("google_avatar", p.googleAvatarUrl)
            })
        }
        prefs.edit().putString("profiles_json", arr.toString()).apply()
    }

    fun setActiveProfileAvatarFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val dataUrl = runCatching {
                val input = getApplication<Application>().contentResolver.openInputStream(uri) ?: return@runCatching null
                val rawBmp = input.use { android.graphics.BitmapFactory.decodeStream(it) } ?: return@runCatching null
                val size = minOf(rawBmp.width, rawBmp.height)
                val x = (rawBmp.width - size) / 2
                val y = (rawBmp.height - size) / 2
                val square = android.graphics.Bitmap.createBitmap(rawBmp, x, y, size, size)
                val scaled = android.graphics.Bitmap.createScaledBitmap(square, 128, 128, true)
                val baos = java.io.ByteArrayOutputStream()
                scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, baos)
                val b64 = android.util.Base64.encodeToString(baos.toByteArray(), android.util.Base64.NO_WRAP)
                if (square !== rawBmp) square.recycle()
                if (scaled !== square) scaled.recycle()
                rawBmp.recycle()
                "data:image/jpeg;base64,$b64"
            }.getOrNull() ?: return@launch

            val activeId = _uiState.value.activeProfileId
            val next = _uiState.value.profiles.map {
                if (it.id == activeId) it.copy(avatarDataUrl = dataUrl) else it
            }
            saveProfiles(next)
            _uiState.update { it.copy(profiles = next, statusMessage = "Foto de perfil actualizada.") }
            val connectedDev = _uiState.value.connectedRemoteDevice
            if (connectedDev != null) {
                ParrotRemoteClient.sendConnect(connectedDev, currentRemoteControllerProfile(), _uiState.value.remotePin)
            }
        }
    }

    fun clearActiveProfileCustomAvatar() {
        val activeId = _uiState.value.activeProfileId
        val next = _uiState.value.profiles.map {
            if (it.id == activeId) it.copy(avatarDataUrl = "") else it
        }
        saveProfiles(next)
        _uiState.update { it.copy(profiles = next, statusMessage = "Foto personalizada eliminada.") }
        val connectedDev = _uiState.value.connectedRemoteDevice
        if (connectedDev != null) {
            viewModelScope.launch(Dispatchers.IO) {
                ParrotRemoteClient.sendConnect(connectedDev, currentRemoteControllerProfile(), _uiState.value.remotePin)
            }
        }
    }

    fun updateDetectedGoogleProfile(name: String, email: String, avatarUrl: String) {
        val cleanAvatar = avatarUrl.trim()
        val cleanEmail = email.trim()
        val cleanName = name.trim()
        if (cleanAvatar.isBlank() && cleanEmail.isBlank()) return
        val activeId = _uiState.value.activeProfileId
        var changed = false
        val next = _uiState.value.profiles.map { p ->
            if (p.id == activeId) {
                val newG = if (cleanAvatar.startsWith("http")) cleanAvatar else p.googleAvatarUrl
                val newEmail = if (p.email.isBlank() && cleanEmail.isNotBlank()) cleanEmail else p.email
                val newName = if (p.name == "Principal" && cleanName.isNotBlank()) cleanName else p.name
                val newProvider = if (cleanAvatar.startsWith("http") || cleanEmail.isNotBlank()) "google" else p.provider
                if (newG != p.googleAvatarUrl || newEmail != p.email || newName != p.name) {
                    changed = true
                    p.copy(name = newName, email = newEmail, provider = newProvider, googleAvatarUrl = newG)
                } else p
            } else p
        }
        if (changed) {
            saveProfiles(next)
            _uiState.update { it.copy(profiles = next) }
        }
    }

    private fun currentRemoteControllerProfile(): RemoteControllerProfile {
        val st = _uiState.value
        val activeProf = st.profiles.firstOrNull { it.id == st.activeProfileId } ?: st.profiles.firstOrNull()
        val profName = activeProf?.name?.trim().orEmpty().ifBlank { "Parrot Android" }
        val acc = st.remoteAccount.trim().ifBlank { activeProf?.email?.trim().orEmpty() }
        val colorHex = String.format("#%06X", (0xFFFFFF and (activeProf?.avatarColorHex ?: 0xFF3A6B88).toInt()))
        val model = android.os.Build.MODEL?.trim().orEmpty().ifBlank { "Android" }
        return RemoteControllerProfile(
            profileName = profName,
            account = acc,
            deviceName = model,
            avatar = activeProf?.effectiveAvatar.orEmpty(),
            avatarColorHex = colorHex,
            localIp = ParrotRemoteClient.getLocalIpv4()
        )
    }

    fun createProfile(name: String, colorHex: Long = 0xFF3A6B88) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val id = "prof-${System.currentTimeMillis()}"
        val next = _uiState.value.profiles + UserProfile(id = id, name = clean, avatarColorHex = colorHex)
        saveProfiles(next)
        prefs.edit().putString("active_profile_id", id).apply()
        _uiState.update { it.copy(profiles = next, activeProfileId = id, statusMessage = "Perfil '$clean' creado.") }
    }

    fun switchProfile(id: String) {
        val prof = _uiState.value.profiles.firstOrNull { it.id == id } ?: return
        prefs.edit().putString("active_profile_id", id).apply()
        _uiState.update { it.copy(activeProfileId = id, statusMessage = "Perfil activo: ${prof.name}") }
    }

    fun toggleProfileSync(id: String) {
        val next = _uiState.value.profiles.map { if (it.id == id) it.copy(syncEnabled = !it.syncEnabled) else it }
        saveProfiles(next)
        _uiState.update { it.copy(profiles = next) }
    }

    fun deleteProfile(id: String) {
        if (_uiState.value.profiles.size <= 1) return
        val next = _uiState.value.profiles.filterNot { it.id == id }
        val nextActive = if (_uiState.value.activeProfileId == id) next.first().id else _uiState.value.activeProfileId
        saveProfiles(next)
        prefs.edit().putString("active_profile_id", nextActive).apply()
        _uiState.update { it.copy(profiles = next, activeProfileId = nextActive) }
    }

    fun setStartupMode(mode: String) {
        val clean = if (mode == "continue") "continue" else "new_tab"
        prefs.edit().putString("startup_mode", clean).apply()
        _uiState.update { it.copy(startupMode = clean) }
        saveSessionTabs()
    }

    private fun saveSessionTabs() {
        val urls = _uiState.value.tabs.filter { !it.isIncognito && it.url.startsWith("http") }.take(10)
        val arr = JSONArray()
        urls.forEach { t ->
            arr.put(JSONObject().apply {
                put("title", t.title)
                put("url", t.url)
                put("pinned", t.isPinned)
            })
        }
        prefs.edit().putString("saved_session_tabs_json", arr.toString()).apply()
    }

    private fun loadSavedSessionTabs(): List<BrowserTab> = runCatching {
        val raw = prefs.getString("saved_session_tabs_json", "[]") ?: "[]"
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            BrowserTab(
                id = "tab-restored-$i",
                title = o.optString("title", "Pestaña"),
                url = o.optString("url", "parrot://newtab"),
                isPinned = o.optBoolean("pinned", false)
            )
        }
    }.getOrDefault(emptyList())

    override fun onCleared() {
        super.onCleared()
        saveSessionTabs()
        remotePollJob?.cancel()
        runCatching { tts?.stop(); tts?.shutdown() }
    }

    // ==================== PARROT REMOTE CONTROL (Android -> Desktop) ====================
    fun setRemoteControlEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("remote_control_enabled", enabled).apply()
        _uiState.update { it.copy(remoteControlEnabled = enabled) }
        if (enabled) {
            scanRemoteDesktopDevices()
        } else {
            disconnectRemoteDevice()
        }
    }

    fun setRemoteAccount(account: String) {
        val clean = account.trim()
        prefs.edit().putString("remote_account", clean).apply()
        _uiState.update { it.copy(remoteAccount = clean, statusMessage = "Cuenta de Control Remoto guardada.") }
    }

    fun scanRemoteDesktopDevices() {
        _uiState.update { it.copy(remoteScanning = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val found = ParrotRemoteClient.discoverDesktopDevices(2200)
            val myAcc = _uiState.value.remoteAccount.trim().lowercase()
            val sorted = found.sortedByDescending { dev ->
                myAcc.isNotEmpty() && dev.account.trim().lowercase() == myAcc
            }
            _uiState.update {
                it.copy(
                    remoteDevices = sorted,
                    remoteScanning = false,
                    statusMessage = if (sorted.isEmpty()) "No se encontraron PCs Parrot en tu red Wi-Fi." else null
                )
            }
        }
    }

    fun connectRemoteManualIp(ip: String, pin: String = "") {
        val cleanIp = ip.trim()
        if (cleanIp.isEmpty()) return
        _uiState.update { it.copy(remoteScanning = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val dev = ParrotRemoteClient.probeManualHost(cleanIp)
            _uiState.update { it.copy(remoteScanning = false) }
            if (dev != null) {
                connectRemoteDevice(dev, pin)
            } else {
                _uiState.update { it.copy(statusMessage = "No se encontró Parrot Desktop en $cleanIp") }
            }
        }
    }

    fun dismissRemotePinPrompt() {
        _uiState.update { it.copy(remotePinPromptDevice = null) }
    }

    fun connectRemoteDevice(device: RemoteDesktopDevice, pin: String = "") {
        viewModelScope.launch(Dispatchers.IO) {
            val controller = currentRemoteControllerProfile()
            val st = ParrotRemoteClient.fetchStatus(device, controller, pin)
            if (st.ok) {
                ParrotRemoteClient.sendConnect(device, controller, pin)
                _uiState.update {
                    it.copy(
                        connectedRemoteDevice = device,
                        remotePin = pin,
                        remotePinPromptDevice = null,
                        remoteStatus = st,
                        activeOverlay = BrowserOverlay.REMOTE,
                        statusMessage = "Conectado a ${device.deviceName}"
                    )
                }
                refreshRemoteThumbnailIfNeeded(st.thumbnail)
                startRemotePolling()
            } else if (st.requiresPin) {
                _uiState.update {
                    it.copy(
                        remotePinPromptDevice = device,
                        statusMessage = st.error ?: "Ingresa el PIN de ${device.deviceName}"
                    )
                }
            } else {
                _uiState.update { it.copy(statusMessage = st.error ?: "No se pudo conectar con ${device.deviceName}") }
            }
        }
    }

    fun disconnectRemoteDevice() {
        val prevDev = _uiState.value.connectedRemoteDevice
        val prevPin = _uiState.value.remotePin
        if (prevDev != null) {
            val controller = currentRemoteControllerProfile()
            viewModelScope.launch(Dispatchers.IO) {
                ParrotRemoteClient.sendDisconnect(prevDev, controller, prevPin)
            }
        }
        remotePollJob?.cancel()
        remotePollJob = null
        lastRemoteThumbUrl = ""
        _uiState.update {
            it.copy(
                connectedRemoteDevice = null,
                remotePin = "",
                remoteStatus = RemotePlayerStatus(),
                remoteThumbBitmap = null
            )
        }
    }

    private fun startRemotePolling() {
        remotePollJob?.cancel()
        remotePollJob = viewModelScope.launch(Dispatchers.IO) {
            while (true) {
                val cur = _uiState.value
                val dev = cur.connectedRemoteDevice ?: break
                if (cur.activeOverlay == BrowserOverlay.REMOTE) {
                    val st = ParrotRemoteClient.fetchStatus(dev, currentRemoteControllerProfile(), cur.remotePin)
                    if (st.ok) {
                        val mergedResults = if (st.searchResults.isNotEmpty()) st.searchResults else cur.remoteStatus.searchResults
                        _uiState.update { it.copy(remoteStatus = st.copy(searchResults = mergedResults)) }
                        refreshRemoteThumbnailIfNeeded(st.thumbnail)
                    }
                }
                delay(1200L)
            }
        }
    }

    private fun refreshRemoteThumbnailIfNeeded(url: String) {
        if (url.isBlank() || url == lastRemoteThumbUrl) return
        lastRemoteThumbUrl = url
        viewModelScope.launch(Dispatchers.IO) {
            val bmp = ParrotRemoteClient.downloadThumbnail(url)
            if (bmp != null) {
                _uiState.update { it.copy(remoteThumbBitmap = bmp.asImageBitmap()) }
            }
        }
    }

    fun sendRemoteFastInput(action: String, extras: Map<String, Any> = emptyMap()) {
        val cur = _uiState.value
        val dev = cur.connectedRemoteDevice ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val payload = JSONObject().apply {
                put("action", action)
                extras.forEach { (k, v) -> put(k, v) }
            }
            ParrotRemoteClient.sendCommand(dev, currentRemoteControllerProfile(), cur.remotePin, payload)
        }
    }

    fun sendRemoteCommand(action: String, extras: Map<String, Any> = emptyMap()) {
        val cur = _uiState.value
        val dev = cur.connectedRemoteDevice ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val controller = currentRemoteControllerProfile()
            val payload = JSONObject().apply {
                put("action", action)
                extras.forEach { (k, v) -> put(k, v) }
            }
            ParrotRemoteClient.sendCommand(dev, controller, cur.remotePin, payload)
            delay(250L)
            val st = ParrotRemoteClient.fetchStatus(dev, controller, cur.remotePin)
            if (st.ok) {
                val mergedResults = if (st.searchResults.isNotEmpty()) st.searchResults else _uiState.value.remoteStatus.searchResults
                _uiState.update { it.copy(remoteStatus = st.copy(searchResults = mergedResults)) }
                refreshRemoteThumbnailIfNeeded(st.thumbnail)
            }
        }
    }

    fun searchRemoteMusic(query: String) {
        val q = query.trim()
        val cur = _uiState.value
        val dev = cur.connectedRemoteDevice ?: return
        if (q.isEmpty()) return
        _uiState.update { it.copy(remoteSearching = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val resp = ParrotRemoteClient.sendCommand(
                dev,
                currentRemoteControllerProfile(),
                cur.remotePin,
                JSONObject().apply {
                    put("action", "search")
                    put("query", q)
                }
            )
            val arr = resp?.optJSONArray("results") ?: JSONArray()
            var results = (0 until arr.length()).map { i ->
                val r = arr.getJSONObject(i)
                RemoteSearchResult(
                    videoId = r.optString("video_id"),
                    title = r.optString("title"),
                    channel = r.optString("channel"),
                    duration = r.optString("duration"),
                    thumbnail = r.optString("thumbnail"),
                    url = r.optString("url")
                )
            }
            if (results.isEmpty()) {
                results = ParrotRemoteClient.searchYouTubeDirect(q)
            }
            _uiState.update {
                it.copy(
                    remoteSearching = false,
                    remoteStatus = it.remoteStatus.copy(searchResults = results),
                    statusMessage = if (results.isEmpty()) "No se encontraron resultados para \"$q\"." else null
                )
            }
            loadRemoteResultThumbnails(results)
        }
    }

    // ==================== DISCORD & LISTEN TOGETHER ====================
    fun setDiscordActivityEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("discord_activity_enabled", enabled).apply()
        _uiState.update { it.copy(discordActivityEnabled = enabled) }
    }

    fun setDiscordWebhookUrl(url: String) {
        val clean = url.trim()
        prefs.edit().putString("discord_webhook_url", clean).apply()
        _uiState.update { it.copy(discordWebhookUrl = clean) }
    }

    private fun broadcastAndroidListenActivityIfNeeded(url: String, title: String, isPlaying: Boolean) {
        val st = _uiState.value
        val platform = ParrotDiscordListenSync.detectPlatform(url)
        if (st.listenRoomRole == "host" && st.listenRoomCode.isNotBlank() && url.startsWith("http")) {
            val sig = "$url|$isPlaying"
            if (sig != lastListenSyncUrl) {
                lastListenSyncUrl = sig
                viewModelScope.launch(Dispatchers.IO) {
                    ParrotDiscordListenSync.publishRoomEvent(
                        st.listenRoomCode,
                        JSONObject().apply {
                            put("type", "sync")
                            put("url", url)
                            put("title", title)
                            put("platform", platform)
                            put("currentTime", 0.0)
                            put("isPlaying", isPlaying)
                        }
                    )
                }
            }
        }
        if (st.discordActivityEnabled && isPlaying && st.discordWebhookUrl.isNotBlank() && title != lastDiscordWebhookTitle && title.isNotBlank()) {
            lastDiscordWebhookTitle = title
            viewModelScope.launch(Dispatchers.IO) {
                ParrotDiscordListenSync.postDiscordWebhookActivity(st.discordWebhookUrl, title, platform, url, st.listenRoomCode)
            }
        }
    }

    fun createListenRoom() {
        val code = ParrotDiscordListenSync.generateRoomCode()
        listenRoomJob?.cancel()
        _uiState.update {
            it.copy(
                listenRoomCode = code,
                listenRoomRole = "host",
                listenRoomStatus = "Sala activa: $code (comparte el código)",
                listenJoinRequests = emptyList()
            )
        }
        listenRoomJob = viewModelScope.launch(Dispatchers.IO) {
            ParrotDiscordListenSync.listenRoomBlocking(
                roomCode = code,
                isStillActive = { _uiState.value.listenRoomCode.equals(code, ignoreCase = true) }
            ) { ev ->
                if (ev.optString("type") == "join_req") {
                    val req = ListenJoinRequest(
                        id = ev.optString("id", "req"),
                        from = ev.optString("from", "Amigo"),
                        room = code
                    )
                    _uiState.update { st ->
                        if (st.listenJoinRequests.any { it.id == req.id }) st
                        else st.copy(
                            listenJoinRequests = st.listenJoinRequests + req,
                            statusMessage = "${req.from} quiere escuchar música contigo"
                        )
                    }
                }
            }
        }
    }

    fun joinListenRoom(rawCode: String) {
        val code = rawCode.trim().uppercase(Locale.ROOT)
        if (code.isBlank()) return
        listenRoomJob?.cancel()
        val myName = _uiState.value.profiles.firstOrNull { it.id == _uiState.value.activeProfileId }?.name ?: "Amigo en Parrot"
        _uiState.update {
            it.copy(
                listenRoomCode = code,
                listenRoomRole = "guest",
                listenRoomStatus = "Solicitud enviada a $code · esperando aprobación..."
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            ParrotDiscordListenSync.publishRoomEvent(
                code,
                JSONObject().apply {
                    put("type", "join_req")
                    put("id", "req_${System.currentTimeMillis()}")
                    put("from", myName)
                }
            )
        }
        listenRoomJob = viewModelScope.launch(Dispatchers.IO) {
            ParrotDiscordListenSync.listenRoomBlocking(
                roomCode = code,
                isStillActive = { _uiState.value.listenRoomCode.equals(code, ignoreCase = true) }
            ) { ev ->
                val t = ev.optString("type")
                if (t == "join_accept" || t == "sync") {
                    val targetUrl = ev.optString("url")
                    val ct = ev.optDouble("currentTime", 0.0)
                    val playing = ev.optBoolean("isPlaying", true)
                    mainHandler.post {
                        if (t == "join_accept") {
                            _uiState.update { it.copy(listenRoomStatus = "Escuchando juntos en $code") }
                        }
                        if (targetUrl.startsWith("http")) {
                            if (_uiState.value.activeTab.url != targetUrl) {
                                setOverlay(BrowserOverlay.NONE)
                                navigateActiveTab(targetUrl)
                            } else {
                                val wv = webViews[_uiState.value.activeTabId]
                                wv?.evaluateJavascript(
                                    "(function(){var m=document.querySelector('video,audio');if(m){if(Math.abs(m.currentTime-($ct))>2.5)m.currentTime=$ct;if($playing){if(m.paused)m.play().catch(function(){});}else{if(!m.paused)m.pause();}}})();",
                                    null
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fun respondListenJoinRequest(reqId: String, accept: Boolean) {
        val st = _uiState.value
        _uiState.update { it.copy(listenJoinRequests = it.listenJoinRequests.filterNot { r -> r.id == reqId }) }
        if (accept && st.listenRoomCode.isNotBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                ParrotDiscordListenSync.publishRoomEvent(
                    st.listenRoomCode,
                    JSONObject().apply {
                        put("type", "join_accept")
                        put("id", reqId)
                        put("url", st.activeTab.url)
                        put("title", st.activeTab.title)
                        put("currentTime", 0.0)
                        put("isPlaying", st.isPipPlaying)
                    }
                )
            }
        }
    }

    private var omniboxSuggestJob: Job? = null

    fun fetchOmniboxSuggestions(rawQuery: String) {
        val q = rawQuery.trim()
        omniboxSuggestJob?.cancel()
        if (q.length < 2 || q.startsWith("http://", ignoreCase = true) || q.startsWith("https://", ignoreCase = true)) {
            if (_uiState.value.omniboxSearchSuggestions.isNotEmpty()) {
                _uiState.update { it.copy(omniboxSearchSuggestions = emptyList()) }
            }
            return
        }
        omniboxSuggestJob = viewModelScope.launch(Dispatchers.IO) {
            delay(140L)
            val items = runCatching {
                val enc = java.net.URLEncoder.encode(q, "UTF-8")
                val url = java.net.URL("https://suggestqueries.google.com/complete/search?client=chrome&hl=es&q=$enc")
                val conn = (url.openConnection() as java.net.HttpURLConnection).apply {
                    connectTimeout = 2500
                    readTimeout = 2500
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/134.0.0.0 Mobile Safari/537.36")
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                conn.disconnect()
                val arr = org.json.JSONArray(body)
                val list = arr.optJSONArray(1)
                buildList {
                    if (list != null) {
                        for (i in 0 until minOf(list.length(), 3)) {
                            val s = list.optString(i, "").trim()
                            if (s.isNotEmpty() && !s.equals(q, ignoreCase = true)) add(s)
                        }
                    }
                }
            }.getOrDefault(emptyList())
            _uiState.update { it.copy(omniboxSearchSuggestions = items) }
        }
    }

    fun handleIntegratedPlayerBack() {
        val tabId = _uiState.value.activeTabId
        val wv = webViews[tabId]
        if (wv == null) {
            if (_uiState.value.tabs.size > 1) closeTab(tabId) else navigateActiveTab("parrot://newtab")
            return
        }
        wv.evaluateJavascript("(function(){return (typeof window.parrotHandleBack==='function'&&window.parrotHandleBack())?'1':'0';})();") { res ->
            val handled = res?.contains("1") == true
            if (!handled) {
                if (_uiState.value.activeTab.canGoBack) {
                    goBack()
                } else if (_uiState.value.tabs.size > 1) {
                    closeTab(tabId)
                } else {
                    navigateActiveTab("parrot://newtab")
                }
            }
        }
    }

    fun openMusicPlayer(mode: String) {
        val m = when (mode.lowercase()) {
            "youtube" -> "youtube"
            "spotify" -> "spotify"
            else -> "ytmusic"
        }
        val url = "http://127.0.0.1:${ParrotMusicServer.PORT}/player?mode=$m"
        setOverlay(BrowserOverlay.NONE)
        val existing = _uiState.value.tabs.firstOrNull { it.url == url }
        if (existing != null) {
            selectTab(existing.id)
        } else {
            openExternalLink(url)
        }
    }

    fun leaveListenRoom() {
        listenRoomJob?.cancel()
        listenRoomJob = null
        _uiState.update {
            it.copy(
                listenRoomCode = "",
                listenRoomRole = "",
                listenRoomStatus = "",
                listenJoinRequests = emptyList()
            )
        }
    }

    // ==================== SARI AI ====================
    fun openSariTab() {
        setOverlay(BrowserOverlay.NONE)
        val existing = _uiState.value.tabs.firstOrNull { it.url == "parrot://sari" }
        if (existing != null) {
            selectTab(existing.id)
        } else {
            val id = "tab-${System.currentTimeMillis()}"
            val newT = BrowserTab(id = id, title = "Sari AI", url = "parrot://sari")
            _uiState.update { st ->
                st.copy(tabs = st.tabs + newT, activeTabId = id)
            }
        }
    }

    fun setSariCallMinimized(minimized: Boolean) {
        _uiState.update { it.copy(sariCallMinimized = minimized) }
    }

    fun toggleSariStudyMode() {
        val next = !_uiState.value.sariStudyMode
        _uiState.update { it.copy(sariStudyMode = next) }
        if (next && _uiState.value.sariCallActive) {
            val greet = "¡Perfecto, activamos el Modo Estudio! Puedes minimizar la llamada un momentito para mandarme tu documento o enlace en el chat, o dime qué tema vamos a repasar hoy y vamos paso a paso sin estrés."
            _uiState.update { it.copy(sariCallSubtitle = greet) }
            speakSariText(greet) {
                if (_uiState.value.sariCallActive) {
                    startSariVoiceListening(autoSend = true)
                }
            }
        }
    }

    private fun loadSariThreads(): List<SariChatThread> {
        val raw = prefs.getString("sari_threads_v1", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val mArr = obj.optJSONArray("messages") ?: JSONArray()
                val msgs = (0 until mArr.length()).mapNotNull { k ->
                    val mo = mArr.optJSONObject(k) ?: return@mapNotNull null
                    SariChatMessage(
                        role = mo.optString("role", "user"),
                        content = mo.optString("content", ""),
                        timestamp = mo.optLong("timestamp", System.currentTimeMillis()),
                        attachmentsCount = mo.optInt("attachmentsCount", 0)
                    )
                }
                SariChatThread(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    title = obj.optString("title", "Conversación con Sari"),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    messages = msgs
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun saveSariThreads(threads: List<SariChatThread>) {
        val arr = JSONArray()
        threads.take(40).forEach { t ->
            val mArr = JSONArray()
            t.messages.takeLast(40).forEach { m ->
                mArr.put(JSONObject().apply {
                    put("role", m.role)
                    put("content", m.content)
                    put("timestamp", m.timestamp)
                    put("attachmentsCount", m.attachmentsCount)
                })
            }
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("title", t.title)
                put("updatedAt", t.updatedAt)
                put("messages", mArr)
            })
        }
        prefs.edit().putString("sari_threads_v1", arr.toString()).apply()
    }

    private fun sariShortTitle(raw: String): String {
        val clean = raw.replace(Regex("https?://\\S+"), "").replace(Regex("[^\\p{L}\\p{N}\\s]"), " ").trim()
        val words = clean.split(Regex("\\s+")).filter { it.isNotBlank() }.take(5).joinToString(" ")
        return when {
            words.isBlank() -> "Nuevo chat"
            words.length > 26 -> words.take(26) + "…"
            else -> words
        }
    }

    private fun persistCurrentSariThread(msgs: List<SariChatMessage>) {
        if (msgs.isEmpty()) return
        val curId = _uiState.value.sariActiveThreadId.ifBlank { "sari_${System.currentTimeMillis()}" }
        val title = msgs.firstOrNull { it.role == "user" }?.content?.let { sariShortTitle(it) } ?: "Nuevo chat"
        val updated = SariChatThread(curId, title, System.currentTimeMillis(), msgs)
        val newList = listOf(updated) + _uiState.value.sariThreads.filterNot { it.id == curId }
        saveSariThreads(newList)
        _uiState.update { it.copy(sariActiveThreadId = curId, sariThreads = newList) }
    }

    fun newSariChat() {
        stopSariSpeech()
        stopSariVoiceListening()
        _uiState.update {
            it.copy(
                sariActiveThreadId = "sari_${System.currentTimeMillis()}",
                sariMessages = emptyList(),
                sariAttachments = emptyList(),
                sariLoading = false,
                sariStatus = "En línea"
            )
        }
    }

    fun selectSariThread(id: String) {
        val found = _uiState.value.sariThreads.firstOrNull { it.id == id } ?: return
        stopSariSpeech()
        _uiState.update {
            it.copy(
                sariActiveThreadId = found.id,
                sariMessages = found.messages,
                sariLoading = false,
                sariStatus = "En línea"
            )
        }
    }

    fun setSariCameraFrame(bmp: Bitmap?) {
        if (bmp == null) {
            _uiState.update { it.copy(sariCameraPreview = null, sariCameraDataUrl = null) }
            return
        }
        val baos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 78, baos)
        val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        _uiState.update {
            it.copy(
                sariCameraPreview = bmp.asImageBitmap(),
                sariCameraDataUrl = "data:image/jpeg;base64,$b64"
            )
        }
    }

    fun deleteSariThread(id: String) {
        val remaining = _uiState.value.sariThreads.filterNot { it.id == id }
        saveSariThreads(remaining)
        _uiState.update { st ->
            if (st.sariActiveThreadId == id) {
                st.copy(sariThreads = remaining, sariActiveThreadId = "", sariMessages = emptyList())
            } else {
                st.copy(sariThreads = remaining)
            }
        }
    }

    fun setSariPersona(persona: String) {
        val clean = when (persona.lowercase(Locale.ROOT)) {
            "masculina", "neutral" -> persona.lowercase(Locale.ROOT)
            else -> "femenina"
        }
        prefs.edit().putString("sari_persona", clean).apply()
        _uiState.update { it.copy(sariPersona = clean) }
    }

    fun clearSariChat() {
        newSariChat()
    }

    fun addSariAttachments(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val app = getApplication<Application>()
        _uiState.update { it.copy(sariStatus = "Leyendo ${uris.size} archivo(s)...") }
        viewModelScope.launch(Dispatchers.IO) {
            val loaded = mutableListOf<SariAttachment>()
            uris.forEachIndexed { idx, uri ->
                _uiState.update { it.copy(sariStatus = "Analizando archivo ${idx + 1}/${uris.size}...") }
                runCatching { SariAiEngine.readAttachmentFromUri(app, uri) }.getOrNull()?.let { loaded.add(it) }
            }
            _uiState.update { st ->
                st.copy(
                    sariAttachments = st.sariAttachments + loaded,
                    sariStatus = "${st.sariAttachments.size + loaded.size} archivo(s) listos"
                )
            }
        }
    }

    fun removeSariAttachment(index: Int) {
        _uiState.update { st ->
            if (index !in st.sariAttachments.indices) st
            else st.copy(sariAttachments = st.sariAttachments.toMutableList().apply { removeAt(index) })
        }
    }

    fun sendSariMessage(text: String, includePageContext: Boolean = false, autoSpeakOnFinish: Boolean = false) {
        val clean = text.trim()
        val snap = _uiState.value
        if (clean.isEmpty() && snap.sariAttachments.isEmpty()) return
        if (snap.sariLoading) return

        val prompt = clean.ifEmpty { "Analiza detalladamente todos los archivos adjuntos uno por uno y dame un resumen completo." }
        val attached = snap.sariAttachments
        val userMsg = SariChatMessage(
            role = "user",
            content = prompt,
            attachmentsCount = attached.size
        )
        val nextMsgs = snap.sariMessages + userMsg
        _uiState.update {
            it.copy(
                sariMessages = nextMsgs,
                sariAttachments = emptyList(),
                sariLoading = true,
                sariStatus = "Analizando tu solicitud...",
                sariLiveSteps = emptyList(),
                sariEtaSecs = 8,
                sariWorkStartedMs = System.currentTimeMillis(),
                sariCallSubtitle = if (it.sariCallActive) "Sari está pensando..." else it.sariCallSubtitle
            )
        }
        persistCurrentSariThread(nextMsgs)

        val app = getApplication<Application>()
        val activeTab = snap.activeTab
        val historySnapshot = snap.sariMessages
        val persona = snap.sariPersona
        val voiceMode = autoSpeakOnFinish || snap.sariCallActive
        val studyMode = snap.sariStudyMode
        val camDataUrl = snap.sariCameraDataUrl

        viewModelScope.launch(Dispatchers.IO) {
            val result = SariAiEngine.sendChat(
                context = app,
                persona = persona,
                history = historySnapshot,
                userMessage = prompt,
                attachments = attached,
                pageTitle = activeTab.title,
                pageUrl = activeTab.url,
                includePageContext = includePageContext,
                voiceMode = voiceMode,
                studyMode = studyMode,
                cameraImageDataUrl = camDataUrl,
                onProgress = { label, steps, eta ->
                    _uiState.update { st ->
                        st.copy(
                            sariStatus = label,
                            sariLiveSteps = steps,
                            sariEtaSecs = eta
                        )
                    }
                }
            )
            result.onSuccess { chatRes ->
                val reply = chatRes.text
                val files = chatRes.generatedFiles
                // Pre-synthesize hyper-natural Edge Neural MP3 in the same IO pipeline before switching to UI (zero extra roundtrip!)
                val preSynthesizedMp3 = if (voiceMode) {
                    SariAiEngine.synthesizeVoiceMp3(app, reply, persona)
                } else null
                val assistantMsg = SariChatMessage(
                    role = "assistant",
                    content = reply,
                    generatedFiles = files,
                    workSteps = chatRes.workSteps,
                    totalMs = chatRes.totalMs
                )
                val updatedMsgs = _uiState.value.sariMessages + assistantMsg
                _uiState.update {
                    it.copy(
                        sariMessages = updatedMsgs,
                        sariLoading = false,
                        sariLiveSteps = emptyList(),
                        sariEtaSecs = 0,
                        sariWorkStartedMs = 0L,
                        sariStatus = if (files.isNotEmpty()) "${files.size} archivo(s) listo(s)" else "En línea",
                        sariCallSubtitle = if (it.sariCallActive) reply.take(200) else it.sariCallSubtitle
                    )
                }
                persistCurrentSariThread(updatedMsgs)
                chatRes.actions.forEach { act -> executeSariAndroidAction(act) }
                if (voiceMode) {
                    playSariMp3OrSpeak(preSynthesizedMp3, reply) {
                        if (_uiState.value.sariCallActive) {
                            _uiState.update {
                                it.copy(
                                    sariMicActive = true,
                                    sariCallSubtitle = "Te escucho... habla cuando quieras"
                                )
                            }
                            ensureContinuousCallVadRunning()
                        }
                    }
                }
            }.onFailure { err ->
                val msg = err.message ?: "Estoy lista, dime otra vez."
                _uiState.update {
                    it.copy(
                        sariLoading = false,
                        sariStatus = "En línea",
                        sariCallSubtitle = if (it.sariCallActive) "Te escucho... dime otra vez" else it.sariCallSubtitle
                    )
                }
            }
        }
    }

    private fun ensureContinuousCallVadRunning() {
        if (!_uiState.value.sariCallActive) return
        if (sariVadSession != null) return
        val session = SariVoiceEngine.ContinuousVadSession(
            continuousCallMode = true,
            isSariSpeaking = { _uiState.value.sariSpeaking },
            onBargeIn = {
                mainHandler.post {
                    stopSariSpeech()
                    _uiState.update {
                        it.copy(
                            sariMicActive = true,
                            sariCallSubtitle = "Escuchándote..."
                        )
                    }
                }
            },
            onRms = { norm ->
                _uiState.update { it.copy(sariVoiceRms = norm) }
            },
            onSpeechStarted = {
                _uiState.update {
                    it.copy(
                        sariMicActive = true,
                        sariCallSubtitle = "Escuchándote..."
                    )
                }
            },
            onUtteranceWav = { wavBytes ->
                if (!_uiState.value.sariCallActive) return@ContinuousVadSession
                _uiState.update {
                    it.copy(
                        sariCallSubtitle = "Procesando tu voz..."
                    )
                }
                viewModelScope.launch(Dispatchers.IO) {
                    val spoken = SariVoiceEngine.transcribeWavBytes(wavBytes)?.trim().orEmpty()
                    if (spoken.isNotBlank() && _uiState.value.sariCallActive) {
                        _uiState.update {
                            it.copy(
                                sariPartialTranscript = spoken,
                                sariCallSubtitle = spoken
                            )
                        }
                        // Wait briefly if previous turn is finishing up so user speech is never lost
                        var waited = 0
                        while (_uiState.value.sariLoading && waited < 4500 && _uiState.value.sariCallActive) {
                            delay(120L)
                            waited += 120
                        }
                        if (_uiState.value.sariCallActive && !_uiState.value.sariLoading) {
                            mainHandler.post {
                                sendSariMessage(spoken, includePageContext = false, autoSpeakOnFinish = true)
                            }
                        }
                    } else if (_uiState.value.sariCallActive && !_uiState.value.sariLoading && !_uiState.value.sariSpeaking) {
                        _uiState.update {
                            it.copy(
                                sariMicActive = true,
                                sariCallSubtitle = "Te escucho... habla con naturalidad"
                            )
                        }
                    }
                }
            }
        )
        sariVadSession = session
        _uiState.update { it.copy(sariMicActive = true) }
        session.start()
    }

    /// Sari's Own Built-In AudioRecord + Multi-Whisper Voice Recognition (ZERO Google SpeechRecognizer!)
    fun startSariVoiceListening(autoSend: Boolean, onTranscriptReady: ((String) -> Unit)? = null) {
        sariAutoSendVoice = autoSend
        if (autoSend || _uiState.value.sariCallActive) {
            ensureContinuousCallVadRunning()
            return
        }
        mainHandler.post {
            stopSariSpeech()
            sariVadSession?.cancel()
            sariVadSession = null
            _uiState.update {
                it.copy(
                    sariMicActive = true,
                    sariPartialTranscript = "Escuchando tu voz..."
                )
            }
            val dictationSession = SariVoiceEngine.ContinuousVadSession(
                continuousCallMode = false,
                isSariSpeaking = { false },
                onBargeIn = {},
                onRms = { norm ->
                    _uiState.update { it.copy(sariVoiceRms = norm) }
                },
                onSpeechStarted = {},
                onUtteranceWav = { wavBytes ->
                    sariVadSession = null
                    _uiState.update {
                        it.copy(
                            sariVoiceRms = 0f,
                            sariPartialTranscript = "Transcribiendo con Sari..."
                        )
                    }
                    viewModelScope.launch(Dispatchers.IO) {
                        val spoken = SariVoiceEngine.transcribeWavBytes(wavBytes)?.trim().orEmpty()
                        mainHandler.post {
                            _uiState.update {
                                it.copy(
                                    sariMicActive = false,
                                    sariVoiceRms = 0f,
                                    sariPartialTranscript = spoken
                                )
                            }
                            if (spoken.isNotBlank()) {
                                if (sariAutoSendVoice) {
                                    sendSariMessage(spoken, includePageContext = false, autoSpeakOnFinish = true)
                                } else {
                                    onTranscriptReady?.invoke(spoken)
                                }
                            }
                        }
                    }
                }
            )
            sariVadSession = dictationSession
            dictationSession.start()
        }
    }

    fun stopSariVoiceListening() {
        mainHandler.post {
            if (_uiState.value.sariCallActive) {
                sariVadSession?.cancel()
                sariVadSession = null
                _uiState.update { it.copy(sariMicActive = false, sariVoiceRms = 0f) }
            } else {
                // Flush current dictation buffer to Sari's Whisper engine!
                val active = sariVadSession
                if (active != null) {
                    active.finishDictation()
                } else {
                    _uiState.update { it.copy(sariMicActive = false, sariVoiceRms = 0f) }
                }
            }
        }
    }

    fun openSariGeneratedFile(file: SariGeneratedFile) {
        val app = getApplication<Application>()
        val f = File(file.localPath)
        if (!f.exists()) {
            _uiState.update { it.copy(statusMessage = "Archivo no encontrado: ${file.fileName}") }
            return
        }
        runCatching {
            val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", f)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, file.mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            app.startActivity(Intent.createChooser(intent, "Abrir ${file.fileName}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            _uiState.update { st -> st.copy(statusMessage = "Guardado en Descargas/Sari/${file.fileName}") }
        }
    }

    fun shareSariGeneratedFile(file: SariGeneratedFile) {
        val app = getApplication<Application>()
        val f = File(file.localPath)
        if (!f.exists()) return
        runCatching {
            val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", f)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = file.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            app.startActivity(Intent.createChooser(intent, "Compartir ${file.fileName}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun setSariCallActive(active: Boolean) {
        if (!active) {
            stopSariSpeech()
            sariVadSession?.cancel()
            sariVadSession = null
            _uiState.update {
                it.copy(
                    sariCallActive = false,
                    sariCallMinimized = false,
                    sariMicActive = false,
                    sariVoiceRms = 0f,
                    sariCallSubtitle = "Escuchándote... habla con naturalidad"
                )
            }
            return
        }
        sariVadSession?.cancel()
        sariVadSession = null
        val study = _uiState.value.sariStudyMode
        val greet = if (study) {
            "¡Hola! Soy Sari en Modo Estudio. Minimiza la llamada si quieres mandarme tu documento en el chat, o dime qué tema vamos a repasar hoy."
        } else {
            "¡Hola! Soy Sari, qué gusto escucharte. Dime, ¿en qué te ayudo hoy?"
        }
        _uiState.update {
            it.copy(
                sariCallActive = true,
                sariCallMinimized = false,
                sariMicActive = true,
                sariCallSubtitle = greet
            )
        }
        // Open always-on Hardware-AEC Continuous Microphone immediately so Sari listens 100% of the time (even during greeting barge-in!)
        ensureContinuousCallVadRunning()
        speakSariText(greet) {
            if (_uiState.value.sariCallActive) {
                _uiState.update {
                    it.copy(
                        sariMicActive = true,
                        sariCallSubtitle = "Te escucho... habla con naturalidad"
                    )
                }
                ensureContinuousCallVadRunning()
            }
        }
    }

    private fun executeSariAndroidAction(act: SariAction) {
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            if (act.delayMinutes > 0L) {
                _uiState.update { it.copy(statusMessage = "Sari programó tu acción en ${act.delayMinutes} min") }
                delay(act.delayMinutes.coerceAtMost(1440L) * 60_000L)
            }
            mainHandler.post {
                val appLow = act.app.lowercase(Locale.ROOT)
                when (act.action.lowercase(Locale.ROOT)) {
                    "open_url" -> {
                        if (act.url.startsWith("http")) {
                            setOverlay(BrowserOverlay.NONE)
                            newTab(act.url)
                        }
                    }
                    "send_message", "schedule_message" -> {
                        val enc = URLEncoder.encode(act.message, "UTF-8")
                        val digits = act.target.filter { it.isDigit() }
                        val intent = when {
                            appLow.contains("whatsapp") -> {
                                val u = if (digits.isNotBlank()) "https://wa.me/$digits?text=$enc" else "https://api.whatsapp.com/send?text=$enc"
                                Intent(Intent.ACTION_VIEW, Uri.parse(u))
                            }
                            appLow.contains("telegram") -> Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/share/url?url=&text=$enc"))
                            appLow.contains("sms") || appLow.contains("mensaj") -> Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$digits")).apply {
                                putExtra("sms_body", act.message)
                            }
                            else -> {
                                val pkg = findInstalledPackageByName(app, appLow)
                                Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, act.message)
                                    if (pkg != null) setPackage(pkg)
                                }
                            }
                        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { app.startActivity(intent) }
                    }
                    "open_app" -> {
                        val pkg = findInstalledPackageByName(app, appLow)
                        if (pkg != null) {
                            val launch = app.packageManager.getLaunchIntentForPackage(pkg)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            if (launch != null) runCatching { app.startActivity(launch) }
                        } else if (act.url.startsWith("http")) {
                            setOverlay(BrowserOverlay.NONE)
                            newTab(act.url)
                        }
                    }
                }
            }
        }
    }

    private fun findInstalledPackageByName(app: Application, query: String): String? {
        val known = mapOf(
            "whatsapp" to "com.whatsapp",
            "telegram" to "org.telegram.messenger",
            "instagram" to "com.instagram.android",
            "facebook" to "com.facebook.katana",
            "messenger" to "com.facebook.orca",
            "youtube" to "com.google.android.youtube",
            "tiktok" to "com.zhiliaoapp.musically",
            "spotify" to "com.spotify.music",
            "ajustes" to "com.android.settings",
            "configuración" to "com.android.settings"
        )
        known.entries.firstOrNull { query.contains(it.key) }?.let { (_, pkg) ->
            if (app.packageManager.getLaunchIntentForPackage(pkg) != null) return pkg
        }
        return runCatching {
            val pm = app.packageManager
            pm.getInstalledApplications(PackageManager.GET_META_DATA).firstOrNull { info ->
                val label = pm.getApplicationLabel(info).toString().lowercase(Locale.ROOT)
                label.contains(query) || info.packageName.lowercase(Locale.ROOT).contains(query)
            }?.packageName
        }.getOrNull()
    }

    fun stopSariSpeech() {
        runCatching { sariMediaPlayer?.stop(); sariMediaPlayer?.release(); sariMediaPlayer = null }
        runCatching { tts?.stop() }
        _uiState.update { it.copy(sariSpeaking = false) }
    }

    private fun playSariMp3OrSpeak(preMp3File: File?, text: String, onDone: (() -> Unit)? = null) {
        if (preMp3File != null && preMp3File.exists() && preMp3File.length() > 256L) {
            stopSariSpeech()
            mainHandler.post {
                runCatching {
                    val mp = MediaPlayer().apply {
                        setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build()
                        )
                        setDataSource(preMp3File.absolutePath)
                        setOnCompletionListener { player ->
                            runCatching { player.release() }
                            if (sariMediaPlayer == player) sariMediaPlayer = null
                            _uiState.update { it.copy(sariSpeaking = false) }
                            onDone?.invoke()
                        }
                        setOnErrorListener { player, _, _ ->
                            runCatching { player.release() }
                            if (sariMediaPlayer == player) sariMediaPlayer = null
                            _uiState.update { it.copy(sariSpeaking = false) }
                            onDone?.invoke()
                            true
                        }
                        prepare()
                        _uiState.update { it.copy(sariSpeaking = true) }
                        start()
                    }
                    sariMediaPlayer = mp
                }.onFailure {
                    speakSariText(text, onDone)
                }
            }
        } else {
            speakSariText(text, onDone)
        }
    }

    fun speakSariText(text: String, onDone: (() -> Unit)? = null) {
        val clean = text
            .replace(Regex("```[\\s\\S]*?```"), "")
            .replace(Regex("[*_#`~]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(1400)
        if (clean.isBlank()) {
            onDone?.invoke()
            return
        }
        stopSariSpeech()
        val app = getApplication<Application>()
        val persona = _uiState.value.sariPersona

        // Primary: Studio-quality Amazon Polly Neural MP3 (Mia / Miguel / Lupe) — 100% natural, non-robotic!
        viewModelScope.launch(Dispatchers.IO) {
            val mp3File = SariAiEngine.synthesizeVoiceMp3(app, clean, persona)
            if (mp3File != null && mp3File.exists()) {
                mainHandler.post {
                    runCatching {
                        val mp = MediaPlayer().apply {
                            setAudioAttributes(
                                AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_MEDIA)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                    .build()
                            )
                            setDataSource(mp3File.absolutePath)
                            setOnCompletionListener { player ->
                                runCatching { player.release() }
                                if (sariMediaPlayer == player) sariMediaPlayer = null
                                _uiState.update { it.copy(sariSpeaking = false) }
                                onDone?.invoke()
                            }
                            setOnErrorListener { player, _, _ ->
                                runCatching { player.release() }
                                if (sariMediaPlayer == player) sariMediaPlayer = null
                                _uiState.update { it.copy(sariSpeaking = false) }
                                speakSariSystemFallback(clean, persona, onDone)
                                true
                            }
                            prepare()
                            _uiState.update { it.copy(sariSpeaking = true) }
                            start()
                        }
                        sariMediaPlayer = mp
                    }.onFailure {
                        speakSariSystemFallback(clean, persona, onDone)
                    }
                }
            } else {
                mainHandler.post { speakSariSystemFallback(clean, persona, onDone) }
            }
        }
    }

    private fun speakSariSystemFallback(clean: String, persona: String, onDone: (() -> Unit)?) {
        val app = getApplication<Application>()
        val doSpeak: (TextToSpeech) -> Unit = { engine ->
            runCatching {
                val esLocale = Locale("es", "MX")
                engine.language = esLocale
                val voices = engine.voices?.filter { it.locale.language.equals("es", ignoreCase = true) }.orEmpty()
                // Prefer HIGHEST quality Google Neural Network voices instead of robotic local voices!
                val sorted = voices.sortedByDescending { v ->
                    (if (v.name.lowercase(Locale.ROOT).contains("network")) 500 else 0) + v.quality
                }
                val preferred = when (persona) {
                    "masculina" -> sorted.firstOrNull { v ->
                        val n = v.name.lowercase(Locale.ROOT)
                        n.contains("male") || n.contains("esd") || n.contains("esf") || n.contains("jorge") || n.contains("alvaro")
                    }
                    else -> sorted.firstOrNull { v ->
                        val n = v.name.lowercase(Locale.ROOT)
                        n.contains("female") || n.contains("esa") || n.contains("esc") || n.contains("sfb") || n.contains("dalia")
                    }
                } ?: sorted.firstOrNull()
                if (preferred != null) engine.voice = preferred
                engine.setPitch(when (persona) { "masculina" -> 0.92f; "neutral" -> 1.0f; else -> 1.03f })
                engine.setSpeechRate(1.02f)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) { _uiState.update { it.copy(sariSpeaking = true) } }
                    override fun onDone(utteranceId: String?) { _uiState.update { it.copy(sariSpeaking = false) }; onDone?.invoke() }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { _uiState.update { it.copy(sariSpeaking = false) }; onDone?.invoke() }
                })
                engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "sari_${System.currentTimeMillis()}")
            }
        }
        val existing = tts
        if (existing != null && ttsReady) {
            doSpeak(existing)
        } else {
            tts = TextToSpeech(app) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    tts?.let(doSpeak)
                }
            }
        }
    }

    private fun loadRemoteResultThumbnails(results: List<RemoteSearchResult>) {
        results.take(20).forEach { item ->
            if (item.videoId.isBlank() || _uiState.value.remoteResultThumbs.containsKey(item.videoId)) return@forEach
            viewModelScope.launch(Dispatchers.IO) {
                val thumbUrl = item.thumbnail.ifBlank { "https://i.ytimg.com/vi/${item.videoId}/mqdefault.jpg" }
                val bmp = ParrotRemoteClient.downloadThumbnail(thumbUrl)
                if (bmp != null) {
                    val img = bmp.asImageBitmap()
                    _uiState.update { st ->
                        st.copy(remoteResultThumbs = st.remoteResultThumbs + (item.videoId to img))
                    }
                }
            }
        }
    }
}
