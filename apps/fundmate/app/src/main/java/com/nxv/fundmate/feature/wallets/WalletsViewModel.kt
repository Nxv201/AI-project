package com.nxv.fundmate.feature.wallets

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.WalletRepository
import com.nxv.fundmate.core.model.NewWallet
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.model.WalletBalance
import com.nxv.fundmate.core.model.WalletRuleException
import com.nxv.fundmate.core.model.WalletType
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The add/edit wallet dialog. [walletId] is null for a new wallet. */
data class WalletEditor(
    val walletId: String? = null,
    val name: String = "",
    val type: WalletType = WalletType.CASH,
    /** Digits only, without the sign. */
    val balanceDigits: String = "",
    /** True when the balance is below zero (an overdraft or money owed on the account). */
    val negative: Boolean = false,
    val excludeFromTotal: Boolean = false,
    val archived: Boolean = false,
    val showErrors: Boolean = false,
    val confirmDelete: Boolean = false,
    /** The rule that stopped the last save, archive or delete. */
    val error: WalletRuleException.Reason? = null
) {
    val isNew: Boolean get() = walletId == null
    val nameError: Boolean get() = showErrors && name.isBlank()
    val initialBalance: Long get() = (balanceDigits.toLongOrNull() ?: 0L).let { if (negative) -it else it }

    fun toInput() = NewWallet(name, type, initialBalance, excludeFromTotal)
}

data class WalletsUiState(
    val isLoading: Boolean = true,
    val active: List<WalletBalance> = emptyList(),
    val archived: List<WalletBalance> = emptyList(),
    val total: Long = 0,
    val editor: WalletEditor? = null
)

/** Wallets screen: the list with balances, and one dialog to add, edit, archive or delete a wallet. */
@HiltViewModel
@Suppress("TooManyFunctions") // One handler per dialog field and action.
class WalletsViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: WalletRepository
) : ViewModel() {

    private val editor = MutableStateFlow(restore())

    val uiState: StateFlow<WalletsUiState> = combine(repository.observeBalances(), editor) { balances, editor ->
        WalletsUiState(
            isLoading = false,
            active = balances.filterNot { it.wallet.archived },
            archived = balances.filter { it.wallet.archived },
            total = WalletBalance.total(balances),
            editor = editor
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, WalletsUiState())

    fun onAddClick() = set(WalletEditor())

    fun onSelect(wallet: Wallet) = set(
        WalletEditor(
            walletId = wallet.id,
            name = wallet.name,
            type = wallet.type,
            balanceDigits = if (wallet.initialBalance == 0L) "" else abs(wallet.initialBalance).toString(),
            negative = wallet.initialBalance < 0,
            excludeFromTotal = wallet.excludeFromTotal,
            archived = wallet.archived
        )
    )

    fun onNameChange(name: String) = change { it.copy(name = name.take(Wallet.MAX_NAME_LENGTH)) }

    fun onTypeChange(type: WalletType) = change { it.copy(type = type) }

    fun onBalanceChange(text: String) =
        change { it.copy(balanceDigits = text.filter(Char::isDigit).trimStart('0').take(MAX_AMOUNT_DIGITS)) }

    fun onNegativeChange(negative: Boolean) = change { it.copy(negative = negative) }

    fun onExcludeChange(exclude: Boolean) = change { it.copy(excludeFromTotal = exclude) }

    /** A blank name shows an error and saves nothing. */
    fun onSave() {
        val state = editor.value ?: return
        if (state.name.isBlank()) {
            set(state.copy(showErrors = true))
            return
        }
        act {
            val id = state.walletId
            if (id == null) repository.add(state.toInput()) else repository.update(id, state.toInput())
        }
    }

    fun onArchiveToggle() {
        val state = editor.value ?: return
        val id = state.walletId ?: return
        act { repository.setArchived(id, !state.archived) }
    }

    fun onDeleteRequest() = change { it.copy(confirmDelete = true) }

    fun onDeleteConfirm() {
        val id = editor.value?.walletId ?: return
        act { repository.delete(id) }
    }

    fun onDismiss() = set(null)

    /** Runs [block]; closes the dialog on success, shows the rule on [WalletRuleException]. */
    private fun act(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                onDismiss()
            } catch (e: WalletRuleException) {
                change { it.copy(error = e.reason, confirmDelete = false) }
            }
        }
    }

    private fun change(transform: (WalletEditor) -> WalletEditor) {
        val current = editor.value ?: return
        set(transform(current.copy(error = null)))
    }

    private fun set(value: WalletEditor?) {
        editor.update { value }
        persist(value)
    }

    private fun restore(): WalletEditor? {
        if (savedStateHandle.get<Boolean>(KEY_OPEN) != true) return null
        return WalletEditor(
            walletId = savedStateHandle[KEY_ID],
            name = savedStateHandle[KEY_NAME] ?: "",
            type = savedStateHandle.get<String>(KEY_TYPE)?.let(WalletType::valueOf) ?: WalletType.CASH,
            balanceDigits = savedStateHandle[KEY_BALANCE] ?: "",
            negative = savedStateHandle[KEY_NEGATIVE] ?: false,
            excludeFromTotal = savedStateHandle[KEY_EXCLUDE] ?: false,
            archived = savedStateHandle[KEY_ARCHIVED] ?: false,
            showErrors = savedStateHandle[KEY_ERRORS] ?: false
        )
    }

    private fun persist(value: WalletEditor?) {
        savedStateHandle[KEY_OPEN] = value != null
        savedStateHandle[KEY_ID] = value?.walletId
        savedStateHandle[KEY_NAME] = value?.name
        savedStateHandle[KEY_TYPE] = value?.type?.name
        savedStateHandle[KEY_BALANCE] = value?.balanceDigits
        savedStateHandle[KEY_NEGATIVE] = value?.negative
        savedStateHandle[KEY_EXCLUDE] = value?.excludeFromTotal
        savedStateHandle[KEY_ARCHIVED] = value?.archived
        savedStateHandle[KEY_ERRORS] = value?.showErrors
    }

    private companion object {
        const val MAX_AMOUNT_DIGITS = 12
        const val KEY_OPEN = "open"
        const val KEY_ID = "walletId"
        const val KEY_NAME = "name"
        const val KEY_TYPE = "type"
        const val KEY_BALANCE = "balance"
        const val KEY_NEGATIVE = "negative"
        const val KEY_EXCLUDE = "exclude"
        const val KEY_ARCHIVED = "archived"
        const val KEY_ERRORS = "errors"
    }
}
