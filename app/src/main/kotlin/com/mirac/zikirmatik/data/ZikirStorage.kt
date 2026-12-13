package com.mirac.zikirmatik.data

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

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
        prefs.edit { putString(KEY_STATE_JSON, json) }
    }

    companion object {
        private const val PREFS_NAME = "zikirmatik_prefs"
        private const val KEY_STATE_JSON = "zikir_app_state_v1"
    }
}

object ZikirJsonSerializer {
    private const val MAX_JSON_CHARS = 2_000_000

    fun serialize(state: ZikirAppState): String {
        val root = JSONObject()
        root.put("activeId", state.activeId)
        root.put("vibrationEnabled", state.vibrationEnabled)
        root.put("darkMode", state.darkMode)

        val arr = JSONArray()
        for (item in state.items.take(ZikirAppState.MAX_ITEMS)) {
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("title", item.title)
            obj.put("count", item.count.coerceIn(0, ZikirAppState.MAX_COUNT))
            obj.put("target", item.target.coerceIn(0, ZikirAppState.MAX_TARGET))
            obj.put("updatedAt", item.updatedAt)
            arr.put(obj)
        }
        root.put("items", arr)
        return root.toString()
    }

    fun deserialize(raw: String): ZikirAppState {
        if (raw.length > MAX_JSON_CHARS) {
            return ZikirAppState()
        }
        val root = JSONObject(raw)
        val arr = root.optJSONArray("items")
        val items = mutableListOf<ZikirItem>()
        val seenIds = HashSet<String>()
        if (arr != null) {
            val limit = minOf(arr.length(), ZikirAppState.MAX_ITEMS)
            for (i in 0 until limit) {
                val obj = arr.optJSONObject(i) ?: continue
                val rawId = obj.optString("id", "").trim()
                val id = if (rawId.isNotEmpty() && seenIds.add(rawId)) {
                    rawId
                } else {
                    UUID.randomUUID().toString().also { seenIds.add(it) }
                }
                val title = ZikirTextSanitizer.sanitizeTitle(obj.optString("title", ""))
                val count = obj.optLong("count", 0L)
                    .coerceIn(0L, ZikirAppState.MAX_COUNT.toLong())
                    .toInt()
                val target = obj.optLong("target", 33L)
                    .coerceIn(0L, ZikirAppState.MAX_TARGET.toLong())
                    .toInt()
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
