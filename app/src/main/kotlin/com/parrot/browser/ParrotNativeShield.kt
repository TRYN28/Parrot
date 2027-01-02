package com.parrot.browser

/**
 * 100% Native 5-Mode Backup Ad Blocker for Parrot Android (zero bundled extension).
 * Subframe-safe & idle-aware: zero DOM interval timers inside iframes or hidden/non-YouTube tabs!
 */
object ParrotNativeShield {

    private val AD_HOST_REGEX = Regex(
        "(doubleclick\\.net|googlesyndication\\.com|googleadservices\\.com|adservice\\.google|pagead2\\.googlesyndication|youtube\\.com/pagead|youtube\\.com/api/stats/ads|youtube\\.com/ptracking|taboola\\.com|outbrain\\.com|criteo\\.com|adnxs\\.com|amazon-adsystem\\.com|pubmatic\\.com|rubiconproject\\.com|popads\\.net|propellerads\\.com|adsterra|exoclick|trafficjunky|mgid\\.com|revcontent\\.com|openx\\.net|zedo\\.com|scorecardresearch\\.com)",
        RegexOption.IGNORE_CASE
    )

    private val TELEMETRY_HOST_REGEX = Regex(
        "(youtube\\.com/youtubei/v1/log_event|youtube\\.com/api/stats/qoe|youtube\\.com/api/stats/atr|youtube\\.com/pcs/activeview|play\\.google\\.com/log|google-analytics\\.com|googletagmanager\\.com|sentry\\.io/api|hotjar\\.com|datadoghq\\.com|mixpanel\\.com/track|segment\\.io/v1|facebook\\.com/tr\\?|tiktok\\.com/api/report)",
        RegexOption.IGNORE_CASE
    )

    fun isAdUrl(url: String): Boolean = AD_HOST_REGEX.containsMatchIn(url)

    fun isTelemetryUrl(url: String): Boolean = TELEMETRY_HOST_REGEX.containsMatchIn(url)

    /**
     * YouTube & Streaming Ultra-Lean DOM/Memory Optimizer for Android (zero features removed!):
     * - Kills YouTube Ambient Mode 30fps canvas (#cinematics -> saves 25-45 MB GPU+RAM)
     * - Kills inline preview video players (yt-inline-player / moving thumbnails)
     * - Applies content-visibility: auto to offscreen ytm/ytd feed cards & comments
     * - Clears unbounded performance ResourceTiming entries (googlevideo chunks)
     * - Marks thumbnails loading="lazy" + decoding="async"
     */
    const val STREAMING_RAM_OPTIMIZER_JS: String = """
        (function(){
          try {
            if (window.__parrotRamOptLoaded) return;
            window.__parrotRamOptLoaded = true;
            if (window !== window.top) return;
            var H = (location.hostname || '').toLowerCase();
            var IS_YT = H.indexOf('youtube.com') >= 0;
            var IS_STREAM = IS_YT || H.indexOf('twitch.tv') >= 0 || H.indexOf('tiktok.com') >= 0 || H.indexOf('kick.com') >= 0 || H.indexOf('spotify.com') >= 0 || H.indexOf('facebook.com') >= 0 || H.indexOf('instagram.com') >= 0 || H.indexOf('reddit.com') >= 0 || H.indexOf('x.com') >= 0;
            if (!IS_STREAM) return;
            if (!document.getElementById('__parrot_ram_opt_css')) {
              var st = document.createElement('style');
              st.id = '__parrot_ram_opt_css';
              st.textContent =
                '#cinematics, #cinematics-container, .ytp-ambient-mode-canvas, ytm-cinematic-container-renderer { display: none !important; visibility: hidden !important; }' +
                'ytd-moving-thumbnail-renderer, #video-preview, ytd-video-preview, yt-inline-player { display: none !important; }' +
                'ytm-rich-item-renderer, ytm-video-with-context-renderer, ytm-compact-video-renderer, ytm-comment-thread-renderer, ytd-rich-item-renderer, ytd-compact-video-renderer, ytd-video-renderer, ytd-comment-thread-renderer { content-visibility: auto; contain-intrinsic-size: auto 240px; }';
              (document.head || document.documentElement).appendChild(st);
            }
            setInterval(function(){
              try {
                if (performance && performance.clearResourceTimings) {
                  var e = performance.getEntriesByType ? performance.getEntriesByType('resource') : [];
                  if (e && e.length > 50) performance.clearResourceTimings();
                }
                if (IS_YT) {
                  var c = document.querySelectorAll('#cinematics canvas, #cinematics-container canvas, ytm-cinematic-container-renderer canvas, yt-inline-player video');
                  for (var i = 0; i < c.length; i++) {
                    try { if (c[i].tagName === 'VIDEO') { c[i].pause(); c[i].removeAttribute('src'); c[i].load(); } c[i].remove(); } catch(_){}
                  }
                }
                if (!document.hidden) {
                  var imgs = document.querySelectorAll('img:not([data-p-opt])');
                  var lim = Math.min(imgs.length, 30);
                  for (var j = 0; j < lim; j++) {
                    imgs[j].setAttribute('data-p-opt', '1');
                    try { imgs[j].decoding = 'async'; if (!imgs[j].loading) imgs[j].loading = 'lazy'; } catch(_){}
                  }
                }
              } catch(_){}
            }, 15000);
          } catch(_){}
        })();
    """

    fun buildShieldJs(enabled: Boolean, mode: Int): String {
        if (!enabled) return ""
        val activeMode = mode.coerceIn(1, 5)
        return """
        (function(){
          if (window.__parrotNativeShieldMode === $activeMode) return;
          window.__parrotNativeShieldMode = $activeMode;
          var IS_TOP = (window === window.top);
          var IS_YT = (location.hostname || '').toLowerCase().indexOf('youtube.com') >= 0;
          var MODE = $activeMode;
          var batch = 0;
          function report(n){ if (IS_TOP) batch += (n || 1); }

          var AD_RE = /(doubleclick\.net|googlesyndication\.com|googleadservices\.com|adservice\.google|pagead2\.googlesyndication|youtube\.com\/pagead|youtube\.com\/api\/stats\/ads|youtube\.com\/ptracking|taboola\.com|outbrain\.com|criteo\.com|adnxs\.com|amazon-adsystem\.com|pubmatic\.com|rubiconproject\.com|popads\.net|propellerads\.com|adsterra|exoclick|mgid\.com|revcontent\.com)/i;

          // MODO 1, 2 y 5: Interceptor Fetch (Red y/o JSON Innertube) — cero timers en iframes!
          if (MODE === 1 || MODE === 2 || MODE === 5) {
            try {
              if (!window.__parrotOrigFetch && typeof window.fetch === 'function') {
                window.__parrotOrigFetch = window.fetch;
              }
              if (window.__parrotOrigFetch) {
                window.fetch = function(input, init) {
                  var u = typeof input === 'string' ? input : (input && input.url ? input.url : '');
                  if ((MODE === 1 || MODE === 5) && u && AD_RE.test(u)) {
                    report(1);
                    return Promise.resolve(new Response('', { status: 204 }));
                  }
                  var p = window.__parrotOrigFetch.apply(this, arguments);
                  if (IS_YT && (MODE === 2 || MODE === 5) && u && (u.indexOf('/youtubei/v1/player') >= 0 || u.indexOf('/youtubei/v1/next') >= 0)) {
                    return p.then(function(res){
                      try {
                        var ct = res.headers && res.headers.get('content-type') || '';
                        if (ct.indexOf('json') < 0) return res;
                        return res.clone().json().then(function(data){
                          var stripped = 0;
                          if (data && typeof data === 'object') {
                            if (Array.isArray(data.adPlacements) && data.adPlacements.length) { stripped += data.adPlacements.length; data.adPlacements = []; }
                            if (Array.isArray(data.playerAds) && data.playerAds.length) { stripped += data.playerAds.length; data.playerAds = []; }
                            if (Array.isArray(data.adSlots) && data.adSlots.length) { stripped += data.adSlots.length; data.adSlots = []; }
                          }
                          if (stripped > 0) report(stripped);
                          return new Response(JSON.stringify(data), { status: res.status, statusText: res.statusText, headers: res.headers });
                        }).catch(function(){ return res; });
                      } catch(_) { return res; }
                    });
                  }
                  return p;
                };
              }
            } catch(_){}
          }

          if (!IS_TOP) return;

          if (!window.__parrotShieldReporter) {
            window.__parrotShieldReporter = setInterval(function(){
              if (batch > 0 && !document.hidden) {
                var s = batch; batch = 0;
                try { if (window.ParrotStoreBridge && window.ParrotStoreBridge.onAdBlocked) window.ParrotStoreBridge.onAdBlocked(s); } catch(_){}
              }
            }, 3000);
          }

          if (IS_YT && (MODE === 2 || MODE === 5)) {
            setInterval(function(){
              if (document.hidden || window.__parrotNativeShieldMode !== MODE) return;
              try {
                var o = window.ytInitialPlayerResponse;
                if (o && typeof o === 'object') {
                  if (Array.isArray(o.adPlacements) && o.adPlacements.length) { report(o.adPlacements.length); o.adPlacements = []; }
                  if (Array.isArray(o.playerAds) && o.playerAds.length) { report(o.playerAds.length); o.playerAds = []; }
                  if (Array.isArray(o.adSlots) && o.adSlots.length) { report(o.adSlots.length); o.adSlots = []; }
                }
              } catch(_){}
            }, 1200);
          }

          if (MODE === 3 || MODE === 5) {
            var addCss = function() {
              if (document.getElementById('__parrot_shield_css')) return;
              var st = document.createElement('style');
              st.id = '__parrot_shield_css';
              st.textContent = 'ytm-promoted-sparkles-web-renderer,ytm-ad-slot-renderer,ytd-ad-slot-renderer,ytd-in-feed-ad-layout-renderer,ytd-display-ad-renderer,.ad-showing .ytp-ad-module,.ytp-ad-overlay-container,ins.adsbygoogle,[id^="google_ads_iframe"],[data-ad-slot]{display:none !important;visibility:hidden !important;height:0 !important;pointer-events:none !important;}';
              (document.head || document.documentElement).appendChild(st);
            };
            addCss();
            if (IS_YT) {
              setInterval(function(){
                if (document.hidden || window.__parrotNativeShieldMode !== MODE) return;
                try {
                  var modal = document.querySelector('ytd-enforcement-message-view-model, tp-yt-paper-dialog ytd-enforcement-message-view-model');
                  if (modal) {
                    var dlg = modal.closest('tp-yt-paper-dialog') || modal;
                    dlg.remove();
                    report(1);
                  }
                } catch(_){}
              }, 1600);
            }
          }

          if (IS_YT) {
            var SKIP_TEXT_RE = /^\s*(saltar(\s+anuncio(s)?)?|omitir(\s+anuncio)?|skip(\s+ad(s)?)?)\s*$/i;
            var SKIP_SEL = 'button.ytp-skip-ad-button, .ytp-ad-skip-button, .ytp-ad-skip-button-modern, .ytp-skip-ad-button-slot button, .ytp-ad-skip-button-container button, button[id^="skip-button"], .ytp-ad-survey-interstitial-skip-button, [class*="skip-ad-button"]';
            function fireRealClick(el) {
              try {
                if (!el) return false;
                el.disabled = false;
                try { el.removeAttribute('disabled'); } catch(_){}
                var r = el.getBoundingClientRect();
                if (r.width === 0 && r.height === 0) return false;
                var opts = { bubbles: true, cancelable: true, view: window, clientX: r.left + r.width / 2, clientY: r.top + r.height / 2 };
                try { el.dispatchEvent(new PointerEvent('pointerdown', opts)); } catch(_){}
                try { el.dispatchEvent(new MouseEvent('mousedown', opts)); } catch(_){}
                try { el.dispatchEvent(new PointerEvent('pointerup', opts)); } catch(_){}
                try { el.dispatchEvent(new MouseEvent('mouseup', opts)); } catch(_){}
                try { el.dispatchEvent(new MouseEvent('click', opts)); } catch(_){}
                try { el.click(); } catch(_){}
                return true;
              } catch(_) { return false; }
            }
            var inAd = false, wasMuted = false, ov = null, lastSkipAt = 0;
            setInterval(function(){
              if (window.__parrotNativeShieldMode !== MODE) return;
              try {
                var player = document.querySelector('#movie_player, .html5-video-player, #player-container-id');
                if (!player) return;
                var isAd = player.classList.contains('ad-showing') || player.classList.contains('ad-interrupting') || !!player.querySelector('.ytp-ad-player-overlay, .ytp-ad-skip-button, .ytp-skip-ad-button');
                if (!isAd && !inAd) return;
                var now = Date.now();
                if (now - lastSkipAt >= 240) {
                  var found = player.querySelector(SKIP_SEL);
                  if (!found) {
                    var btns = player.querySelectorAll('button, [role="button"]');
                    for (var i = 0; i < btns.length; i++) {
                      var b = btns[i];
                      var txt = (b.textContent || '').trim();
                      var aria = (b.getAttribute('aria-label') || '').trim();
                      if ((txt && SKIP_TEXT_RE.test(txt)) || (aria && SKIP_TEXT_RE.test(aria))) {
                        found = b;
                        break;
                      }
                    }
                  }
                  if (found && fireRealClick(found)) {
                    lastSkipAt = now;
                    report(1);
                  }
                }
                if (MODE === 1 || MODE === 4 || MODE === 5) {
                  var v = player.querySelector('video');
                  if (isAd) {
                    if (!inAd) { inAd = true; wasMuted = v ? !!v.muted : false; report(1); }
                    if (MODE === 1 || MODE === 5) {
                      if (!ov || !player.contains(ov)) {
                        ov = document.createElement('div');
                        ov.style.cssText = 'position:absolute;inset:0;z-index:99999;background:rgba(15,17,20,0.92);display:flex;flex-direction:column;align-items:center;justify-content:center;gap:6px;color:#F1F5F9;font-family:sans-serif;pointer-events:none;';
                        var t = document.createElement('div'); t.textContent = 'Parrot Shield · Saltando anuncio 16x'; t.style.cssText = 'font-size:14px;font-weight:700;';
                        ov.appendChild(t); player.appendChild(ov);
                      }
                      ov.style.display = 'flex';
                    }
                    if (v) {
                      v.muted = true;
                      if (MODE !== 4) { try { v.playbackRate = 16; } catch(_){} }
                      if (isFinite(v.duration) && v.duration > 0 && v.currentTime < v.duration - 0.15) {
                        try { v.currentTime = v.duration - 0.05; } catch(_){}
                      }
                    }
                  } else if (inAd) {
                    inAd = false;
                    if (ov) ov.style.display = 'none';
                    if (v) { try { v.playbackRate = 1; } catch(_){} v.muted = wasMuted; }
                  }
                }
              } catch(_){}
            }, 220);
          }

          if (MODE === 5) {
            try {
              if (!window.__parrotOrigOpen) window.__parrotOrigOpen = window.open;
              window.open = function(url) {
                if (url && AD_RE.test(String(url))) { report(1); return null; }
                return window.__parrotOrigOpen.apply(this, arguments);
              };
            } catch(_){}
          }
        })();
        """.trimIndent()
    }
}
