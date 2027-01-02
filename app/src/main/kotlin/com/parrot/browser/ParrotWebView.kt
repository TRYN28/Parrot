package com.parrot.browser

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONObject
import java.io.ByteArrayInputStream

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ParrotWebViewHost(
    modifier: Modifier = Modifier,
    tab: BrowserTab,
    state: BrowserUiState,
    viewModel: BrowserViewModel,
    onEnterFullscreen: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onExitFullscreen: () -> Unit
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            viewModel.webViews.getOrPut(tab.id) {
                createConfiguredWebView(
                    context = context,
                    tab = tab,
                    state = state,
                    viewModel = viewModel,
                    onEnterFullscreen = onEnterFullscreen,
                    onExitFullscreen = onExitFullscreen
                ).also { wv ->
                    if (!viewModel.restoreHibernatedTabIfPresent(tab.id, wv)) {
                        wv.loadUrl(tab.url)
                    }
                }
            }.also { wv ->
                wv.onResume()
                viewModel.onTabFocused(tab.id)
            }
        },
        update = { container ->
            // Ensure active tab's WebView is attached and visible
            val target = viewModel.webViews[tab.id]
            if (target != null && container != target) {
                // Handled by keying AndroidView on tab.id in caller
            }
        }
    )
}

class ParrotBackgroundWebView(
    context: Context,
    private val keepAliveInBackground: () -> Boolean
) : WebView(context) {
    override fun onWindowVisibilityChanged(visibility: Int) {
        if (keepAliveInBackground() && visibility != View.VISIBLE) {
            super.onWindowVisibilityChanged(View.VISIBLE)
        } else {
            super.onWindowVisibilityChanged(visibility)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
fun createConfiguredWebView(
    context: Context,
    tab: BrowserTab,
    state: BrowserUiState,
    viewModel: BrowserViewModel,
    onEnterFullscreen: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onExitFullscreen: () -> Unit
): WebView {
    return ParrotBackgroundWebView(
        context = context,
        keepAliveInBackground = { viewModel.shouldKeepTabAliveInBackground(tab.id) }
    ).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )

        // Hardware acceleration for smooth 60fps YouTube & WebGL
        setLayerType(
            if (state.youtubeHwAccel) View.LAYER_TYPE_HARDWARE else View.LAYER_TYPE_SOFTWARE,
            null
        )

        val sharedBridge = ParrotExtBridge(context, viewModel)
        addJavascriptInterface(sharedBridge, "ParrotExtBridge")
        addJavascriptInterface(sharedBridge, "ParrotStoreBridge")

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(!tab.isIncognito)
        cookieManager.setAcceptThirdPartyCookies(
            this,
            !tab.isIncognito && !state.blockThirdPartyCookies
        )

        setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
            viewModel.updateFindMatches(activeMatchOrdinal, numberOfMatches)
        }

        setOnScrollChangeListener { _, _, scrollY, _, _ ->
            viewModel.updateTabProgress(tabId = tab.id, isAtTop = scrollY <= 2)
        }

        @Suppress("DEPRECATION")
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = !tab.isIncognito
            databaseEnabled = !tab.isIncognito
            textZoom = state.textZoom
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = true
            allowContentAccess = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = true
            displayZoomControls = false
            setSupportZoom(true)
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = if (tab.isIncognito) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
            userAgentString = desktopUserAgentFor(
                url = tab.url,
                defaultUa = state.uaProfile.ua,
                isDesktop = tab.isDesktop
            )
        }

        setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
            val lowerUrl = url.lowercase().substringBefore("?")
            if (lowerUrl.endsWith(".crx") || mimetype == "application/x-chrome-extension") {
                viewModel.installExtensionFromUrl(url)
            } else {
                viewModel.startManagedDownload(
                    url = url,
                    userAgent = userAgent.orEmpty(),
                    contentDisposition = contentDisposition.orEmpty(),
                    mimeType = mimetype.orEmpty()
                )
            }
        }

        setOnLongClickListener { v ->
            val wv = v as? WebView ?: return@setOnLongClickListener false
            val hit = wv.hitTestResult
            val extra = hit.extra?.trim().orEmpty()
            if (extra.startsWith("http://") || extra.startsWith("https://")) {
                when (hit.type) {
                    WebView.HitTestResult.IMAGE_TYPE,
                    WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                        viewModel.setLongPressTarget(LongPressContextTarget(url = extra, isImage = true))
                        true
                    }
                    WebView.HitTestResult.SRC_ANCHOR_TYPE -> {
                        viewModel.setLongPressTarget(LongPressContextTarget(url = extra, isImage = false))
                        true
                    }
                    else -> false
                }
            } else {
                false
            }
        }

        webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val reqUrl = request?.url?.toString() ?: return null
                if (reqUrl.contains("googlevideo.com/videoplayback")) {
                    val active = viewModel.uiState.value.activeTab
                    val clean = reqUrl
                        .replace(Regex("&range=[^&]+"), "")
                        .replace(Regex("\\?range=[^&]+&?"), "?")
                    val isAudio = clean.contains("mime=audio") || clean.contains("mime%3Daudio")
                    val isVideo = clean.contains("mime=video") || clean.contains("mime%3Dvideo")
                    if (isAudio || isVideo) {
                        ParrotExtBridge.captureStreamFromNative(
                            pageUrl = active.url,
                            title = active.title,
                            audioUrl = if (isAudio) clean else "",
                            videoUrl = if (isVideo) clean else ""
                        )
                    }
                }
                if (ParrotNativeShield.isTelemetryUrl(reqUrl)) {
                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                }
                val stAb = viewModel.uiState.value
                if (stAb.adblockEnabled && (stAb.abMode == 1 || stAb.abMode == 5) && (RustCore.shouldBlockUrl(reqUrl) || ParrotNativeShield.isAdUrl(reqUrl))) {
                    viewModel.recordAdBlocked(1)
                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val u = request?.url?.toString() ?: return false
                if (viewModel.handleUrlForInstalledApps(u)) {
                    return true
                }
                if (u.startsWith("http://") || u.startsWith("https://") || u.startsWith("about:")) {
                    if (view != null && isExtensionStoreUrl(u)) {
                        view.settings.userAgentString = desktopUserAgentFor(
                            url = u,
                            defaultUa = viewModel.uiState.value.uaProfile.ua,
                            isDesktop = tab.isDesktop
                        )
                    }
                    return false
                }
                return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                val u = url ?: return
                if (viewModel.handleUrlForInstalledApps(u)) {
                    view?.stopLoading()
                    return
                }
                if (view != null && isExtensionStoreUrl(u)) {
                    view.settings.userAgentString = desktopUserAgentFor(
                        url = u,
                        defaultUa = viewModel.uiState.value.uaProfile.ua,
                        isDesktop = tab.isDesktop
                    )
                    injectDesktopNavigatorShim(view)
                } else if (view != null && tab.isDesktop) {
                    injectDesktopNavigatorShim(view)
                }
                viewModel.updateTabProgress(
                    tabId = tab.id,
                    url = u,
                    isLoading = true,
                    canGoBack = view?.canGoBack() ?: false,
                    canGoForward = view?.canGoForward() ?: false
                )
                if (viewModel.uiState.value.backgroundPlaybackEnabled) {
                    injectBackgroundMediaSpoof(view)
                }
                injectExtensions(view, viewModel, u, "document_start")
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                val u = url ?: return
                if (view != null && (isExtensionStoreUrl(u) || tab.isDesktop)) {
                    injectDesktopNavigatorShim(view)
                }
                val pageTitle = view?.title ?: u
                viewModel.updateTabProgress(
                    tabId = tab.id,
                    url = u,
                    title = pageTitle,
                    progress = 100,
                    isLoading = false,
                    canGoBack = view?.canGoBack() ?: false,
                    canGoForward = view?.canGoForward() ?: false
                )
                viewModel.recordHistory(pageTitle, u, tab.isIncognito)
                viewModel.refreshAccountStatus()
                if (viewModel.uiState.value.backgroundPlaybackEnabled) {
                    injectBackgroundMediaSpoof(view)
                }
                if (isExtensionStoreUrl(u)) {
                    injectExtensionStoreInstaller(view, u)
                }
                if (u.contains("google.com") || u.contains("youtube.com")) {
                    injectGoogleProfileDetector(view)
                }
                val stNow = viewModel.uiState.value
                val hostLow = runCatching { Uri.parse(u).host.orEmpty().lowercase() }.getOrDefault("")
                val isWhitelisted = stNow.abWhitelist.any { it.isNotBlank() && hostLow.contains(it.lowercase()) }
                if (!isWhitelisted) {
                    val shieldJs = ParrotNativeShield.buildShieldJs(
                        enabled = stNow.adblockEnabled,
                        mode = stNow.abMode
                    )
                    if (shieldJs.isNotBlank()) view?.evaluateJavascript(shieldJs, null)
                }
                view?.evaluateJavascript(ParrotNativeShield.STREAMING_RAM_OPTIMIZER_JS, null)
                injectSpaAndVideoCornerButton(view)
                injectExtensions(view, viewModel, u, "document_idle")
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                viewModel.updateTabProgress(
                    tabId = tab.id,
                    progress = newProgress,
                    isLoading = newProgress < 100
                )
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    viewModel.updateTabProgress(tabId = tab.id, title = title)
                    if (tab.id == viewModel.uiState.value.activeTabId) {
                        viewModel.onMediaTitleChanged(title)
                    }
                }
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: android.webkit.ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                MainActivity.pendingFileChooserCallback?.onReceiveValue(null)
                MainActivity.pendingFileChooserCallback = filePathCallback
                val allowMultiple = fileChooserParams?.mode == FileChooserParams.MODE_OPEN_MULTIPLE
                val acceptTypes = fileChooserParams?.acceptTypes
                    ?.filter { it.isNotBlank() }
                    ?.toTypedArray()
                    ?: emptyArray()
                val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = if (acceptTypes.size == 1) acceptTypes[0] else "*/*"
                    if (acceptTypes.size > 1) {
                        putExtra(Intent.EXTRA_MIME_TYPES, acceptTypes)
                    }
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, allowMultiple)
                }
                val chooser = Intent.createChooser(intent, "Seleccionar archivo")
                val launcher = MainActivity.activeFileChooserLauncher
                if (launcher != null) {
                    launcher.invoke(chooser)
                    return true
                }
                MainActivity.pendingFileChooserCallback?.onReceiveValue(null)
                MainActivity.pendingFileChooserCallback = null
                return false
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view != null && callback != null) {
                    onEnterFullscreen(view, callback)
                }
            }

            override fun onHideCustomView() {
                onExitFullscreen()
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback?
            ) {
                callback?.invoke(origin, true, false)
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                request?.grant(request.resources)
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                // Handle OAuth popups & multi-account target="_blank" links (e.g. Google Drive /u/1) cleanly
                val result = view?.hitTestResult
                val targetUrl = result?.extra
                if (!targetUrl.isNullOrBlank() && (targetUrl.startsWith("http://") || targetUrl.startsWith("https://"))) {
                    viewModel.newTab(targetUrl, isIncognito = tab.isIncognito)
                    return true
                }
                val handled = java.util.concurrent.atomic.AtomicBoolean(false)
                val tempWebView = WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = !tab.isIncognito
                }
                tempWebView.webViewClient = object : WebViewClient() {
                    private fun forwardToNewTab(u: String): Boolean {
                        if (u.isBlank() || u == "about:blank") return false
                        if (handled.compareAndSet(false, true)) {
                            viewModel.newTab(u, isIncognito = tab.isIncognito)
                            tempWebView.post { runCatching { tempWebView.stopLoading(); tempWebView.destroy() } }
                        }
                        return true
                    }

                    override fun shouldOverrideUrlLoading(v: WebView?, req: WebResourceRequest?): Boolean {
                        val u = req?.url?.toString() ?: return false
                        return forwardToNewTab(u)
                    }

                    override fun onPageStarted(v: WebView?, url: String?, favicon: Bitmap?) {
                        if (url != null) forwardToNewTab(url)
                    }
                }
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                transport.webView = tempWebView
                resultMsg.sendToTarget()
                return true
            }
        }
    }
}

fun isExtensionStoreUrl(url: String): Boolean {
    val host = runCatching { Uri.parse(url).host?.lowercase().orEmpty() }.getOrDefault("")
    return host == "chromewebstore.google.com" ||
        (host == "chrome.google.com" && url.lowercase().contains("/webstore")) ||
        host == "microsoftedge.microsoft.com" ||
        host == "addons.opera.com"
}

fun desktopUserAgentFor(url: String, defaultUa: String, isDesktop: Boolean): String {
    val host = runCatching { Uri.parse(url).host?.lowercase().orEmpty() }.getOrDefault("")
    return when {
        host == "microsoftedge.microsoft.com" -> UserAgentProfile.EDGE_DESKTOP.ua
        host == "chromewebstore.google.com" || host == "chrome.google.com" || host == "addons.opera.com" -> UserAgentProfile.CHROME_DESKTOP.ua
        isDesktop -> UserAgentProfile.EDGE_DESKTOP.ua
        else -> defaultUa
    }
}

private fun injectSpaAndVideoCornerButton(webView: WebView?) {
    if (webView == null) return
    val js = """
        (function(){
          if (window !== window.top || window.__parrotSpaAndVidBtn) return;
          window.__parrotSpaAndVidBtn = true;
          var lastHref = location.href;
          function syncSpa(){
            if (document.hidden) return;
            if (location.href !== lastHref) {
              lastHref = location.href;
              try {
                if (window.ParrotStoreBridge && window.ParrotStoreBridge.onSpaUrlChanged) {
                  window.ParrotStoreBridge.onSpaUrlChanged(location.href, document.title || location.href);
                }
              } catch(_){}
            }
          }
          window.addEventListener('yt-navigate-finish', function(){ setTimeout(syncSpa, 120); });
          window.addEventListener('popstate', function(){ setTimeout(syncSpa, 120); });
          setInterval(syncSpa, 1100);

          var btn = null, cv = null, ctx = null, pinMenu = null, pinDot = null;
          function isPinned(){ try { return localStorage.getItem('__parrot_dl_pinned') === '1'; } catch(_){ return false; } }
          function setPinned(v){
            try { localStorage.setItem('__parrot_dl_pinned', v ? '1' : '0'); } catch(_){}
            if (pinDot) pinDot.style.display = v ? 'block' : 'none';
          }
          function loadPos(){
            try {
              var raw = localStorage.getItem('__parrot_dl_pos');
              if (raw) { var o = JSON.parse(raw); if (typeof o.x === 'number' && typeof o.y === 'number') return o; }
            } catch(_){}
            return null;
          }
          function savePos(x, y){
            try { localStorage.setItem('__parrot_dl_pos', JSON.stringify({ x: x, y: y })); } catch(_){}
          }
          function closePinMenu(){
            if (pinMenu && pinMenu.parentNode) pinMenu.parentNode.removeChild(pinMenu);
            pinMenu = null;
          }
          function showPinMenu(rect){
            closePinMenu();
            pinMenu = document.createElement('div');
            pinMenu.id = '__parrot_dl_pin_menu';
            var left = Math.max(10, Math.min(window.innerWidth - 150, rect.left - 48));
            var top = rect.top > 110 ? (rect.top - 92) : (rect.bottom + 8);
            pinMenu.style.cssText = 'position:fixed;left:'+left+'px;top:'+top+'px;z-index:2147483647;background:#1C1E23;color:#F1F5F9;border-radius:14px;padding:6px;min-width:136px;box-shadow:0 10px 28px rgba(0,0,0,0.45);font-family:sans-serif;display:flex;flex-direction:column;gap:4px;';
            function makeOpt(label, active, onTap){
              var b = document.createElement('button');
              b.type = 'button';
              b.textContent = label + (active ? ' ✓' : '');
              b.style.cssText = 'border:none;border-radius:10px;padding:9px 12px;text-align:left;font-size:13px;font-weight:600;background:'+(active ? 'rgba(56,189,248,0.22)' : 'transparent')+';color:'+(active ? '#7DD3FC' : '#F1F5F9')+';';
              b.addEventListener('click', function(ev){ ev.preventDefault(); ev.stopPropagation(); onTap(); closePinMenu(); });
              return b;
            }
            var pinned = isPinned();
            pinMenu.appendChild(makeOpt('Fijar', pinned, function(){ setPinned(true); }));
            pinMenu.appendChild(makeOpt('Desfijar', !pinned, function(){ setPinned(false); }));
            document.body.appendChild(pinMenu);
            setTimeout(function(){
              var dismiss = function(ev){ if (pinMenu && !pinMenu.contains(ev.target)) { closePinMenu(); document.removeEventListener('touchstart', dismiss, true); document.removeEventListener('click', dismiss, true); } };
              document.addEventListener('touchstart', dismiss, true);
              document.addEventListener('click', dismiss, true);
            }, 60);
          }

          function mountBtn(){
            try {
              var h = location.hostname.toLowerCase();
              var supported = h.indexOf('youtube.com') >= 0 || h.indexOf('tiktok.com') >= 0 || h.indexOf('instagram.com') >= 0 || h.indexOf('twitch.tv') >= 0 || h.indexOf('facebook.com') >= 0;
              if (!supported) { if (btn) btn.style.display = 'none'; return; }
              var isWatch = location.pathname.indexOf('/watch') >= 0 || location.pathname.indexOf('/shorts/') >= 0 || location.pathname.indexOf('/live/') >= 0 || h.indexOf('youtube.com') < 0;
              var v = document.querySelector('video');
              if (!isWatch || !v) { if (btn) btn.style.display = 'none'; return; }
              if (!btn || !document.body.contains(btn)) {
                var NS = 'http://www.w3.org/2000/svg';
                btn = document.createElement('button');
                btn.id = '__parrot_vid_dl_btn';
                btn.type = 'button';
                var saved = loadPos();
                var initLeft = saved ? Math.max(8, Math.min(window.innerWidth - 48, saved.x)) : Math.max(8, window.innerWidth - 56);
                var initTop = saved ? Math.max(56, Math.min(window.innerHeight - 56, saved.y)) : Math.max(80, window.innerHeight - 148);
                btn.style.cssText = 'position:fixed;left:'+initLeft+'px;top:'+initTop+'px;z-index:2147483640;width:42px;height:42px;border-radius:50%;border:none;display:flex;align-items:center;justify-content:center;background:#FFFFFF;color:#111111;box-shadow:0 4px 16px rgba(0,0,0,0.38);padding:0;opacity:0.95;touch-action:none;user-select:none;';
                var svg = document.createElementNS(NS, 'svg');
                svg.setAttribute('viewBox', '0 0 24 24');
                svg.setAttribute('width', '20');
                svg.setAttribute('height', '20');
                svg.setAttribute('fill', 'none');
                svg.setAttribute('stroke', 'currentColor');
                svg.setAttribute('stroke-width', '2.3');
                svg.setAttribute('stroke-linecap', 'round');
                svg.setAttribute('stroke-linejoin', 'round');
                var p = document.createElementNS(NS, 'path');
                p.setAttribute('d', 'M12 4v11m0 0-4.5-4.5M12 15l4.5-4.5M5 19.5h14');
                svg.appendChild(p);
                btn.appendChild(svg);

                pinDot = document.createElement('span');
                pinDot.style.cssText = 'position:absolute;top:2px;right:2px;width:8px;height:8px;border-radius:50%;background:#0284C7;display:'+(isPinned() ? 'block' : 'none')+';pointer-events:none;';
                btn.appendChild(pinDot);

                var startX = 0, startY = 0, origL = 0, origT = 0, moved = false, holdTimer = null, holdTriggered = false;
                btn.addEventListener('touchstart', function(e){
                  if (!e.touches || !e.touches.length) return;
                  var t = e.touches[0];
                  startX = t.clientX; startY = t.clientY;
                  var r = btn.getBoundingClientRect();
                  origL = r.left; origT = r.top;
                  moved = false; holdTriggered = false;
                  clearTimeout(holdTimer);
                  holdTimer = setTimeout(function(){
                    if (!moved) {
                      holdTriggered = true;
                      try { if (navigator.vibrate) navigator.vibrate(35); } catch(_){}
                      showPinMenu(btn.getBoundingClientRect());
                    }
                  }, 5000);
                }, { passive: true });

                btn.addEventListener('touchmove', function(e){
                  if (!e.touches || !e.touches.length) return;
                  var t = e.touches[0];
                  var dx = t.clientX - startX, dy = t.clientY - startY;
                  if (Math.abs(dx) > 8 || Math.abs(dy) > 8) {
                    moved = true;
                    clearTimeout(holdTimer);
                    if (!isPinned()) {
                      e.preventDefault();
                      var nx = Math.max(6, Math.min(window.innerWidth - 48, origL + dx));
                      var ny = Math.max(52, Math.min(window.innerHeight - 52, origT + dy));
                      btn.style.left = nx + 'px';
                      btn.style.top = ny + 'px';
                    }
                  }
                }, { passive: false });

                btn.addEventListener('touchend', function(e){
                  clearTimeout(holdTimer);
                  if (moved && !isPinned()) {
                    var r = btn.getBoundingClientRect();
                    savePos(Math.round(r.left), Math.round(r.top));
                    return;
                  }
                  if (holdTriggered) {
                    e.preventDefault();
                    return;
                  }
                }, { passive: false });

                btn.addEventListener('touchcancel', function(){ clearTimeout(holdTimer); }, { passive: true });

                btn.onclick = function(e){
                  e.preventDefault();
                  e.stopPropagation();
                  if (moved || holdTriggered) { moved = false; holdTriggered = false; return; }
                  try {
                    if (window.ParrotStoreBridge && window.ParrotStoreBridge.openVideoDownload) {
                      window.ParrotStoreBridge.openVideoDownload(location.href);
                    }
                  } catch(_){}
                };
                document.body.appendChild(btn);
              }
              btn.style.display = 'flex';
              try {
                if (v.videoWidth > 32 && v.videoHeight > 32) {
                  if (!cv) { cv = document.createElement('canvas'); cv.width = 12; cv.height = 12; ctx = cv.getContext('2d', { willReadFrequently: true }); }
                  if (ctx) {
                    ctx.drawImage(v, Math.max(0, v.videoWidth - 80), 0, 80, 80, 0, 0, 12, 12);
                    var px = ctx.getImageData(0, 0, 12, 12).data;
                    var sum = 0, cnt = 0;
                    for (var i = 0; i < px.length; i += 4) { sum += 0.299*px[i] + 0.587*px[i+1] + 0.114*px[i+2]; cnt++; }
                    var luma = cnt ? (sum / cnt) : 60;
                    if (luma > 165) { btn.style.background = '#121316'; btn.style.color = '#FFFFFF'; }
                    else { btn.style.background = '#FFFFFF'; btn.style.color = '#121316'; }
                  }
                }
              } catch(_){}
            } catch(_){}
          }
          setInterval(mountBtn, 1200);
        })();
    """.trimIndent()
    webView.evaluateJavascript(js, null)
}

private fun injectGoogleProfileDetector(webView: WebView?) {
    if (webView == null) return
    val js = """
        (function(){
          try {
            if (!window.ParrotStoreBridge || !window.ParrotStoreBridge.reportGoogleProfile) return;
            function scan(){
              var img = document.querySelector('a[aria-label*="Google"] img[src*="googleusercontent.com"], button[aria-label*="cuenta"] img[src*="googleusercontent.com"], button[aria-label*="Account"] img[src*="googleusercontent.com"], img.gb_O[src*="googleusercontent.com"], img#img[src*="googleusercontent.com"]');
              if (!img || !img.src) return;
              var label = (img.closest('a,button') && img.closest('a,button').getAttribute('aria-label')) || '';
              var emailMatch = label.match(/[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}/);
              var email = emailMatch ? emailMatch[0] : '';
              var name = '';
              var mName = label.match(/:\s*([^\n(]+)/);
              if (mName) name = mName[1].trim();
              window.ParrotStoreBridge.reportGoogleProfile(name, email, img.src);
            }
            setTimeout(scan, 1200);
            setTimeout(scan, 3500);
          } catch(e){}
        })();
    """.trimIndent()
    webView.evaluateJavascript(js, null)
}

private fun injectExtensionStoreInstaller(webView: WebView?, url: String) {
    if (webView == null) return
    val js = """
        (function(){
          function detectStoreExt(){
            var h = location.hostname.toLowerCase();
            var p = location.pathname;
            if (h.indexOf('chromewebstore.google.com') >= 0 || h.indexOf('chrome.google.com') >= 0) {
              var m = p.match(/\/([a-p]{32})(?:\/|$|\?)/i);
              if (m) return { id: m[1], store: 'chrome' };
            }
            if (h.indexOf('microsoftedge.microsoft.com') >= 0) {
              var m2 = p.match(/\/([a-p]{32})(?:\/|$|\?)/i);
              if (m2) return { id: m2[1], store: 'edge' };
            }
            if (h.indexOf('addons.opera.com') >= 0) {
              var m3 = p.match(/\/extensions\/details\/([^\/?#]+)/i);
              if (m3) return { id: m3[1], store: 'opera' };
            }
            return null;
          }
          function ensureBtn(){
            var info = detectStoreExt();
            var existing = document.getElementById('__parrot_store_install_btn');
            if (!info) { if (existing) existing.remove(); return; }
            // Hide misleading "not available for your device" warnings on store pages
            try {
              var nodes = document.querySelectorAll('div, span, p');
              for (var i = 0; i < Math.min(nodes.length, 260); i++) {
                var txt = (nodes[i].textContent || '').trim().toLowerCase();
                if (txt.length > 10 && txt.length < 110 && (txt.indexOf('no está disponible para tu dispositivo') >= 0 || txt.indexOf('not available for your device') >= 0 || txt.indexOf('solo disponible en computadoras') >= 0)) {
                  if (nodes[i].children.length === 0) nodes[i].textContent = 'Compatible con Parrot Browser (Rust)';
                }
              }
            } catch(_){}
            if (existing && existing.dataset.extId === info.id) return;
            if (existing) existing.remove();
            var btn = document.createElement('button');
            btn.id = '__parrot_store_install_btn';
            btn.dataset.extId = info.id;
            btn.type = 'button';
            btn.textContent = 'Instalar en Parrot';
            btn.style.cssText = 'position:fixed;right:16px;bottom:22px;z-index:2147483647;border:none;outline:none;background:#3A6B88;color:#FFFFFF;font-family:-apple-system,Roboto,sans-serif;font-size:14px;font-weight:700;padding:12px 20px;border-radius:999px;box-shadow:0 10px 26px rgba(0,0,0,.28);cursor:pointer;';
            btn.onclick = function(){
              btn.textContent = 'Instalando...';
              btn.disabled = true;
              try {
                if (window.ParrotStoreBridge) {
                  window.ParrotStoreBridge.installStoreExtension(info.id, info.store);
                }
              } catch(_){}
              setTimeout(function(){ btn.textContent = 'Instalar en Parrot'; btn.disabled = false; }, 3500);
            };
            document.documentElement.appendChild(btn);
          }
          ensureBtn();
          if (!window.__parrotStoreWatcher) {
            window.__parrotStoreWatcher = setInterval(ensureBtn, 1100);
          }
        })();
    """.trimIndent()
    webView.evaluateJavascript(js, null)
}

private fun injectDesktopNavigatorShim(webView: WebView?) {
    if (webView == null) return
    val js = """
        (function(){
          if(window.__parrotDesktopShim) return;
          window.__parrotDesktopShim = true;
          try {
            Object.defineProperty(navigator, 'platform', { get: function(){ return 'Win32'; }, configurable: true });
            Object.defineProperty(navigator, 'maxTouchPoints', { get: function(){ return 0; }, configurable: true });
            Object.defineProperty(navigator, 'userAgentData', {
              get: function(){
                return {
                  brands: [
                    { brand: 'Google Chrome', version: '131' },
                    { brand: 'Chromium', version: '131' },
                    { brand: 'Not_A Brand', version: '24' }
                  ],
                  mobile: false,
                  platform: 'Windows',
                  getHighEntropyValues: function(){
                    return Promise.resolve({
                      architecture: 'x86',
                      bitness: '64',
                      model: '',
                      platform: 'Windows',
                      platformVersion: '15.0.0',
                      uaFullVersion: '131.0.0.0',
                      fullVersionList: [
                        { brand: 'Google Chrome', version: '131.0.0.0' },
                        { brand: 'Chromium', version: '131.0.0.0' }
                      ]
                    });
                  }
                };
              },
              configurable: true
            });
            if (!window.chrome) window.chrome = {};
            if (!window.chrome.runtime) window.chrome.runtime = {};
          } catch(e){}
        })();
    """.trimIndent()
    webView.evaluateJavascript(js, null)
}

private fun injectBackgroundMediaSpoof(webView: WebView?) {
    if (webView == null) return
    val js = """
        (function(){
          if(window.__parrotBgMediaPatched) return;
          window.__parrotBgMediaPatched = true;
          try {
            Object.defineProperty(document, 'hidden', { get: function(){ return false; }, configurable: true });
            Object.defineProperty(document, 'visibilityState', { get: function(){ return 'visible'; }, configurable: true });
            Object.defineProperty(document, 'webkitHidden', { get: function(){ return false; }, configurable: true });
            Object.defineProperty(document, 'webkitVisibilityState', { get: function(){ return 'visible'; }, configurable: true });
          } catch(e){}
          var blockEvt = function(e){ e.stopImmediatePropagation(); };
          ['visibilitychange','webkitvisibilitychange','pagehide','blur'].forEach(function(ev){
            window.addEventListener(ev, blockEvt, true);
            document.addEventListener(ev, blockEvt, true);
          });
          if (!window.__parrotTitleWatcher) {
            window.__parrotLastSentTitle = '';
            window.__parrotLastMediaSig = '';
            window.__parrotEverPlayed = false;
            var emitTitle = function() {
              try {
                var md = (navigator.mediaSession && navigator.mediaSession.metadata && navigator.mediaSession.metadata.title) || '';
                var domEl = document.querySelector('h2.slim-video-information-title, ytm-slim-video-metadata-section-renderer h2, ytmusic-player-bar .title, #movie_player .ytp-title-link');
                var domT = (domEl && domEl.innerText) ? domEl.innerText.trim() : '';
                var t = (md || domT || document.title || '').trim();
                if (t && t !== window.__parrotLastSentTitle && window.ParrotExtBridge) {
                  window.__parrotLastSentTitle = t;
                  window.ParrotExtBridge.onMediaTitleChanged(t);
                }
                var els = Array.from(document.querySelectorAll('video,audio'));
                var isPlaying = els.some(function(m){ return !m.paused && !m.ended && m.currentTime > 0; });
                if (isPlaying) window.__parrotEverPlayed = true;
                var hasMedia = els.length > 0 && window.__parrotEverPlayed;
                var sig = hasMedia + ':' + isPlaying;
                if (sig !== window.__parrotLastMediaSig && window.ParrotExtBridge && typeof window.ParrotExtBridge.onMediaPlaybackStateChanged === 'function') {
                  window.__parrotLastMediaSig = sig;
                  window.ParrotExtBridge.onMediaPlaybackStateChanged(hasMedia, isPlaying);
                }
              } catch(e){}
            };
            window.__parrotTitleWatcher = setInterval(emitTitle, 900);
            document.addEventListener('play', emitTitle, true);
            document.addEventListener('pause', emitTitle, true);
            document.addEventListener('ended', emitTitle, true);
            var titleEl = document.querySelector('title');
            if (titleEl && window.MutationObserver) {
              new MutationObserver(emitTitle).observe(titleEl, { childList: true, characterData: true, subtree: true });
            }
            if (!window.__parrotYtCapHooked) {
              window.__parrotYtCapHooked = true;
              var capA = '', capV = '', capH = '';
              var capUrl = function(u) {
                try {
                  if (!u || typeof u !== 'string' || u.indexOf('googlevideo.com/videoplayback') < 0) return;
                  if (location.href !== capH) { capH = location.href; capA = ''; capV = ''; }
                  var cu = u.replace(/&range=[^&]+/g, '').replace(/\?range=[^&]+&?/, '?');
                  var ch = false;
                  if ((cu.indexOf('mime=audio') >= 0 || cu.indexOf('mime%3Daudio') >= 0) && cu !== capA) { capA = cu; ch = true; }
                  else if ((cu.indexOf('mime=video') >= 0 || cu.indexOf('mime%3Dvideo') >= 0) && cu !== capV) { capV = cu; ch = true; }
                  if (ch && window.ParrotExtBridge && typeof window.ParrotExtBridge.onYouTubeStreamsCaptured === 'function') {
                    window.ParrotExtBridge.onYouTubeStreamsCaptured(location.href, document.title || 'YouTube', capA, capV);
                  }
                } catch(_){}
              };
              if (window.fetch) {
                var of = window.fetch;
                window.fetch = function(inp) {
                  var u = typeof inp === 'string' ? inp : (inp && inp.url ? inp.url : '');
                  capUrl(u);
                  return of.apply(this, arguments);
                };
              }
              var ox = XMLHttpRequest.prototype.open;
              XMLHttpRequest.prototype.open = function(m, u) {
                capUrl(u);
                return ox.apply(this, arguments);
              };
            }
          }
        })();
    """.trimIndent()
    webView.evaluateJavascript(js, null)
}

private fun injectExtensions(
    webView: WebView?,
    viewModel: BrowserViewModel,
    url: String,
    runAt: String
) {
    if (webView == null || (!url.startsWith("http://") && !url.startsWith("https://"))) return
    val bundleJson = RustCore.getScriptsForUrl(viewModel.extensionsDir.absolutePath, url, runAt)
    val script = runCatching { JSONObject(bundleJson).optString("script") }.getOrDefault("")
    if (script.isNotBlank()) {
        webView.evaluateJavascript(script, null)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ExtensionPopupWebView(
    modifier: Modifier = Modifier,
    ext: ExtensionInfo,
    viewModel: BrowserViewModel
) {
    val popupFile = java.io.File(ext.rootDir, ext.popupPath ?: "popup/popup.html")
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                val sharedBridge = ParrotExtBridge(context, viewModel)
        addJavascriptInterface(sharedBridge, "ParrotExtBridge")
        addJavascriptInterface(sharedBridge, "ParrotStoreBridge")
                isVerticalScrollBarEnabled = true
                isNestedScrollingEnabled = true
                setOnTouchListener { v, _ ->
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                    false
                }
                @Suppress("DEPRECATION")
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    allowFileAccess = true
                    allowFileAccessFromFileURLs = true
                    allowUniversalAccessFromFileURLs = true
                }
                val rawHtml = runCatching { popupFile.readText() }.getOrDefault("<html><body>No encontrado</body></html>")
                val polyfill = RustCore.getExtensionPolyfill(ext.id)
                val isDark = viewModel.uiState.value.isDarkTheme
                val themeCss = if (isDark) {
                    """
                    <style id="parrot-theme-override">
                      :root, body, body[data-theme], body[data-accent] {
                        --bg-primary: #171819 !important;
                        --bg-surface: #212325 !important;
                        --bg-surface-alt: #2A2D30 !important;
                        --bg-hover: #34383B !important;
                        --accent-muted: #D96B64 !important;
                        --accent-muted-hover: #E07D77 !important;
                        --switch-on: #D96B64 !important;
                        --switch-off: #34383B !important;
                        --text-main: #E6E8E7 !important;
                        --text-secondary: #9EA2A0 !important;
                        --text-muted: #9EA2A0 !important;
                        --danger-muted: #D4746E !important;
                      }
                      body, .card, .section, .dev-dl-card, .flat-btn, select, input {
                        border: none !important;
                        box-shadow: none !important;
                      }
                      body {
                        padding: 8px 10px !important;
                        font-size: 12px !important;
                      }
                      .card, .section, .dev-dl-card {
                        border-radius: 12px !important;
                        padding: 9px 10px !important;
                        margin-bottom: 8px !important;
                      }
                      .stats-grid, .toggle-list { gap: 6px !important; }
                      .stat-card, .toggle-row { padding: 7px 9px !important; }
                      .flat-btn, .dev-dl-select, input {
                        min-height: 34px !important;
                        font-size: 12px !important;
                        padding: 6px 9px !important;
                      }
                      .section-header { margin-bottom: 6px !important; }
                      .scrollable-options { max-height: none !important; overflow: visible !important; }
                    </style>
                    """.trimIndent()
                } else {
                    """
                    <style id="parrot-theme-override">
                      :root, body, body[data-theme], body[data-accent] {
                        --bg-primary: #F7F6F3 !important;
                        --bg-surface: #FFFFFF !important;
                        --bg-surface-alt: #EDEBE7 !important;
                        --bg-hover: #E2DFDA !important;
                        --accent-muted: #C43E37 !important;
                        --accent-muted-hover: #D45049 !important;
                        --switch-on: #C43E37 !important;
                        --switch-off: #E2DFDA !important;
                        --text-main: #232524 !important;
                        --text-secondary: #616462 !important;
                        --text-muted: #616462 !important;
                        --danger-muted: #B54A43 !important;
                      }
                      body, .card, .section, .dev-dl-card, .flat-btn, select, input {
                        border: none !important;
                        box-shadow: none !important;
                      }
                      body {
                        padding: 8px 10px !important;
                        font-size: 12px !important;
                      }
                      .card, .section, .dev-dl-card {
                        border-radius: 12px !important;
                        padding: 9px 10px !important;
                        margin-bottom: 8px !important;
                      }
                      .stats-grid, .toggle-list { gap: 6px !important; }
                      .stat-card, .toggle-row { padding: 7px 9px !important; }
                      .flat-btn, .dev-dl-select, input {
                        min-height: 34px !important;
                        font-size: 12px !important;
                        padding: 6px 9px !important;
                      }
                      .section-header { margin-bottom: 6px !important; }
                      .scrollable-options { max-height: none !important; overflow: visible !important; }
                    </style>
                    """.trimIndent()
                }
                val headInjection = "<script>$polyfill</script>$themeCss"
                val injectedHtml = when {
                    rawHtml.contains("</head>") -> rawHtml.replaceFirst("</head>", "$headInjection</head>")
                    rawHtml.contains("<head>") -> rawHtml.replaceFirst("<head>", "<head>$headInjection")
                    else -> "$headInjection$rawHtml"
                }
                val baseDirUrl = "file://${popupFile.parentFile?.absolutePath ?: ext.rootDir}/"
                loadDataWithBaseURL(baseDirUrl, injectedHtml, "text/html", "UTF-8", null)
            }
        }
    )
}
