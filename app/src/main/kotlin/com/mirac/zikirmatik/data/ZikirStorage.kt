package com.mirac.zikirmatik.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

interface ZikirRepository {
    fun loadState(): ZikirAppState
    fun saveState(state: ZikirAppState)
}

class SharedPrefsZikirRepository(context: Context) : ZikirRepository {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun loadState(): ZikirAppState {
        val raw = prefs.getString(KEY_STATE_JSON, null) ?: return ZikirAppState()
        return try {
            ZikirJsonSerializer.deserialize(raw)
        } catch (_: Exception) {
            ZikirAppState()
        }
    }

    override fun saveState(state: ZikirAppState) {
        val json = ZikirJsonSerializer.serialize(state)
        prefs.edit().putString(KEY_STATE_JSON, json).apply()
    }

    companion object {
        private const val PREFS_NAME = "zikirmatik_prefs"
        private const val KEY_STATE_JSON = "zikir_app_state_v1"
    }
}

object ZikirJsonSerializer {
    fun serialize(state: ZikirAppState): String {
        val root = JSONObject()
        root.put("activeId", state.activeId)
        root.put("vibrationEnabled", state.vibrationEnabled)
        root.put("darkMode", state.darkMode)

        val arr = JSONArray()
        for (item in state.items) {
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("title", item.title)
            obj.put("count", item.count)
            obj.put("target", item.target)
            obj.put("updatedAt", item.updatedAt)
            arr.put(obj)
        }
        root.put("items", arr)
        return root.toString()
    }

    fun deserialize(raw: String): ZikirAppState {
        val root = JSONObject(raw)
        val arr = root.optJSONArray("items")
        val items = mutableListOf<ZikirItem>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                val title = obj.optString("title", "")
                val count = obj.optInt("count", 0).coerceAtLeast(0)
                val target = obj.optInt("target", 33).coerceAtLeast(0)
                val updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                items.add(
                    ZikirItem(
                        id = id,
                        title = title,
                        count = count,
                        target = target,
                        updatedAt = updatedAt
                    )
                )
            }
        }
        val finalItems = if (items.isEmpty()) ZikirAppState.defaultZikirList() else items
        val savedActiveId = root.optString("activeId", "")
        val resolvedActiveId = if (finalItems.any { it.id == savedActiveId }) {
            savedActiveId
        } else {
            finalItems.first().id
        }

        return ZikirAppState(
            items = finalItems,
            activeId = resolvedActiveId,
            vibrationEnabled = root.optBoolean("vibrationEnabled", true),
            darkMode = root.optBoolean("darkMode", true)
        )
    }
}
