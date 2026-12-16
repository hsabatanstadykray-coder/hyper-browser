package com.hyperbrowser.app.manager

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists the normal tab session so tabs can be restored after process death or on demand.
 */
class TabSessionStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("hyper_tab_session", Context.MODE_PRIVATE)

    fun save(tabs: List<TabSnapshot>, activeIndex: Int) {
        try {
            val array = JSONArray()
            tabs.forEach { snap ->
                array.put(JSONObject().put("url", snap.url).put("title", snap.title))
            }
            prefs.edit().putString("tabs", array.toString()).putInt("active", activeIndex).apply()
        } catch (_: Exception) {
        }
    }

    fun load(): List<TabSnapshot> {
        return try {
            val raw = prefs.getString("tabs", null) ?: return emptyList()
            val array = JSONArray(raw)
            val list = mutableListOf<TabSnapshot>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val url = obj.optString("url")
                if (url.isNotBlank()) list.add(TabSnapshot(url, obj.optString("title")))
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun loadActiveIndex(): Int = prefs.getInt("active", 0)

    fun loadActiveUrl(): String? {
        val list = load()
        if (list.isEmpty()) return null
        return list.getOrNull(loadActiveIndex())?.url ?: list.lastOrNull()?.url
    }

    fun clear() {
        prefs.edit().remove("tabs").remove("active").apply()
    }
}
