package com.nxv.fundmate.feature.wallets

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.TimeProvider
import com.nxv.fundmate.core.data.WalletRepository
import com.nxv.fundmate.core.model.CreditCardTerms
import com.nxv.fundmate.core.model.NewTransfer
import com.nxv.fundmate.core.model.NewWallet
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.model.WalletBalance
import com.nxv.fundmate.core.model.WalletRuleException
import com.nxv.fundmate.core.model.WalletType
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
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
    /** Digits only, without the sign. For a credit card: what is owed on it. */
    val balanceDigits: String = "",
    /**
     * True when the balance is below zero (an overdraft or money owed on the account).
     * For a credit card the sign is the other way round: true means the card is overpaid (holds money).
     */
    val negative: Boolean = false,
    val excludeFromTotal: Boolean = false,
    /** Credit card only: digits of the limit, and the statement and due days of the month as typed. */
    val limitDigits: String = "",
    val statementDayText: String = "",
    val dueDayText: String = "",
    val archived: Boolean = false,
    val showErrors: Boolean = false,
    val confirmDelete: Boolean = false,
    /** The rule that stopped the last save, archive or delete. */
    val error: WalletRuleException.Reason? = null
) {
    val isNew: Boolean get() = walletId == null
    val isCard: Boolean get() = type == WalletType.CREDIT_CARD
    val nameError: Boolean get() = showErrors && name.isBlank()
    val limitError: Boolean get() = showErrors && isCard && (limitDigits.toLongOrNull() ?: 0L) <= 0L
    val statementDayError: Boolean get() = showErrors && isCard && statementDayText.toDayOrNull() == null
    val dueDayError: Boolean get() = showErrors && isCard && dueDayText.toDayOrNull() == null
    val initialBalance: Long get() = signedBalance(balanceDigits, negative, isCard)

    /** The card terms as typed, or null when this is not a card or something is missing. */
    val creditCard: CreditCardTerms?
        get() {
            if (!isCard) return null
            val limit = limitDigits.toLongOrNull() ?: return null
            val statement = statementDayText.toDayOrNull() ?: return null
            val due = dueDayText.toDayOrNull() ?: return null
            return CreditCardTerms(limit, statement, due).takeIf { it.isValid }
        }

    val isValid: Boolean get() = name.isNotBlank() && (!isCard || creditCard != null)

    fun toInput() = NewWallet(name, type, initialBalance, excludeFromTotal, creditCard)
}

/** The sign switch for a stored wallet: below zero, or for a credit card above zero (overpaid). */
private fun isFlagged(wallet: Wallet): Boolean =
    if (wallet.type == WalletType.CREDIT_CARD) wallet.initialBalance > 0 else wallet.initialBalance < 0

private fun String.toDayOrNull(): Int? = toIntOrNull()?.takeIf { it in CreditCardTerms.DAYS }

/**
 * A balance typed as digits plus a sign switch. For a credit card the digits are what is owed,
 * so the balance is negative unless [flag] says the card is overpaid.
 */
private fun signedBalance(digits: String, flag: Boolean, isCard: Boolean): Long {
    val amount = digits.toLongOrNull() ?: 0L
    val negative = if (isCard) !flag else flag
    return if (negative) -amount else amount
}

/** The "Chuyển tiền" dialog. Wallet ids are null until picked. */
data class TransferDraft(
    val fromWalletId: String? = null,
    val toWalletId: String? = null,
    /** Digits only. */
    val amountDigits: String = "",
    val note: String = "",
    val date: LocalDate,
    val showErrors: Boolean = false
) {
    val amount: Long get() = amountDigits.toLongOrNull() ?: 0L
    val walletError: Boolean get() = showErrors && (fromWalletId == null || toWalletId == null)
    val amountError: Boolean get() = showErrors && amount <= 0
    val isValid: Boolean get() = fromWalletId != null && toWalletId != null && fromWalletId != toWalletId && amount > 0
}

/** "Điều chỉnh số dư": the balance the wallet really holds. */
data class AdjustDraft(
    val walletId: String,
    /** Digits only, without the sign. */
    val balanceDigits: String = "",
    val negative: Boolean = false
) {
    /** For a credit card the digits are what is really owed (see [WalletEditor.negative]). */
    fun actualBalance(isCard: Boolean): Long = signedBalance(balanceDigits, negative, isCard)
}

data class WalletsUiState(
    val isLoading: Boolean = true,
    val active: List<WalletBalance> = emptyList(),
    val archived: List<WalletBalance> = emptyList(),
    val total: Long = 0,
    val editor: WalletEditor? = null,
    val transfer: TransferDraft? = null,
    val adjust: AdjustDraft? = null,
    val today: LocalDate = LocalDate.MIN
) {
    /** The wallet being adjusted and what the app says it holds. */
    val adjusting: WalletBalance? get() = adjust?.let { draft -> active.find { it.wallet.id == draft.walletId } }
}

/** Wallets screen: the list with balances, and one dialog to add, edit, archive or delete a wallet. */
@HiltViewModel
@Suppress("TooManyFunctions") // One handler per dialog field and action.
class WalletsViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: WalletRepository,
    timeProvider: TimeProvider
) : ViewModel() {

    private val today = timeProvider.today()
    private val editor = MutableStateFlow(restore())
    private val transfer = MutableStateFlow(restoreTransfer())
    private val adjust = MutableStateFlow(restoreAdjust())

    val uiState: StateFlow<WalletsUiState> =
        combine(repository.observeBalances(), editor, transfer, adjust) { balances, editor, transfer, adjust ->
            WalletsUiState(
                isLoading = false,
                active = balances.filterNot { it.wallet.archived },
                archived = balances.filter { it.wallet.archived },
                total = WalletBalance.total(balances),
                editor = editor,
                transfer = transfer,
                adjust = adjust,
                today = today
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, WalletsUiState(today = today))

    fun onAddClick() = set(WalletEditor())

    fun onSelect(wallet: Wallet) = set(
        WalletEditor(
            walletId = wallet.id,
            name = wallet.name,
            type = wallet.type,
            balanceDigits = if (wallet.initialBalance == 0L) "" else abs(wallet.initialBalance).toString(),
            negative = isFlagged(wallet),
            excludeFromTotal = wallet.excludeFromTotal,
            archived = wallet.archived,
            limitDigits = wallet.creditCard?.creditLimit?.toString() ?: "",
            statementDayText = wallet.creditCard?.statementDay?.toString() ?: "",
            dueDayText = wallet.creditCard?.dueDay?.toString() ?: ""
        )
    )

    fun onNameChange(name: String) = change { it.copy(name = name.take(Wallet.MAX_NAME_LENGTH)) }

    /**
     * Switching an existing wallet to or from a credit card keeps its balance, so the sign switch flips
     * (it means "below zero" for other wallets and "overpaid" for a card). A new wallet keeps the switch off.
     */
    fun onTypeChange(type: WalletType) = change {
        val flips = !it.isNew && it.balanceDigits.isNotEmpty() &&
            (it.type == WalletType.CREDIT_CARD) != (type == WalletType.CREDIT_CARD)
        it.copy(type = type, negative = if (flips) !it.negative else it.negative)
    }

    fun onLimitChange(text: String) =
        change { it.copy(limitDigits = text.filter(Char::isDigit).trimStart('0').take(MAX_AMOUNT_DIGITS)) }

    fun onStatementDayChange(text: String) =
        change { it.copy(statementDayText = text.filter(Char::isDigit).take(DAY_DIGITS)) }

    fun onDueDayChange(text: String) = change { it.copy(dueDayText = text.filter(Char::isDigit).take(DAY_DIGITS)) }

    fun onBalanceChange(text: String) =
        change { it.copy(balanceDigits = text.filter(Char::isDigit).trimStart('0').take(MAX_AMOUNT_DIGITS)) }

    fun onNegativeChange(negative: Boolean) = change { it.copy(negative = negative) }

    fun onExcludeChange(exclude: Boolean) = change { it.copy(excludeFromTotal = exclude) }

    /** A blank name, or a card without a limit or with a wrong day, shows errors and saves nothing. */
    fun onSave() {
        val state = editor.value ?: return
        if (!state.isValid) {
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

    /** Opens "Chuyển tiền", starting from the first wallet in use. */
    fun onTransferClick() =
        setTransfer(TransferDraft(fromWalletId = uiState.value.active.firstOrNull()?.wallet?.id, date = today))

    /** Picking the wallet already on the other side swaps the two. */
    fun onTransferFromChange(walletId: String) = changeTransfer {
        it.copy(fromWalletId = walletId, toWalletId = if (it.toWalletId == walletId) it.fromWalletId else it.toWalletId)
    }

    fun onTransferToChange(walletId: String) = changeTransfer {
        it.copy(
            toWalletId = walletId,
            fromWalletId = if (it.fromWalletId ==
                walletId
            ) {
                it.toWalletId
            } else {
                it.fromWalletId
            }
        )
    }

    fun onTransferAmountChange(text: String) =
        changeTransfer { it.copy(amountDigits = text.filter(Char::isDigit).trimStart('0').take(MAX_AMOUNT_DIGITS)) }

    fun onTransferNoteChange(note: String) = changeTransfer { it.copy(note = note.take(MAX_NOTE_LENGTH)) }

    fun onTransferDateChange(date: LocalDate) = changeTransfer { it.copy(date = minOf(date, today)) }

    /** Missing wallets or amount show errors and save nothing. */
    fun onTransferSave() {
        val draft = transfer.value ?: return
        val from = draft.fromWalletId
        val to = draft.toWalletId
        if (!draft.isValid || from == null || to == null) {
            setTransfer(draft.copy(showErrors = true))
            return
        }
        viewModelScope.launch {
            repository.addTransfer(NewTransfer(from, to, draft.amount, draft.date, draft.note))
            setTransfer(null)
        }
    }

    fun onTransferDismiss() = setTransfer(null)

    /**
     * "Thanh toán thẻ" from the card's dialog: a transfer into the card from the first wallet in use
     * that is not a card, for what is owed now.
     */
    fun onPayCardClick() {
        val id = editor.value?.walletId ?: return
        val state = uiState.value
        val card = state.active.find { it.wallet.id == id } ?: return
        val from = state.active.firstOrNull { it.wallet.creditCard == null && it.wallet.id != id }
        set(null)
        setTransfer(
            TransferDraft(
                fromWalletId = from?.wallet?.id,
                toWalletId = id,
                amountDigits = card.cardDebt.takeIf { it > 0 }?.toString() ?: "",
                date = today
            )
        )
    }

    /** Opens "Điều chỉnh số dư" for the wallet in the edit dialog. */
    fun onAdjustClick() {
        val id = editor.value?.walletId ?: return
        set(null)
        setAdjust(AdjustDraft(id))
    }

    fun onAdjustBalanceChange(text: String) = changeAdjust {
        it.copy(balanceDigits = text.filter(Char::isDigit).trimStart('0').take(MAX_AMOUNT_DIGITS))
    }

    fun onAdjustNegativeChange(negative: Boolean) = changeAdjust { it.copy(negative = negative) }

    fun onAdjustSave() {
        val draft = adjust.value ?: return
        viewModelScope.launch {
            val isCard = uiState.value.active.find { it.wallet.id == draft.walletId }?.wallet?.creditCard != null
            repository.adjustBalance(draft.walletId, draft.actualBalance(isCard))
            setAdjust(null)
        }
    }

    fun onAdjustDismiss() = setAdjust(null)

    private fun changeAdjust(transform: (AdjustDraft) -> AdjustDraft) {
        adjust.value?.let { setAdjust(transform(it)) }
    }

    private fun setAdjust(value: AdjustDraft?) {
        adjust.update { value }
        savedStateHandle[KEY_A_ID] = value?.walletId
        savedStateHandle[KEY_A_BALANCE] = value?.balanceDigits
        savedStateHandle[KEY_A_NEGATIVE] = value?.negative
    }

    /** The open dialog after process death, or the one the route asked for on first open. */
    private fun restoreAdjust(): AdjustDraft? {
        val fromRoute = if (savedStateHandle.get<Boolean>(KEY_A_ROUTE_USED) != true) {
            savedStateHandle[KEY_A_ROUTE_USED] = true
            savedStateHandle.get<String>(KEY_ROUTE_ADJUST)
        } else {
            null
        }
        val id = fromRoute ?: savedStateHandle.get<String>(KEY_A_ID)
        return id?.let {
            AdjustDraft(
                walletId = it,
                balanceDigits = if (fromRoute != null) "" else savedStateHandle[KEY_A_BALANCE] ?: "",
                negative = fromRoute == null && (savedStateHandle.get<Boolean>(KEY_A_NEGATIVE) ?: false)
            )
        }
    }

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

    private fun changeTransfer(transform: (TransferDraft) -> TransferDraft) {
        transfer.value?.let { setTransfer(transform(it)) }
    }

    private fun setTransfer(value: TransferDraft?) {
        transfer.update { value }
        savedStateHandle[KEY_T_OPEN] = value != null
        savedStateHandle[KEY_T_FROM] = value?.fromWalletId
        savedStateHandle[KEY_T_TO] = value?.toWalletId
        savedStateHandle[KEY_T_AMOUNT] = value?.amountDigits
        savedStateHandle[KEY_T_NOTE] = value?.note
        savedStateHandle[KEY_T_DATE] = value?.date?.toEpochDay()
        savedStateHandle[KEY_T_ERRORS] = value?.showErrors
    }

    private fun restoreTransfer(): TransferDraft? {
        if (savedStateHandle.get<Boolean>(KEY_T_OPEN) != true) return null
        return TransferDraft(
            fromWalletId = savedStateHandle[KEY_T_FROM],
            toWalletId = savedStateHandle[KEY_T_TO],
            amountDigits = savedStateHandle[KEY_T_AMOUNT] ?: "",
            note = savedStateHandle[KEY_T_NOTE] ?: "",
            date = savedStateHandle.get<Long>(KEY_T_DATE)?.let(LocalDate::ofEpochDay) ?: today,
            showErrors = savedStateHandle[KEY_T_ERRORS] ?: false
        )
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
            showErrors = savedStateHandle[KEY_ERRORS] ?: false,
            limitDigits = savedStateHandle[KEY_LIMIT] ?: "",
            statementDayText = savedStateHandle[KEY_STATEMENT] ?: "",
            dueDayText = savedStateHandle[KEY_DUE] ?: ""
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
        savedStateHandle[KEY_LIMIT] = value?.limitDigits
        savedStateHandle[KEY_STATEMENT] = value?.statementDayText
        savedStateHandle[KEY_DUE] = value?.dueDayText
    }

    private companion object {
        const val MAX_AMOUNT_DIGITS = 12
        const val DAY_DIGITS = 2
        const val KEY_LIMIT = "limit"
        const val KEY_STATEMENT = "statementDay"
        const val KEY_DUE = "dueDay"
        const val MAX_NOTE_LENGTH = 200
        const val KEY_T_OPEN = "transferOpen"

        /** Route property of `WalletsRoute`. */
        const val KEY_ROUTE_ADJUST = "adjustWalletId"
        const val KEY_A_ROUTE_USED = "adjustRouteUsed"
        const val KEY_A_ID = "adjustId"
        const val KEY_A_BALANCE = "adjustBalance"
        const val KEY_A_NEGATIVE = "adjustNegative"
        const val KEY_T_FROM = "transferFrom"
        const val KEY_T_TO = "transferTo"
        const val KEY_T_AMOUNT = "transferAmount"
        const val KEY_T_NOTE = "transferNote"
        const val KEY_T_DATE = "transferDate"
        const val KEY_T_ERRORS = "transferErrors"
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
