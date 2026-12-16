package com.hyperbrowser.app.manager

import com.hyperbrowser.app.data.BrowserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

data class SitePermissionEntry(
    val origin: String,
    val camera: Boolean? = null,
    val microphone: Boolean? = null,
    val location: Boolean? = null
) {
    val hasAnyDecision: Boolean get() = camera != null || microphone != null || location != null
    val summary: String
        get() = buildList {
            camera?.let { add("Camera: ${if (it) "Allowed" else "Blocked"}") }
            microphone?.let { add("Microphone: ${if (it) "Allowed" else "Blocked"}") }
            location?.let { add("Location: ${if (it) "Allowed" else "Blocked"}") }
        }.joinToString(" • ")
}

/**
 * Stores per-website camera / microphone / location decisions in DataStore.
 */
class WebsitePermissionManager(private val preferences: BrowserPreferences) {
    companion object {
        const val CAMERA = "camera"
        const val MICROPHONE = "microphone"
        const val LOCATION = "location"
    }

    val entries: Flow<List<SitePermissionEntry>> = preferences.settings.map { parse(it.sitePermissionsJson) }

    private fun parse(json: String): List<SitePermissionEntry> {
        val result = mutableListOf<SitePermissionEntry>()
        try {
            val root = JSONObject(json)
            val keys = root.keys()
            while (keys.hasNext()) {
                val origin = keys.next()
                val obj = root.optJSONObject(origin) ?: continue
                val entry = SitePermissionEntry(
                    origin = origin,
                    camera = if (obj.has(CAMERA)) obj.optBoolean(CAMERA) else null,
                    microphone = if (obj.has(MICROPHONE)) obj.optBoolean(MICROPHONE) else null,
                    location = if (obj.has(LOCATION)) obj.optBoolean(LOCATION) else null
                )
                if (entry.hasAnyDecision) result.add(entry)
            }
        } catch (_: Exception) {
        }
        return result.sortedBy { it.origin }
    }

    suspend fun getDecision(origin: String, type: String): Boolean? {
        return try {
            val obj = JSONObject(preferences.current().sitePermissionsJson).optJSONObject(origin) ?: return null
            if (obj.has(type)) obj.optBoolean(type) else null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun setDecision(origin: String, type: String, allowed: Boolean) {
        try {
            val root = JSONObject(preferences.current().sitePermissionsJson)
            val obj = root.optJSONObject(origin) ?: JSONObject()
            obj.put(type, allowed)
            root.put(origin, obj)
            preferences.setSitePermissionsJson(root.toString())
        } catch (_: Exception) {
        }
    }

    suspend fun setDecisions(origin: String, decisions: Map<String, Boolean>) {
        try {
            val root = JSONObject(preferences.current().sitePermissionsJson)
            val obj = root.optJSONObject(origin) ?: JSONObject()
            decisions.forEach { (k, v) -> obj.put(k, v) }
            root.put(origin, obj)
            preferences.setSitePermissionsJson(root.toString())
        } catch (_: Exception) {
        }
    }

    suspend fun removeOrigin(origin: String) {
        try {
            val root = JSONObject(preferences.current().sitePermissionsJson)
            root.remove(origin)
            preferences.setSitePermissionsJson(root.toString())
        } catch (_: Exception) {
        }
    }

    suspend fun clearAll() {
        preferences.setSitePermissionsJson("{}")
    }
}
