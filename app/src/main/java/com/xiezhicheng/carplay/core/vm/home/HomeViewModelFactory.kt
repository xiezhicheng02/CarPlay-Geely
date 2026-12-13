package com.xiezhicheng.carplay.core.vm.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.xiezhicheng.carplay.core.data.store.SettingsRepository
import com.xiezhicheng.carplay.core.model.CarSystemInfo
import com.xiezhicheng.carplay.core.view.home.HomeActions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

class HomeViewModelFactory(
    private val carSystemFlow: Flow<CarSystemInfo>,
    private val settingsRepository: SettingsRepository,
    private val actions: HomeActions,
    private val mediaAccessFlow: StateFlow<Boolean>,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(HomeViewModel::class.java)) {
            "Unknown ViewModel class: ${modelClass.name}"
        }
        return HomeViewModel(
            carSystemFlow = carSystemFlow,
            settingsRepository = settingsRepository,
            actions = actions,
            mediaAccessFlow = mediaAccessFlow,
        ) as T
    }
}
