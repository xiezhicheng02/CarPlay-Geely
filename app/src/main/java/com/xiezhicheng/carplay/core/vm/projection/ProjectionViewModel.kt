package com.xiezhicheng.carplay.core.vm.projection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.xiezhicheng.carplay.core.data.system.CarPlayRunStatus
import com.xiezhicheng.carplay.core.view.projection.ProjectionUiState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** 投屏页 ViewModel：把协议运行状态与主屏起流状态合成 [ProjectionUiState]。 */
class ProjectionViewModel(
    runStatus: Flow<CarPlayRunStatus>,
    screenActive: Flow<Boolean>,
) : ViewModel() {

    val uiState: StateFlow<ProjectionUiState> = combine(runStatus, screenActive) { status, active ->
        ProjectionUiState(runStatus = status, screenActive = active)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProjectionUiState(),
    )
}

class ProjectionViewModelFactory(
    private val runStatus: Flow<CarPlayRunStatus>,
    private val screenActive: Flow<Boolean>,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(ProjectionViewModel::class.java)) {
            "Unknown ViewModel class: ${modelClass.name}"
        }
        return ProjectionViewModel(runStatus = runStatus, screenActive = screenActive) as T
    }
}
