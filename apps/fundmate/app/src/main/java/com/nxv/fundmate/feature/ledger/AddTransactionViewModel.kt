package com.nxv.fundmate.feature.ledger

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.LedgerRepository
import com.nxv.fundmate.core.data.TimeProvider
import com.nxv.fundmate.core.data.WalletRepository
import com.nxv.fundmate.core.domain.BudgetAlerts
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.CategoryIcon
import com.nxv.fundmate.core.model.NewTransaction
import com.nxv.fundmate.core.model.PaymentSuggestion
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.core.payment.BankApp
import com.nxv.fundmate.core.payment.BankLauncher
import com.nxv.fundmate.core.payment.PaymentQr
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Add or edit form for a personal entry. With [KEY_TRANSACTION_ID] in the [SavedStateHandle]
 * (set by the edit route) it loads that entry once, then works on a draft like the add form.
 * With [KEY_QR] the add form starts with what the scanned code asks to pay and what was picked the last time.
 * The draft lives in [SavedStateHandle] as primitives so it survives rotation and process death.
 */
@HiltViewModel
class AddTransactionViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: LedgerRepository,
    private val walletRepository: WalletRepository,
    private val budgetAlerts: BudgetAlerts,
    private val bankLauncher: BankLauncher,
    timeProvider: TimeProvider
) : ViewModel() {

    private val today = timeProvider.today()
    private val editingId: String? = savedStateHandle[KEY_TRANSACTION_ID]

    /** The day the add form starts on: the calendar day it was opened from (never after today), or today. */
    private val initialDate: LocalDate = savedStateHandle.get<String>(KEY_INITIAL_DATE)
        ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        ?.let { minOf(it, today) }
        ?: today

    private val qr: String? = savedStateHandle[KEY_QR]
    private val payee = qr?.let { PaymentQr.parse(it) } as? PaymentQr.Payable

    private val _uiState = MutableStateFlow(restore())
    val uiState: StateFlow<AddTransactionUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeCategories().collect { all -> _uiState.update { it.copy(allCategories = all) } }
        }
        viewModelScope.launch {
            walletRepository.observeBalances().collect { balances ->
                _uiState.update { state -> state.copy(allWallets = balances.map { it.wallet }) }
            }
        }
        if (editingId != null && savedStateHandle.get<Boolean>(KEY_LOADED) != true) {
            viewModelScope.launch { load(editingId) }
        } else if (_uiState.value.walletId == null) {
            viewModelScope.launch {
                val suggestion = payee?.let { repository.suggestionFor(it.payeeKey) } ?: PaymentSuggestion()
                val defaultWalletId = walletRepository.defaultWalletId()
                edit { it.startingWith(suggestion, defaultWalletId) }
            }
        }
    }

    fun onTypeChange(type: TransactionType) = edit {
        if (it.type == type) it else it.copy(type = type, categoryId = Category.defaultFor(type).id)
    }

    fun onAmountChange(text: String) = edit {
        val digits = text.filter(Char::isDigit).trimStart('0').take(MAX_AMOUNT_DIGITS)
        it.copy(amountText = digits, showAmountError = false)
    }

    fun onCategoryChange(category: Category) = edit {
        if (category.type == it.type) it.copy(categoryId = category.id) else it
    }

    /** Adds a category of the current type with [icon] and selects it. The screen checks the name first. */
    fun onAddCategory(name: String, icon: CategoryIcon? = null) {
        val type = _uiState.value.type
        viewModelScope.launch {
            val category = runCatching { repository.addCategory(type, name, icon) }.getOrNull() ?: return@launch
            edit { if (it.type == category.type) it.copy(categoryId = category.id) else it }
        }
    }

    /** Renames a category the user added and sets its icon. The screen checks the name first. */
    fun onUpdateCategory(category: Category, name: String, icon: CategoryIcon?) {
        if (category.customName == null) return
        viewModelScope.launch { runCatching { repository.updateCategory(category, name, icon) } }
    }

    /** Deletes a category the user added; its entries move to "Khác". A selected one falls back to "Khác" too. */
    fun onDeleteCategory(category: Category) {
        if (category.customName == null) return
        viewModelScope.launch {
            runCatching { repository.deleteCategory(category) }.getOrNull() ?: return@launch
            edit { if (it.categoryId == category.id) it.copy(categoryId = Category.otherFor(category.type).id) else it }
        }
    }

    fun onWalletChange(walletId: String) = edit { state ->
        if (state.wallets.any { it.id == walletId }) state.copy(walletId = walletId) else state
    }

    fun onNoteChange(note: String) = edit { it.copy(note = note.take(MAX_NOTE_LENGTH)) }

    fun onDateChange(date: LocalDate) = edit { it.copy(date = minOf(date, today)) }

    /** Saves the entry, then opens [bankApp], if any, to pay the scanned code. */
    fun onSave(bankApp: BankApp? = null) {
        val state = _uiState.value
        val walletId = state.walletId
        if (state.isBusy || walletId == null) return
        if (state.amount <= 0) {
            _uiState.update { it.copy(showAmountError = true) }
            return
        }
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val code = qr?.let { PaymentQr.withAmount(it, state.amount) }
            val input = NewTransaction(
                state.type,
                state.amount,
                state.category,
                state.note,
                state.date,
                walletId,
                payee?.payeeKey,
                awaitingQr = if (bankApp == null) null else code.orEmpty()
            )
            val save: suspend () -> Unit = {
                if (editingId == null) repository.add(input) else repository.update(editingId, input)
            }
            if (input.type == TransactionType.EXPENSE) budgetAlerts.watch(input.date, walletId, save) else save()
            // Only now: the entry must be there even if the person never comes back from the bank app.
            val opened = bankApp == null || bankLauncher.open(bankApp, code)
            _uiState.update { it.copy(isSaving = false, saved = true, notOpened = bankApp.takeUnless { opened }) }
        }
    }

    private suspend fun load(id: String) {
        val transaction: Transaction? = repository.getById(id)
        if (transaction == null || !transaction.isEditable) {
            // Nothing to edit (deleted meanwhile, or owned by a group): close the form.
            _uiState.update { it.copy(isLoading = false, saved = true) }
            return
        }
        savedStateHandle[KEY_LOADED] = true
        edit {
            it.copy(
                type = transaction.type,
                amountText = transaction.amount.toString(),
                categoryId = transaction.category.id,
                note = transaction.note,
                date = transaction.date,
                walletId = transaction.walletId,
                isLoading = false
            )
        }
    }

    private fun edit(transform: (AddTransactionUiState) -> AddTransactionUiState) {
        _uiState.update(transform)
        persist(_uiState.value)
    }

    private fun restore(): AddTransactionUiState {
        val type = savedStateHandle.get<String>(KEY_TYPE)?.let(TransactionType::valueOf) ?: TransactionType.EXPENSE
        return AddTransactionUiState(
            type = type,
            amountText = savedStateHandle[KEY_AMOUNT] ?: payee?.amount?.toString().orEmpty(),
            categoryId = savedStateHandle[KEY_CATEGORY] ?: Category.defaultFor(type).id,
            // The entry only keeps a key of who was paid, so the name goes in the note, where it can be edited.
            note = savedStateHandle[KEY_NOTE] ?: payee?.name.orEmpty(),
            walletId = savedStateHandle[KEY_WALLET],
            date = savedStateHandle.get<Long>(KEY_DATE)?.let(LocalDate::ofEpochDay) ?: initialDate,
            maxDate = today,
            payee = payee,
            isKnownPayee = savedStateHandle[KEY_KNOWN_PAYEE] ?: false,
            bankApps = if (payee != null) bankLauncher.installed() else emptyList(),
            isEditing = editingId != null,
            isLoading = editingId != null && savedStateHandle.get<Boolean>(KEY_LOADED) != true
        )
    }

    private fun persist(state: AddTransactionUiState) {
        savedStateHandle[KEY_TYPE] = state.type.name
        savedStateHandle[KEY_AMOUNT] = state.amountText
        savedStateHandle[KEY_CATEGORY] = state.categoryId
        savedStateHandle[KEY_NOTE] = state.note
        savedStateHandle[KEY_DATE] = state.date.toEpochDay()
        savedStateHandle[KEY_WALLET] = state.walletId
        savedStateHandle[KEY_KNOWN_PAYEE] = state.isKnownPayee
    }

    companion object {
        const val MAX_AMOUNT_DIGITS = 12
        const val MAX_NOTE_LENGTH = 200

        /** Route property of `EditTransactionRoute`. */
        const val KEY_TRANSACTION_ID = "transactionId"
        const val KEY_INITIAL_DATE = "initialDate"
        const val KEY_QR = "qr"
        private const val KEY_LOADED = "loaded"
        private const val KEY_TYPE = "type"
        private const val KEY_AMOUNT = "amount"
        private const val KEY_CATEGORY = "category"
        private const val KEY_NOTE = "note"
        private const val KEY_DATE = "date"
        private const val KEY_WALLET = "wallet"
        private const val KEY_KNOWN_PAYEE = "knownPayee"
    }
}
