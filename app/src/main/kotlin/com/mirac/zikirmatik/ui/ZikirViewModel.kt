package com.mirac.zikirmatik.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.mirac.zikirmatik.data.ZikirAppState
import com.mirac.zikirmatik.data.ZikirRepository
import com.mirac.zikirmatik.data.ZikirStateManager
import kotlinx.coroutines.flow.StateFlow

class ZikirViewModel(
    private val stateManager: ZikirStateManager
) : ViewModel() {

    constructor(repository: ZikirRepository) : this(ZikirStateManager(repository))

    val state: StateFlow<ZikirAppState> = stateManager.state
    val isSidebarRunning: StateFlow<Boolean> = stateManager.isSidebarRunning

    fun updateActiveZikirTitle(newTitle: String) = stateManager.updateActiveZikirTitle(newTitle)

    fun increment(step: Int = 1): Boolean = stateManager.increment(step)

    fun decrement(step: Int = 1): Boolean = stateManager.decrement(step)

    fun setExactCount(newCount: Int) = stateManager.setExactCount(newCount)

    fun resetActiveCount() = stateManager.resetActiveCount()

    fun setTarget(newTarget: Int) = stateManager.setTarget(newTarget)

    fun addNewZikir(title: String, target: Int = 33) = stateManager.addNewZikir(title, target)

    fun selectZikir(id: String) = stateManager.selectZikir(id)

    fun deleteZikir(id: String) = stateManager.deleteZikir(id)

    fun toggleVibration() = stateManager.toggleVibration()

    fun toggleDarkMode() = stateManager.toggleDarkMode()

    class Factory(private val stateManager: ZikirStateManager) : ViewModelProvider.Factory {
        constructor(repository: ZikirRepository) : this(ZikirStateManager(repository))

        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ZikirViewModel(stateManager) as T
        }
    }
}
