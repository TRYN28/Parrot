package com.parrot.browser

import android.Manifest
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.View
import android.view.ViewGroup
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.parrot.browser.ui.screens.ParrotBrowserScreen
import com.parrot.browser.ui.theme.ParrotTheme

class MainActivity : ComponentActivity() {

    private val viewModel: BrowserViewModel by viewModels()
    private var fullscreenView: View? = null
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null

    companion object {
        const val ACTION_PIP_PLAY = "com.parrot.browser.ACTION_PIP_PLAY"
        const val ACTION_PIP_TOGGLE = "com.parrot.browser.ACTION_PIP_TOGGLE"
        const val ACTION_PIP_BG_ONLY = "com.parrot.browser.ACTION_PIP_BG_ONLY"
        const val ACTION_MEDIA_PREV = "com.parrot.browser.ACTION_MEDIA_PREV"
        const val ACTION_MEDIA_NEXT = "com.parrot.browser.ACTION_MEDIA_NEXT"
        const val ACTION_MEDIA_REPEAT = "com.parrot.browser.ACTION_MEDIA_REPEAT"
        const val ACTION_MEDIA_MUTE = "com.parrot.browser.ACTION_MEDIA_MUTE"

        @Volatile
        var pendingFileChooserCallback: ValueCallback<Array<Uri>>? = null

        @Volatile
        var activeFileChooserLauncher: ((Intent) -> Unit)? = null
    }

    private val pipActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_PIP_PLAY -> {
                    viewModel.playActiveMediaNow()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isInPictureInPictureMode) {
                        setPictureInPictureParams(buildPipParams(isPlaying = true))
                    }
                }
                ACTION_PIP_TOGGLE -> {
                    val currentlyPlaying = viewModel.uiState.value.isPipPlaying
                    if (currentlyPlaying) {
                        viewModel.pauseActiveMediaNow()
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isInPictureInPictureMode) {
                            setPictureInPictureParams(buildPipParams(isPlaying = false))
                        }
                    } else {
                        viewModel.playActiveMediaNow()
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isInPictureInPictureMode) {
                            setPictureInPictureParams(buildPipParams(isPlaying = true))
                        }
                    }
                }
                ACTION_PIP_BG_ONLY -> {
                    viewModel.setBackgroundPlaybackEnabled(true)
                    viewModel.playActiveMediaNow()
                    viewModel.restoreVideoFromPip()
                    moveTaskToBack(true)
                }
                ACTION_MEDIA_PREV -> viewModel.previousMediaTrack()
                ACTION_MEDIA_NEXT -> viewModel.nextMediaTrack()
                ACTION_MEDIA_REPEAT -> viewModel.toggleRepeatMode()
                ACTION_MEDIA_MUTE -> viewModel.toggleMuteMedia()
            }
        }
    }

    private val extensionPicker =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) {
                runCatching {
                    contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }.getOrNull()?.let { bytes ->
                    viewModel.installExtensionBytes(bytes)
                }
            }
        }

    private val unpackedFolderPicker =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri: Uri? ->
            if (treeUri != null) {
                viewModel.installUnpackedFolder(treeUri)
            }
        }

    private val webFileChooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val cb = pendingFileChooserCallback
            pendingFileChooserCallback = null
            if (cb == null) return@registerForActivityResult
            if (result.resultCode != RESULT_OK || result.data == null) {
                cb.onReceiveValue(null)
                return@registerForActivityResult
            }
            val data = result.data!!
            val uris = mutableListOf<Uri>()
            val clip = data.clipData
            if (clip != null && clip.itemCount > 0) {
                for (i in 0 until clip.itemCount) {
                    clip.getItemAt(i)?.uri?.let { uris.add(it) }
                }
            } else {
                data.data?.let { uris.add(it) }
            }
            cb.onReceiveValue(if (uris.isNotEmpty()) uris.toTypedArray() else null)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(0xFF171819.toInt()),
            navigationBarStyle = SystemBarStyle.dark(0xFF171819.toInt())
        )

        val filter = IntentFilter().apply {
            addAction(ACTION_PIP_PLAY)
            addAction(ACTION_PIP_TOGGLE)
            addAction(ACTION_PIP_BG_ONLY)
            addAction(ACTION_MEDIA_PREV)
            addAction(ACTION_MEDIA_NEXT)
            addAction(ACTION_MEDIA_REPEAT)
            addAction(ACTION_MEDIA_MUTE)
        }
        ContextCompat.registerReceiver(
            this,
            pipActionReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 901)
            }
        }

        activeFileChooserLauncher = { chooserIntent ->
            runCatching { webFileChooserLauncher.launch(chooserIntent) }.onFailure {
                pendingFileChooserCallback?.onReceiveValue(null)
                pendingFileChooserCallback = null
            }
        }

        handleExternalIntent(intent)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (fullscreenView != null) {
                    exitFullscreen()
                    return
                }
                val state = viewModel.uiState.value
                if (state.activeOverlay != BrowserOverlay.NONE) {
                    viewModel.setOverlay(BrowserOverlay.NONE)
                    return
                }
                val wv = viewModel.webViews[state.activeTabId]
                if (wv != null && wv.canGoBack()) {
                    wv.goBack()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })

        setContent {
            val systemDark = isSystemInDarkTheme()
            LaunchedEffect(systemDark) {
                viewModel.setSystemDark(systemDark)
            }
            val state by viewModel.uiState.collectAsState()

            ParrotTheme(darkTheme = state.isDarkTheme) {
                ParrotBrowserScreen(
                    state = state,
                    viewModel = viewModel,
                    onPickExtensionFile = {
                        extensionPicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                    },
                    onPickUnpackedFolder = {
                        unpackedFolderPicker.launch(null)
                    },
                    onRequestPip = { enterMiniWindowPip() },
                    onEnterFullscreen = { view, cb -> enterFullscreen(view, cb) },
                    onExitFullscreen = { exitFullscreen() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        activeFileChooserLauncher = { chooserIntent ->
            runCatching { webFileChooserLauncher.launch(chooserIntent) }.onFailure {
                pendingFileChooserCallback?.onReceiveValue(null)
                pendingFileChooserCallback = null
            }
        }

        handleExternalIntent(intent)
    }

    private fun handleExternalIntent(incoming: Intent?) {
        val url = incoming?.dataString?.trim().orEmpty()
        if (url.startsWith("parrot://", ignoreCase = true)) {
            val parsed = runCatching { Uri.parse(url) }.getOrNull()
            val host = parsed?.host?.lowercase().orEmpty()
            if (host == "listen") {
                val room = parsed?.getQueryParameter("room")?.trim().orEmpty()
                val mediaUrl = parsed?.getQueryParameter("url")?.trim().orEmpty()
                if (room.isNotBlank()) {
                    viewModel.joinListenRoom(room)
                }
                if (mediaUrl.startsWith("http://") || mediaUrl.startsWith("https://")) {
                    viewModel.openExternalLink(mediaUrl)
                }
                viewModel.setOverlay(BrowserOverlay.SETTINGS)
                return
            } else if (host == "open") {
                val target = parsed?.getQueryParameter("url")?.trim().orEmpty()
                if (target.startsWith("http://") || target.startsWith("https://")) {
                    viewModel.openExternalLink(target)
                    return
                }
            }
        }
        if (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
            viewModel.openExternalLink(url)
            return
        }
        if (incoming?.getBooleanExtra(RewardsReminderReceiver.EXTRA_OPEN_REWARDS, false) == true) {
            viewModel.openExternalLink("https://rewards.bing.com")
        }
    }

    override fun onDestroy() {
        activeFileChooserLauncher = null
        pendingFileChooserCallback?.onReceiveValue(null)
        pendingFileChooserCallback = null
        runCatching { unregisterReceiver(pipActionReceiver) }
        super.onDestroy()
    }

    private fun buildPipParams(isPlaying: Boolean): PictureInPictureParams {
        val toggleIntent = PendingIntent.getBroadcast(
            this,
            101,
            Intent(ACTION_PIP_TOGGLE).setPackage(packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val toggleAction = RemoteAction(
            Icon.createWithResource(
                this,
                if (isPlaying) R.drawable.ic_pip_pause else R.drawable.ic_pip_play
            ),
            if (isPlaying) "Pausar" else "Reproducir",
            if (isPlaying) "Pausar reproducción" else "Reproducir video o música",
            toggleIntent
        )

        val bgIntent = PendingIntent.getBroadcast(
            this,
            102,
            Intent(ACTION_PIP_BG_ONLY).setPackage(packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val bgAction = RemoteAction(
            Icon.createWithResource(this, R.drawable.ic_pip_headphones),
            "Segundo plano",
            "Cerrar mini ventana y seguir escuchando en segundo plano",
            bgIntent
        )

        return PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
            .setActions(listOf(toggleAction, bgAction))
            .build()
    }

    fun enterMiniWindowPip() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        viewModel.prepareActiveVideoForPip()
        window.decorView.postDelayed({
            val params = buildPipParams(isPlaying = viewModel.uiState.value.isPipPlaying)
            val ok = runCatching { enterPictureInPictureMode(params) }.getOrDefault(false)
            if (!ok) {
                viewModel.restoreVideoFromPip()
            }
        }, 90)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val state = viewModel.uiState.value
        if (state.backgroundPlaybackEnabled && state.hasActiveMedia && state.isPipPlaying) {
            viewModel.syncMediaNotification()
        }
        val url = state.activeTab.url.lowercase()
        val isAutoPipMedia = url.contains("youtube.com/watch") ||
            url.contains("youtu.be/") ||
            url.contains("youtube.com/shorts") ||
            url.contains("twitch.tv") ||
            url.contains("vimeo.com")
        if (state.autoPipOnLeave && isAutoPipMedia && state.activeOverlay == BrowserOverlay.NONE) {
            enterMiniWindowPip()
        }
    }

    override fun onPause() {
        super.onPause()
        val state = viewModel.uiState.value
        if (state.backgroundPlaybackEnabled || state.isInPipMode) {
            viewModel.ensureMediaResumedAfterTransition()
            window.decorView.postDelayed({ viewModel.ensureMediaResumedAfterTransition() }, 250)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.checkForUpdatesIfStale()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN) {
            viewModel.enforceAndroidTabMemoryBudget(aggressive = true)
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        viewModel.setInPipMode(isInPictureInPictureMode)
        if (!isInPictureInPictureMode) {
            viewModel.restoreVideoFromPip()
        } else {
            viewModel.ensureMediaResumedAfterTransition()
            window.decorView.postDelayed({ viewModel.ensureMediaResumedAfterTransition() }, 300)
        }
    }

    private fun enterFullscreen(view: View, callback: WebChromeClient.CustomViewCallback) {
        if (fullscreenView != null) {
            callback.onCustomViewHidden()
            return
        }
        fullscreenView = view
        fullscreenCallback = callback
        val decor = window.decorView as ViewGroup
        decor.addView(
            view,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun exitFullscreen() {
        val v = fullscreenView ?: return
        val decor = window.decorView as ViewGroup
        decor.removeView(v)
        fullscreenCallback?.onCustomViewHidden()
        fullscreenView = null
        fullscreenCallback = null
        WindowCompat.getInsetsController(window, window.decorView)
            .show(WindowInsetsCompat.Type.systemBars())
    }
}
