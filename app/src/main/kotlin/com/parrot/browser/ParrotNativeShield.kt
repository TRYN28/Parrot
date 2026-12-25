package com.parrot.browser

/**
 * 100% Native 5-Mode Backup Ad Blocker for Parrot Android (zero bundled extension).
 * Mode 1: Escudo Híbrido (Red + Salto x16)
 * Mode 2: Interceptor Innertube JSON
 * Mode 3: Cirujano DOM y Cosmético
 * Mode 4: Reproductor Fantasma
 * Mode 5: Fortaleza Total (Todos + Anti-Popups)
 */
object ParrotNativeShield {

    private val AD_HOST_REGEX = Regex(
        "(doubleclick\\.net|googlesyndication\\.com|googleadservices\\.com|adservice\\.google|pagead2\\.googlesyndication|youtube\\.com/pagead|youtube\\.com/api/stats/ads|youtube\\.com/ptracking|taboola\\.com|outbrain\\.com|criteo\\.com|adnxs\\.com|amazon-adsystem\\.com|pubmatic\\.com|rubiconproject\\.com|popads\\.net|propellerads\\.com|adsterra|exoclick|trafficjunky|mgid\\.com|revcontent\\.com|openx\\.net|zedo\\.com|scorecardresearch\\.com)",
        RegexOption.IGNORE_CASE
    )

    fun isAdUrl(url: String): Boolean = AD_HOST_REGEX.containsMatchIn(url)

    fun buildShieldJs(enabled: Boolean, mode: Int): String {
        if (!enabled) return ""
        val activeMode = mode.coerceIn(1, 5)
        return """
        (function(){
          if (window.__parrotNativeShieldMode === $activeMode) return;
          window.__parrotNativeShieldMode = $activeMode;
          var MODE = $activeMode;
          var batch = 0;
          function report(n){ batch += (n || 1); }
          if (!window.__parrotShieldReporter) {
            window.__parrotShieldReporter = setInterval(function(){
              if (batch > 0) {
                var s = batch; batch = 0;
                try { if (window.ParrotStoreBridge && window.ParrotStoreBridge.onAdBlocked) window.ParrotStoreBridge.onAdBlocked(s); } catch(_){}
              }
            }, 2000);
          }

          var AD_RE = /(doubleclick\.net|googlesyndication\.com|googleadservices\.com|adservice\.google|pagead2\.googlesyndication|youtube\.com\/pagead|youtube\.com\/api\/stats\/ads|youtube\.com\/ptracking|taboola\.com|outbrain\.com|criteo\.com|adnxs\.com|amazon-adsystem\.com|pubmatic\.com|rubiconproject\.com|popads\.net|propellerads\.com|adsterra|exoclick|mgid\.com|revcontent\.com)/i;

          // MODO 1, 2 y 5: Interceptor Fetch (Red y/o JSON Innertube)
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
                  if ((MODE === 2 || MODE === 5) && u && (u.indexOf('/youtubei/v1/player') >= 0 || u.indexOf('/youtubei/v1/next') >= 0)) {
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

          // MODO 2 y 5: Limpiar ytInitialPlayerResponse
          if (MODE === 2 || MODE === 5) {
            setInterval(function(){
              if (window.__parrotNativeShieldMode !== MODE) return;
              try {
                var o = window.ytInitialPlayerResponse;
                if (o && typeof o === 'object') {
                  if (Array.isArray(o.adPlacements) && o.adPlacements.length) { report(o.adPlacements.length); o.adPlacements = []; }
                  if (Array.isArray(o.playerAds) && o.playerAds.length) { report(o.playerAds.length); o.playerAds = []; }
                  if (Array.isArray(o.adSlots) && o.adSlots.length) { report(o.adSlots.length); o.adSlots = []; }
                }
              } catch(_){}
            }, 900);
          }

          // MODO 3 y 5: Cirujano DOM y Cosmético + Anti-Adblock Modal
          if (MODE === 3 || MODE === 5) {
            var addCss = function() {
              if (document.getElementById('__parrot_shield_css')) return;
              var st = document.createElement('style');
              st.id = '__parrot_shield_css';
              st.textContent = 'ytm-promoted-sparkles-web-renderer,ytm-ad-slot-renderer,ytd-ad-slot-renderer,ytd-in-feed-ad-layout-renderer,ytd-display-ad-renderer,.ad-showing .ytp-ad-module,.ytp-ad-overlay-container,ins.adsbygoogle,[id^="google_ads_iframe"],[data-ad-slot]{display:none !important;visibility:hidden !important;height:0 !important;pointer-events:none !important;}';
              (document.head || document.documentElement).appendChild(st);
            };
            addCss();
            setInterval(function(){
              if (window.__parrotNativeShieldMode !== MODE) return;
              try {
                var els = document.querySelectorAll('ytm-ad-slot-renderer,ytd-ad-slot-renderer,ytm-promoted-sparkles-web-renderer,ins.adsbygoogle');
                els.forEach(function(el){
                  if (!el.dataset.__pBlk) { el.dataset.__pBlk = '1'; report(1); }
                  el.style.setProperty('display', 'none', 'important');
                });
                var modal = document.querySelector('ytd-enforcement-message-view-model, tp-yt-paper-dialog ytd-enforcement-message-view-model');
                if (modal) {
                  var dlg = modal.closest('tp-yt-paper-dialog') || modal;
                  dlg.remove();
                  report(1);
                }
              } catch(_){}
            }, 1000);
          }

          // UNIVERSAL (TODOS LOS 5 MODOS): Clic inmediato en "Saltar anuncio" (incluye anuncios de reloj circular)
          (function(){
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
            var lastSkipAt = 0;
            setInterval(function(){
              if (window.__parrotNativeShieldMode !== MODE) return;
              try {
                if (location.hostname.toLowerCase().indexOf('youtube.com') < 0) return;
                var now = Date.now();
                if (now - lastSkipAt < 250) return;
                var found = document.querySelector(SKIP_SEL);
                if (!found) {
                  var root = document.querySelector('#movie_player, .html5-video-player, #player-container-id, ytm-player') || document.body;
                  if (root) {
                    var btns = root.querySelectorAll('button, [role="button"]');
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
                }
                if (found && fireRealClick(found)) {
                  lastSkipAt = now;
                  report(1);
                }
              } catch(_){}
            }, 150);
          })();

          // MODO 1, 4 y 5: Salto de anuncios YouTube (Modo 1/5 con pantalla oscura x16; Modo 4 fantasma directo)
          if (MODE === 1 || MODE === 4 || MODE === 5) {
            var inAd = false, wasMuted = false, ov = null;
            setInterval(function(){
              if (window.__parrotNativeShieldMode !== MODE) return;
              try {
                if (location.hostname.toLowerCase().indexOf('youtube.com') < 0) return;
                var player = document.querySelector('#movie_player, .html5-video-player, #player-container-id');
                if (!player) return;
                var isAd = player.classList.contains('ad-showing') || player.classList.contains('ad-interrupting') || !!document.querySelector('.ytp-ad-player-overlay, .ytp-ad-skip-button, .ytp-skip-ad-button');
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
                  var sk = document.querySelector('.ytp-skip-ad-button, .ytp-ad-skip-button, .ytp-ad-skip-button-modern, button[id^="skip-button"]');
                  if (sk) sk.click();
                } else if (inAd) {
                  inAd = false;
                  if (ov) ov.style.display = 'none';
                  if (v) { try { v.playbackRate = 1; } catch(_){} v.muted = wasMuted; }
                }
              } catch(_){}
            }, 160);
          }

          // MODO 5: Bloqueo estricto de ventanas emergentes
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
