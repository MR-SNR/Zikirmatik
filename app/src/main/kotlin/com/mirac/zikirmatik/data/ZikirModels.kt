package com.mirac.zikirmatik.data

import java.util.UUID

data class ZikirItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val count: Int = 0,
    val target: Int = 33,
    val updatedAt: Long = System.currentTimeMillis()
)

object ZikirTextSanitizer {
    /**
     * Strips null bytes and unsafe ASCII control characters while preserving normal whitespace,
     * and truncates safely on Unicode code-point boundaries so UTF-16 surrogate pairs are never split.
     */
    fun sanitizeTitle(raw: String, maxCodePoints: Int = ZikirAppState.MAX_TITLE_CODE_POINTS): String {
        if (raw.isEmpty() || maxCodePoints <= 0) return ""
        val sb = StringBuilder(minOf(raw.length, maxCodePoints * 2))
        var i = 0
        var count = 0
        while (i < raw.length && count < maxCodePoints) {
            val ch = raw[i]
            if (Character.isHighSurrogate(ch) && i + 1 < raw.length && Character.isLowSurrogate(raw[i + 1])) {
                sb.append(ch)
                sb.append(raw[i + 1])
                i += 2
                count++
            } else {
                val isAllowed = ch == '\n' || ch == '\r' || ch == '\t' || (ch.code >= 0x20 && !Character.isSurrogate(ch))
                if (isAllowed) {
                    sb.append(ch)
                    count++
                }
                i += 1
            }
        }
        return sb.toString()
    }
}

data class ZikirAppState(
    val items: List<ZikirItem> = defaultZikirList(),
    val activeId: String = items.firstOrNull()?.id ?: "",
    val vibrationEnabled: Boolean = true,
    val darkMode: Boolean = true
) {
    val activeItem: ZikirItem
        get() = items.firstOrNull { it.id == activeId }
            ?: items.firstOrNull()
            ?: ZikirItem(id = "default", title = "Sübhanallah", count = 0, target = 33)

    val totalCount: Long
        get() = items.sumOf { it.count.toLong() }

    companion object {
        const val MAX_COUNT: Int = 99_999_999
        const val MAX_TARGET: Int = 9_999_999
        const val MAX_TITLE_CODE_POINTS: Int = 500
        const val MAX_ITEMS: Int = 200

        fun defaultZikirList(): List<ZikirItem> {
            val now = System.currentTimeMillis()
            return listOf(
                ZikirItem(id = "zikir_1", title = "Sübhanallah", count = 0, target = 33, updatedAt = now),
                ZikirItem(id = "zikir_2", title = "Elhamdülillah", count = 0, target = 33, updatedAt = now - 1),
                ZikirItem(id = "zikir_3", title = "Allahu Ekber", count = 0, target = 33, updatedAt = now - 2),
                ZikirItem(id = "zikir_4", title = "Lâ ilâhe illallah", count = 0, target = 99, updatedAt = now - 3),
                ZikirItem(id = "zikir_5", title = "Estağfirullah el-Azîm", count = 0, target = 100, updatedAt = now - 4),
                ZikirItem(
                    id = "zikir_6",
                    title = "Allahümme salli alâ seyyidinâ Muhammed",
                    count = 0,
                    target = 100,
                    updatedAt = now - 5
                )
            )
        }
    }
}
