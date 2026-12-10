package com.parrot.browser

import android.content.Context
import android.webkit.JavascriptInterface
import org.json.JSONArray
import org.json.JSONObject

class ParrotExtBridge(
    private val context: Context,
    private val viewModel: BrowserViewModel
) {
    private fun prefsFor(extId: String, area: String) =
        context.getSharedPreferences("parrot_ext_${extId}_$area", Context.MODE_PRIVATE)

    @JavascriptInterface
    fun storageGet(extId: String, area: String, keysJson: String): String {
        val prefs = prefsFor(extId, area)
        val result = JSONObject()

        if (keysJson == "null" || keysJson.isBlank()) {
            prefs.all.forEach { (k, v) ->
                if (v is String) {
                    result.put(k, parseStoredValue(v))
                }
            }
            return result.toString()
        }

        val trimmed = keysJson.trim()
        when {
            trimmed.startsWith("[") -> {
                val arr = JSONArray(trimmed)
                for (i in 0 until arr.length()) {
                    val k = arr.optString(i)
                    val raw = prefs.getString(k, null)
                    if (raw != null) result.put(k, parseStoredValue(raw))
                }
            }
            trimmed.startsWith("{") -> {
                val defaults = JSONObject(trimmed)
                defaults.keys().forEach { k ->
                    val raw = prefs.getString(k, null)
                    if (raw != null) {
                        result.put(k, parseStoredValue(raw))
                    } else {
                        result.put(k, defaults.get(k))
                    }
                }
            }
            trimmed.startsWith("\"") -> {
                val k = trimmed.trim('"')
                val raw = prefs.getString(k, null)
                if (raw != null) result.put(k, parseStoredValue(raw))
            }
        }
        return result.toString()
    }

    @JavascriptInterface
    fun storageSet(extId: String, area: String, itemsJson: String) {
        val prefs = prefsFor(extId, area)
        val editor = prefs.edit()
        val obj = JSONObject(itemsJson)
        obj.keys().forEach { k ->
            editor.putString(k, JSONObject.wrap(obj.get(k)).toString())
        }
        editor.apply()
    }

    @JavascriptInterface
    fun storageRemove(extId: String, area: String, keysJson: String) {
        val prefs = prefsFor(extId, area)
        val editor = prefs.edit()
        val arr = JSONArray(keysJson)
        for (i in 0 until arr.length()) {
            editor.remove(arr.optString(i))
        }
        editor.apply()
    }

    @JavascriptInterface
    fun queryActiveTab(): String {
        val tab = viewModel.uiState.value.activeTab
        val arr = JSONArray()
        arr.put(
            JSONObject().apply {
                put("id", 1)
                put("active", true)
                put("url", tab.url)
                put("title", tab.title)
            }
        )
        return arr.toString()
    }

    @JavascriptInterface
    fun sendTabMessage(msgJson: String) {
        val tabId = viewModel.uiState.value.activeTabId
        val wv = viewModel.webViews[tabId] ?: return
        wv.post {
            wv.evaluateJavascript(
                "(function(){window.dispatchEvent(new CustomEvent('parrot-ext-msg',{detail:$msgJson}));})();",
                null
            )
        }
    }

    @JavascriptInterface
    fun sendRuntimeMessage(extId: String, msgJson: String): String {
        val msg = runCatching { JSONObject(msgJson) }.getOrNull() ?: return "{}"
        val type = msg.optString("type")
        val prefs = prefsFor(extId, "local")

        return when (type) {
            "getSettings", "ADDOCK_GET_SETTINGS" -> {
                val all = JSONObject()
                prefs.all.forEach { (k, v) ->
                    if (v is String) all.put(k, parseStoredValue(v))
                }
                JSONObject().put("ok", true).put("settings", all).toString()
            }
            "recordAdStat", "ADDOCK_RECORD_STAT" -> {
                val delta = msg.optInt("count", 1)
                val sec = msg.optInt("seconds", 5)
                val curAds = parseIntPref(prefs.getString("totalAdsHandled", "0"))
                val curSec = parseIntPref(prefs.getString("totalSecondsSaved", "0"))
                prefs.edit()
                    .putString("totalAdsHandled", (curAds + delta).toString())
                    .putString("totalSecondsSaved", (curSec + sec).toString())
                    .apply()
                JSONObject().put("ok", true).toString()
            }
            else -> JSONObject().put("ok", true).toString()
        }
    }

    @JavascriptInterface
    fun openTab(url: String) {
        viewModel.newTab(url)
    }

    private fun parseIntPref(raw: String?): Int =
        raw?.trim()?.toIntOrNull() ?: 0

    private fun parseStoredValue(raw: String): Any {
        return when {
            raw == "true" -> true
            raw == "false" -> false
            raw == "null" -> JSONObject.NULL
            raw.startsWith("{") -> runCatching { JSONObject(raw) }.getOrDefault(raw)
            raw.startsWith("[") -> runCatching { JSONArray(raw) }.getOrDefault(raw)
            raw.toLongOrNull() != null -> raw.toLong()
            raw.toDoubleOrNull() != null -> raw.toDouble()
            raw.startsWith("\"") && raw.endsWith("\"") && raw.length >= 2 ->
                raw.substring(1, raw.length - 1)
            else -> raw
        }
    }
}
