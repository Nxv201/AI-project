package com.nxv.fundmate.feature.savings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.SavingsRepository
import com.nxv.fundmate.core.model.SavingsGoal
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SavingsUiState(
    val isLoading: Boolean = true,
    val goals: List<SavingsGoal> = emptyList(),
    /** The "new goal" dialog. */
    val creating: Boolean = false,
    val newName: String = "",
    /** Digits only. */
    val newTargetText: String = "",
    val showCreateErrors: Boolean = false,
    /** The goal whose dialog (add, take out, delete) is open. */
    val selected: SavingsGoal? = null,
    /** Digits only. */
    val amountText: String = "",
    val showAmountError: Boolean = false,
    val confirmDelete: Boolean = false
) {
    val nameError: Boolean get() = showCreateErrors && newName.isBlank()
    val targetError: Boolean get() = showCreateErrors && (newTargetText.toLongOrNull() ?: 0L) <= 0
}

/** Savings tab. Both dialogs and their drafts live in [SavedStateHandle]. */
@HiltViewModel
@Suppress("TooManyFunctions") // One handler per dialog action.
class SavingsViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: SavingsRepository
) : ViewModel() {

    private val createDraft = combine(
        savedStateHandle.getStateFlow(KEY_CREATING, false),
        savedStateHandle.getStateFlow(KEY_NAME, ""),
        savedStateHandle.getStateFlow(KEY_TARGET, ""),
        savedStateHandle.getStateFlow(KEY_CREATE_ERROR, false)
    ) { creating, name, target, error ->
        SavingsUiState(creating = creating, newName = name, newTargetText = target, showCreateErrors = error)
    }

    private val goalDraft = combine(
        savedStateHandle.getStateFlow<String?>(KEY_SELECTED, null),
        savedStateHandle.getStateFlow(KEY_AMOUNT, ""),
        savedStateHandle.getStateFlow(KEY_AMOUNT_ERROR, false),
        savedStateHandle.getStateFlow(KEY_DELETE, false)
    ) { selected, amount, error, delete -> GoalDraft(selected, amount, error, delete) }

    val uiState: StateFlow<SavingsUiState> = combine(repository.observeGoals(), createDraft, goalDraft) {
            goals,
            create,
            goal
        ->
        create.copy(
            isLoading = false,
            goals = goals,
            selected = goals.find { it.id == goal.selectedId },
            amountText = goal.amountText,
            showAmountError = goal.showError,
            confirmDelete = goal.confirmDelete
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SavingsUiState())

    fun onCreateClick() {
        savedStateHandle[KEY_CREATING] = true
    }

    fun onNameChange(name: String) {
        savedStateHandle[KEY_NAME] = name.take(SavingsGoal.MAX_NAME_LENGTH)
    }

    fun onTargetChange(text: String) {
        savedStateHandle[KEY_TARGET] = digits(text)
    }

    /** A blank name or an empty/zero target shows errors and saves nothing. */
    fun onCreate() {
        val state = uiState.value
        val target = state.newTargetText.toLongOrNull() ?: 0L
        if (state.newName.isBlank() || target <= 0) {
            savedStateHandle[KEY_CREATE_ERROR] = true
            return
        }
        viewModelScope.launch {
            repository.addGoal(state.newName, target)
            onDismiss()
        }
    }

    fun onSelect(goal: SavingsGoal) {
        savedStateHandle[KEY_SELECTED] = goal.id
        savedStateHandle[KEY_AMOUNT] = ""
        savedStateHandle[KEY_AMOUNT_ERROR] = false
        savedStateHandle[KEY_DELETE] = false
    }

    fun onAmountChange(text: String) {
        savedStateHandle[KEY_AMOUNT] = digits(text)
        savedStateHandle[KEY_AMOUNT_ERROR] = false
    }

    fun onDeposit() = moveMoney(withdraw = false)

    /** Taking out more than is saved shows an error. */
    fun onWithdraw() = moveMoney(withdraw = true)

    fun onDeleteRequest() {
        savedStateHandle[KEY_DELETE] = true
    }

    fun onDeleteConfirm() {
        val goal = uiState.value.selected ?: return
        viewModelScope.launch {
            repository.deleteGoal(goal.id)
            onDismiss()
        }
    }

    /** Closes whichever dialog is open and clears its draft. */
    fun onDismiss() {
        listOf(KEY_CREATING, KEY_CREATE_ERROR, KEY_AMOUNT_ERROR, KEY_DELETE).forEach { savedStateHandle[it] = false }
        listOf(KEY_NAME, KEY_TARGET, KEY_AMOUNT).forEach { savedStateHandle[it] = "" }
        savedStateHandle[KEY_SELECTED] = null
    }

    private fun moveMoney(withdraw: Boolean) {
        val goal = uiState.value.selected ?: return
        val amount = uiState.value.amountText.toLongOrNull() ?: 0L
        if (amount <= 0 || (withdraw && amount > goal.saved)) {
            savedStateHandle[KEY_AMOUNT_ERROR] = true
            return
        }
        viewModelScope.launch {
            if (withdraw) repository.withdraw(goal.id, amount) else repository.deposit(goal.id, amount)
            onDismiss()
        }
    }

    private fun digits(text: String) = text.filter(Char::isDigit).trimStart('0').take(MAX_AMOUNT_DIGITS)

    private data class GoalDraft(
        val selectedId: String?,
        val amountText: String,
        val showError: Boolean,
        val confirmDelete: Boolean
    )

    private companion object {
        const val MAX_AMOUNT_DIGITS = 12
        const val KEY_CREATING = "creating"
        const val KEY_NAME = "name"
        const val KEY_TARGET = "target"
        const val KEY_CREATE_ERROR = "createError"
        const val KEY_SELECTED = "selected"
        const val KEY_AMOUNT = "amount"
        const val KEY_AMOUNT_ERROR = "amountError"
        const val KEY_DELETE = "delete"
    }
}
