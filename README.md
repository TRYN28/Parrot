# Parrot Browser

Navegador Android con motor en **Rust** (`parrot_core`) e interfaz en Jetpack Compose.

## Características
- **Extensiones Chrome / Edge (CRX2, CRX3, ZIP)**: Desempaquetado e inyección de `content_scripts` (Manifest V2/V3) y polyfill `chrome.*` en Rust.
- **Buscadores**: Google predeterminado, intercambiable con Bing (Microsoft Rewards), DuckDuckGo, Brave y Startpage.
- **Microsoft Rewards y Cuentas Google/Microsoft**: Perfiles de User-Agent (Chrome Móvil, Edge Móvil, Chrome/Edge Escritorio), cookies de terceros y soporte de ventanas OAuth.
- **YouTube optimizado**: Aceleración por hardware, pantalla completa inmersiva y bloqueo de rastreadores en Rust.
