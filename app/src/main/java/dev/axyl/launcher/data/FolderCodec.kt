package dev.axyl.launcher.data

import org.json.JSONArray
import org.json.JSONObject

/** Versionless JSON encoding for Home folders; sanitization happens after decoding. */
object FolderCodec {
    fun encode(folders: List<AppFolder>): String = toJsonArray(folders).toString()

    fun decode(raw: String?): List<AppFolder> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            fromJsonArray(JSONArray(raw))
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun toJsonArray(folders: List<AppFolder>): JSONArray = JSONArray().apply {
        folders.forEach { folder ->
            put(
                JSONObject()
                    .put("id", folder.id)
                    .put("name", folder.name)
                    .put("apps", JSONArray(folder.apps)),
            )
        }
    }

    fun fromJsonArray(array: JSONArray): List<AppFolder> = buildList {
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("id", "")
            if (id.isBlank()) continue
            val apps = obj.optJSONArray("apps")?.let { appArray ->
                buildList {
                    for (j in 0 until appArray.length()) {
                        val key = appArray.optString(j, "").trim()
                        if (key.isNotEmpty()) add(key)
                    }
                }
            }.orEmpty()
            add(AppFolder(id = id, name = obj.optString("name", ""), apps = apps))
        }
    }
}
