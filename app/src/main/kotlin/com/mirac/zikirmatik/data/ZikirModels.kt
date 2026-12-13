package com.mirac.zikirmatik.data

import java.util.UUID

data class ZikirItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val count: Int = 0,
    val target: Int = 33,
    val updatedAt: Long = System.currentTimeMillis()
)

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

    val totalCount: Int
        get() = items.sumOf { it.count }

    companion object {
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
