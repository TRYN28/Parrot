package com.parrot.browser

object RustCore {
    init {
        System.loadLibrary("parrot_core")
    }

    external fun resolveInput(rawInput: String, engine: String): String
    external fun shouldBlockUrl(url: String): Boolean
    external fun installExtension(baseDir: String, archiveBytes: ByteArray): String
    external fun listExtensions(baseDir: String): String
    external fun setExtensionEnabled(baseDir: String, extId: String, enabled: Boolean): Boolean
    external fun removeExtension(baseDir: String, extId: String): Boolean
    external fun getScriptsForUrl(baseDir: String, url: String, runAt: String): String
    external fun getExtensionPolyfill(extId: String): String
}
