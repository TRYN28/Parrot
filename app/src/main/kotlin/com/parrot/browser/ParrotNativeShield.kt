package com.parrot.browser

/**
 * 100% Native 5-Engine Ad Blocker for Parrot Android (zero bundled extension).
 */
object ParrotNativeShield {

    private val AD_HOST_REGEX = Regex(
        "(doubleclick\\.net|googlesyndication\\.com|googleadservices\\.com|adservice\\.google|pagead2\\.googlesyndication|youtube\\.com/pagead|youtube\\.com/api/stats/ads|youtube\\.com/ptracking|taboola\\.com|outbrain\\.com|criteo\\.com|adnxs\\.com|amazon-adsystem\\.com|pubmatic\\.com|rubiconproject\\.com|popads\\.net|propellerads\\.com|adsterra|exoclick|trafficjunky|mgid\\.com|revcontent\\.com|openx\\.net|zedo\\.com|scorecardresearch\\.com)",
        RegexOption.IGNORE_CASE
    )

    fun isAdUrl(url: String): Boolean = AD_HOST_REGEX.containsMatchIn(url)

    fun buildShieldJs(
        enabled: Boolean,
        engNetwork: Boolean,
        engYtSkip: Boolean,
        engDom: Boolean,
        engPlayerStrip: Boolean,
        engPopups: Boolean
    ): String {
        if (!enabled || (!engNetwork && !engYtSkip && !engDom && !engPlayerStrip && !engPopups)) {
            return ""
        }
        return """
        (function(){
          if (window.__parrotNativeShieldLoaded) return;
          window.__parrotNativeShieldLoaded = true;
          var CFG = { net: $engNetwork, ytSkip: $engYtSkip, dom: $engDom, player: $engPlayerStrip, popups: $engPopups };
          var batch = 0;
          function report(n){ batch += (n || 1); }
          setInterval(function(){
            if (batch > 0) {
              var s = batch; batch = 0;
              try { if (window.ParrotStoreBridge && window.ParrotStoreBridge.onAdBlocked) window.ParrotStoreBridge.onAdBlocked(s); } catch(_){}
            }
          }, 2000);

          var AD_RE = /(doubleclick\.net|googlesyndication\.com|googleadservices\.com|adservice\.google|pagead2\.googlesyndication|youtube\.com\/pagead|youtube\.com\/api\/stats\/ads|youtube\.com\/ptracking|taboola\.com|outbrain\.com|criteo\.com|adnxs\.com|amazon-adsystem\.com|pubmatic\.com|rubiconproject\.com|popads\.net|propellerads\.com|adsterra|exoclick|mgid\.com|revcontent\.com)/i;

          if (CFG.net) {
            try {
              var origFetch = window.fetch;
              if (typeof origFetch === 'function') {
                window.fetch = function(input, init) {
                  var u = typeof input === 'string' ? input : (input && input.url ? input.url : '');
                  if (u && AD_RE.test(u)) {
                    report(1);
                    return Promise.resolve(new Response('', { status: 204 }));
                  }
                  var p = origFetch.apply(this, arguments);
                  if (CFG.player && u && (u.indexOf('/youtubei/v1/player') >= 0 || u.indexOf('/youtubei/v1/next') >= 0)) {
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

          if (CFG.player) {
            setInterval(function(){
              try {
                var o = window.ytInitialPlayerResponse;
                if (o && typeof o === 'object') {
                  if (Array.isArray(o.adPlacements) && o.adPlacements.length) { report(o.adPlacements.length); o.adPlacements = []; }
                  if (Array.isArray(o.playerAds) && o.playerAds.length) { report(o.playerAds.length); o.playerAds = []; }
                  if (Array.isArray(o.adSlots) && o.adSlots.length) { report(o.adSlots.length); o.adSlots = []; }
                }
              } catch(_){}
            }, 1000);
          }

          if (CFG.popups) {
            try {
              var origOpen = window.open;
              window.open = function(url) {
                if (url && AD_RE.test(String(url))) { report(1); return null; }
                return origOpen.apply(this, arguments);
              };
            } catch(_){}
          }

          if (CFG.dom) {
            var addCss = function() {
              if (document.getElementById('__parrot_shield_css')) return;
              var st = document.createElement('style');
              st.id = '__parrot_shield_css';
              st.textContent = 'ytm-promoted-sparkles-web-renderer,ytm-ad-slot-renderer,ytd-ad-slot-renderer,ytd-in-feed-ad-layout-renderer,ytd-display-ad-renderer,.ad-showing .ytp-ad-module,.ytp-ad-overlay-container,ins.adsbygoogle,[id^="google_ads_iframe"],[data-ad-slot]{display:none !important;visibility:hidden !important;height:0 !important;pointer-events:none !important;}';
              (document.head || document.documentElement).appendChild(st);
            };
            addCss();
            setInterval(function(){
              try {
                var els = document.querySelectorAll('ytm-ad-slot-renderer,ytd-ad-slot-renderer,ytm-promoted-sparkles-web-renderer,ins.adsbygoogle');
                els.forEach(function(el){
                  if (!el.dataset.__pBlk) { el.dataset.__pBlk = '1'; report(1); }
                  el.style.setProperty('display', 'none', 'important');
                });
              } catch(_){}
            }, 1200);
          }

          if (CFG.ytSkip) {
            var inAd = false, wasMuted = false, ov = null;
            setInterval(function(){
              try {
                if (location.hostname.toLowerCase().indexOf('youtube.com') < 0) return;
                var player = document.querySelector('#movie_player, .html5-video-player, #player-container-id');
                if (!player) return;
                var isAd = player.classList.contains('ad-showing') || player.classList.contains('ad-interrupting') || !!document.querySelector('.ytp-ad-player-overlay, .ytp-ad-skip-button, .ytp-skip-ad-button');
                var v = player.querySelector('video');
                if (isAd) {
                  if (!inAd) { inAd = true; wasMuted = v ? !!v.muted : false; report(1); }
                  if (!ov || !player.contains(ov)) {
                    ov = document.createElement('div');
                    ov.style.cssText = 'position:absolute;inset:0;z-index:99999;background:rgba(15,17,20,0.92);display:flex;flex-direction:column;align-items:center;justify-content:center;gap:6px;color:#F1F5F9;font-family:sans-serif;pointer-events:none;';
                    var t = document.createElement('div'); t.textContent = 'Parrot Shield · Saltando anuncio 16x'; t.style.cssText = 'font-size:14px;font-weight:700;';
                    ov.appendChild(t); player.appendChild(ov);
                  }
                  ov.style.display = 'flex';
                  if (v) {
                    v.muted = true;
                    try { v.playbackRate = 16; } catch(_){}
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
            }, 180);
          }
        })();
        """.trimIndent()
    }
}
