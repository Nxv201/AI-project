package com.nxv.fundmate.feature.ledger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.preferences.UiPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Whether the balance card hides its amounts (the "eye" button). Remembered across launches. */
@HiltViewModel
class BalanceVisibilityViewModel @Inject constructor(private val preferences: UiPreferences) : ViewModel() {
    val balanceHidden: StateFlow<Boolean> = preferences.balanceHidden
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    fun onToggle() {
        viewModelScope.launch { preferences.setBalanceHidden(!balanceHidden.value) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
