package com.mirac.zikirmatik.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.mirac.zikirmatik.data.ZikirAppState
import com.mirac.zikirmatik.data.ZikirItem
import com.mirac.zikirmatik.data.ZikirRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class ZikirViewModel(
    private val repository: ZikirRepository
) : ViewModel() {

    private val _state = MutableStateFlow(repository.loadState())
    val state: StateFlow<ZikirAppState> = _state.asStateFlow()

    private fun updateAndPersist(transform: (ZikirAppState) -> ZikirAppState) {
        val next = transform(_state.value)
        _state.value = next
        repository.saveState(next)
    }

    fun updateActiveZikirTitle(newTitle: String) {
        updateAndPersist { current ->
            val active = current.activeItem
            val updatedItems = current.items.map { item ->
                if (item.id == active.id) {
                    item.copy(title = newTitle, updatedAt = System.currentTimeMillis())
                } else {
                    item
                }
            }
            current.copy(items = updatedItems)
        }
    }

    /**
     * Increments the active zikir counter by [step].
     * Returns true if a positive target milestone (e.g. 33, 66, 99) was reached on this tap.
     */
    fun increment(step: Int = 1): Boolean {
        if (step <= 0) return false
        var hitTarget = false
        updateAndPersist { current ->
            val active = current.activeItem
            val nextCount = (active.count + step).coerceAtLeast(0)
            hitTarget = active.target > 0 && nextCount > 0 && (nextCount % active.target == 0)
            val updatedItems = current.items.map { item ->
                if (item.id == active.id) {
                    item.copy(count = nextCount, updatedAt = System.currentTimeMillis())
                } else {
                    item
                }
            }
            current.copy(items = updatedItems)
        }
        return hitTarget
    }

    /**
     * Decrements the active zikir counter by [step], stopping at 0.
     * Returns true if the count actually decreased.
     */
    fun decrement(step: Int = 1): Boolean {
        if (step <= 0) return false
        var changed = false
        updateAndPersist { current ->
            val active = current.activeItem
            if (active.count <= 0) {
                current
            } else {
                changed = true
                val nextCount = (active.count - step).coerceAtLeast(0)
                val updatedItems = current.items.map { item ->
                    if (item.id == active.id) {
                        item.copy(count = nextCount, updatedAt = System.currentTimeMillis())
                    } else {
                        item
                    }
                }
                current.copy(items = updatedItems)
            }
        }
        return changed
    }

    fun setExactCount(newCount: Int) {
        val safeCount = newCount.coerceAtLeast(0)
        updateAndPersist { current ->
            val active = current.activeItem
            val updatedItems = current.items.map { item ->
                if (item.id == active.id) {
                    item.copy(count = safeCount, updatedAt = System.currentTimeMillis())
                } else {
                    item
                }
            }
            current.copy(items = updatedItems)
        }
    }

    fun resetActiveCount() {
        setExactCount(0)
    }

    fun setTarget(newTarget: Int) {
        val safeTarget = newTarget.coerceAtLeast(0)
        updateAndPersist { current ->
            val active = current.activeItem
            val updatedItems = current.items.map { item ->
                if (item.id == active.id) {
                    item.copy(target = safeTarget, updatedAt = System.currentTimeMillis())
                } else {
                    item
                }
            }
            current.copy(items = updatedItems)
        }
    }

    fun addNewZikir(title: String, target: Int = 33) {
        val cleanTitle = title.trim()
        val newItem = ZikirItem(
            id = UUID.randomUUID().toString(),
            title = cleanTitle,
            count = 0,
            target = target.coerceAtLeast(0),
            updatedAt = System.currentTimeMillis()
        )
        updateAndPersist { current ->
            current.copy(
                items = listOf(newItem) + current.items,
                activeId = newItem.id
            )
        }
    }

    fun selectZikir(id: String) {
        updateAndPersist { current ->
            if (current.items.any { it.id == id }) {
                current.copy(activeId = id)
            } else {
                current
            }
        }
    }

    fun deleteZikir(id: String) {
        updateAndPersist { current ->
            val remaining = current.items.filterNot { it.id == id }
            if (remaining.isEmpty()) {
                val fresh = ZikirItem(
                    id = UUID.randomUUID().toString(),
                    title = "",
                    count = 0,
                    target = 33
                )
                current.copy(items = listOf(fresh), activeId = fresh.id)
            } else {
                val nextActive = if (current.activeId == id) remaining.first().id else current.activeId
                current.copy(items = remaining, activeId = nextActive)
            }
        }
    }

    fun toggleVibration() {
        updateAndPersist { current ->
            current.copy(vibrationEnabled = !current.vibrationEnabled)
        }
    }

    fun toggleDarkMode() {
        updateAndPersist { current ->
            current.copy(darkMode = !current.darkMode)
        }
    }

    class Factory(private val repository: ZikirRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ZikirViewModel(repository) as T
        }
    }
}
