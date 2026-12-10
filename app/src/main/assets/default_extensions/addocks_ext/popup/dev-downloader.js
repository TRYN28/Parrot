// AdDock Dev-Mode Only Downloader UI (Native Messaging - No .bat to run manually!)
(function () {
  'use strict';

  const NATIVE_HOST = 'com.addocks.bridge';

  async function getActiveTabUrl() {
    if (window.AdDockActiveTabUrl) return window.AdDockActiveTabUrl;
    try {
      const tabs = await chrome.tabs.query({ active: true, currentWindow: true });
      return tabs && tabs[0] && tabs[0].url ? tabs[0].url : '';
    } catch (_) {
      return '';
    }
  }

  async function initDevDownloader() {
    const mount = document.getElementById('devDownloaderMount');
    if (!mount) return;

    const url = await getActiveTabUrl();
    let isYouTubeVideo = false;
    try {
      const u = new URL(url);
      isYouTubeVideo =
        (u.hostname.includes('youtube.com') && (u.searchParams.has('v') || u.pathname.startsWith('/shorts/'))) ||
        u.hostname === 'youtu.be';
    } catch (_) {}

    if (!isYouTubeVideo) return;

    const card = document.createElement('div');
    card.className = 'dev-dl-card';
    card.innerHTML = `
      <div class="section-header">
        <span class="section-title">Descargar Video / Audio (Dev)</span>
        <span class="section-meta" id="devDlBridgeState">Cargando...</span>
      </div>
      <div class="dev-dl-row">
        <select class="dev-dl-select" id="devDlSelect" disabled>
          <option value="">Analizando calidades...</option>
        </select>
        <button class="flat-btn" id="devDlBtn" type="button" disabled>Descargar</button>
      </div>
      <select class="dev-dl-select" id="devDlUpscale" disabled>
        <option value="none">Escalado local: Sin escalado (Original)</option>
        <option value="ai_2x">Escalado local: Mejora 2x (Denoise + Nitidez CAS)</option>
        <option value="ai_1080">Escalado local: Escalar a 1080p HD (CAS)</option>
        <option value="ai_4k">Escalado local: Escalar a 4K 2160p (CAS)</option>
      </select>
      <span class="backup-status" id="devDlStatus"></span>
    `;
    mount.appendChild(card);

    const stateEl = document.getElementById('devDlBridgeState');
    const selectEl = document.getElementById('devDlSelect');
    const upscaleEl = document.getElementById('devDlUpscale');
    const btnEl = document.getElementById('devDlBtn');
    const statusEl = document.getElementById('devDlStatus');

    function syncUpscaleVisibility() {
      const val = selectEl.value || '';
      const isVideo = val.startsWith('video_');
      upscaleEl.disabled = !isVideo || selectEl.disabled;
      upscaleEl.style.display = isVideo ? 'block' : 'none';
    }

    try {
      const data = await chrome.runtime.sendNativeMessage(NATIVE_HOST, { action: 'formats', url });
      if (!data || !data.ok) throw new Error((data && data.error) || 'Error');

      stateEl.textContent = 'Listo';
      selectEl.innerHTML = '';

      const vGroup = document.createElement('optgroup');
      vGroup.label = 'Video (MP4)';
      (data.videoOptions || []).forEach((opt) => {
        const o = document.createElement('option');
        o.value = opt.id;
        o.textContent = opt.label;
        vGroup.appendChild(o);
      });

      const aGroup = document.createElement('optgroup');
      aGroup.label = 'Audio';
      (data.audioOptions || []).forEach((opt) => {
        const o = document.createElement('option');
        o.value = opt.id;
        o.textContent = opt.label;
        aGroup.appendChild(o);
      });

      selectEl.appendChild(vGroup);
      selectEl.appendChild(aGroup);
      selectEl.disabled = false;
      btnEl.disabled = false;
      syncUpscaleVisibility();
      selectEl.addEventListener('change', syncUpscaleVisibility);
    } catch (err) {
      stateEl.textContent = 'No disponible';
      selectEl.innerHTML = '<option value="">Recarga la extensión en Modo Desarrollador</option>';
      statusEl.textContent = err && err.message ? err.message : 'Error conectando host nativo';
    }

    btnEl.addEventListener('click', async () => {
      const optionId = selectEl.value;
      if (!optionId) return;
      const upscaleMode = optionId.startsWith('video_') ? upscaleEl.value : 'none';
      btnEl.disabled = true;
      upscaleEl.disabled = true;
      statusEl.textContent = upscaleMode !== 'none'
        ? 'Descargando y escalando localmente en Descargas\\AdDock...'
        : 'Descargando en Descargas\\AdDock...';
      try {
        const res = await chrome.runtime.sendNativeMessage(NATIVE_HOST, {
          action: 'download',
          url,
          optionId,
          upscaleMode
        });
        if (!res || !res.ok) throw new Error((res && res.error) || 'Fallo en descarga');
        statusEl.textContent = `Listo: ${res.file || 'guardado en Descargas\\AdDock'}`;
      } catch (err) {
        statusEl.textContent = `Error: ${err.message}`;
      } finally {
        btnEl.disabled = false;
        syncUpscaleVisibility();
      }
    });
  }

  initDevDownloader();
})();
