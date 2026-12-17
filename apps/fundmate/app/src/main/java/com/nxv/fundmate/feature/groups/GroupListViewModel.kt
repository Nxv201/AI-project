package com.nxv.fundmate.feature.groups

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.GroupRepository
import com.nxv.fundmate.core.model.GroupSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface GroupListUiState {
    data object Loading : GroupListUiState

    data class Success(val groups: List<GroupSummary>) : GroupListUiState
}

@HiltViewModel
class GroupListViewModel @Inject constructor(repository: GroupRepository) : ViewModel() {
    val uiState: StateFlow<GroupListUiState> = repository.observeGroups()
        .map(GroupListUiState::Success)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), GroupListUiState.Loading)
}

internal const val STOP_TIMEOUT_MS = 5_000L
