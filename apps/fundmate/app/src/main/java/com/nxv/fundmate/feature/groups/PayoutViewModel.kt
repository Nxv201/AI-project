package com.nxv.fundmate.feature.groups

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.GroupAdminRepository
import com.nxv.fundmate.core.data.GroupRepository
import com.nxv.fundmate.core.data.TimeProvider
import com.nxv.fundmate.core.data.WalletRepository
import com.nxv.fundmate.core.designsystem.FormLimits
import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.NewContribution
import com.nxv.fundmate.core.model.PayoutInfo
import com.nxv.fundmate.core.model.PersonalEntry
import com.nxv.fundmate.core.model.Wallet
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PayoutUiState(
    /** Who gets the money; null while the form loads. */
    val member: Member? = null,
    /** As if the payout being edited had not been made. */
    val info: PayoutInfo = PayoutInfo(balance = 0, fund = 0, openAdvance = 0),
    val amountText: String = "",
    val date: LocalDate,
    val maxDate: LocalDate,
    val note: String = "",
    val isEditing: Boolean = false,
    /** My wallets to pick from; only read when the money goes to me. */
    val wallets: List<Wallet> = emptyList(),
    val personal: PersonalEntry = PersonalEntry.Default,
    val isSaving: Boolean = false,
    val saved: Boolean = false
) {
    val amount: Long get() = amountText.toLongOrNull() ?: 0L
    val canSave: Boolean get() = member != null && amount > 0 && !isSaving && !saved

    /** The part of [amount] that I paid out of pocket before: my personal ledger is not told about it. */
    val ownMoney: Long get() = minOf(amount, info.openAdvance)

    /** Where the rest goes; null when nothing goes into my personal ledger. */
    val wallet: Wallet? get() = wallets.find { personal == PersonalEntry.InWallet(it.id) }
}

/**
 * Form for money given back to one member: [KEY_FOR_MEMBER] in the [SavedStateHandle] for a new payout, or
 * [KEY_CONTRIBUTION_ID] for one to edit. It is saved as a contribution below 0.
 */
@HiltViewModel
class PayoutViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: GroupRepository,
    private val admin: GroupAdminRepository,
    private val walletRepository: WalletRepository,
    timeProvider: TimeProvider
) : ViewModel() {
    private val groupId: String = checkNotNull(savedStateHandle[KEY_GROUP_ID]) { "groupId missing" }
    private val editingId: String? = savedStateHandle[KEY_CONTRIBUTION_ID]
    private val today = timeProvider.today()
    private val progress = MutableStateFlow(FormProgress())

    /** What the form is about, as it is saved; null while it loads. */
    private val subject = MutableStateFlow<Subject?>(null)

    val uiState: StateFlow<PayoutUiState> = combine(
        subject,
        combine(savedStateHandle.getStateFlow(KEY_AMOUNT, ""), savedStateHandle.getStateFlow(KEY_NOTE, ""), ::Pair),
        savedStateHandle.getStateFlow(KEY_DATE, today.toEpochDay()),
        savedStateHandle.getStateFlow<String?>(MyWallets.KEY_WALLET, null),
        progress
    ) { about, (amount, note), day, picked, p ->
        val form = PayoutUiState(
            amountText = amount,
            date = LocalDate.ofEpochDay(day),
            maxDate = today,
            note = note,
            isEditing = editingId != null,
            isSaving = p.isSaving,
            saved = p.saved
        )
        if (about == null) {
            form
        } else {
            form.copy(
                member = about.member,
                info = about.info,
                wallets = about.wallets.pickable(about.walletId),
                personal = about.wallets.choice(picked)
            )
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        PayoutUiState(date = today, maxDate = today, isEditing = editingId != null)
    )

    init {
        viewModelScope.launch { load() }
    }

    fun onAmountChange(text: String) {
        savedStateHandle[KEY_AMOUNT] = FormLimits.amountDigits(text)
    }

    fun onDateChange(date: LocalDate) {
        savedStateHandle[KEY_DATE] = minOf(date, today).toEpochDay()
    }

    fun onNoteChange(note: String) {
        savedStateHandle[KEY_NOTE] = note.take(FormLimits.MAX_NOTE_LENGTH)
    }

    fun onPersonalChange(choice: PersonalEntry) {
        savedStateHandle[MyWallets.KEY_WALLET] = MyWallets.draft(choice)
    }

    fun onSave() {
        val state = uiState.value
        val member = state.member
        if (member == null || !state.canSave) return
        progress.update { it.copy(isSaving = true) }
        val input = NewContribution(groupId, member.id, -state.amount, state.date, state.note, state.personal)
        viewModelScope.launch {
            if (editingId == null) {
                repository.addContributions(listOf(input))
            } else {
                repository.updateContribution(editingId, input)
            }
            progress.update { it.copy(isSaving = false, saved = true) }
        }
    }

    /** The payout to edit may be gone after the app was killed: then there is nothing to do and the form closes. */
    private suspend fun load() {
        val payout = editingId?.let { repository.getContribution(it) }
        val memberId = if (editingId == null) savedStateHandle.get<String>(KEY_FOR_MEMBER) else payout?.memberId
        val member = repository.observeMembers(groupId).first().find { it.id == memberId }
        if (member == null) {
            progress.update { it.copy(saved = true) }
            return
        }
        val info = admin.payoutInfo(groupId, member.id, editingId)
        // Only the first time: after that, the draft counts.
        if (savedStateHandle.get<Boolean>(KEY_LOADED) != true) fillIn(payout, info)
        val wallets = if (member.isMe) MyWallets.read(walletRepository) else MyWallets()
        subject.value = Subject(member, info, wallets, payout?.personal?.walletId)
    }

    private fun fillIn(payout: Contribution?, info: PayoutInfo) {
        if (payout == null) {
            // 0 leaves the amount empty.
            onAmountChange(maxOf(0L, info.balance).toString())
        } else {
            onAmountChange((-payout.amount).toString())
            savedStateHandle[KEY_DATE] = payout.date.toEpochDay()
            savedStateHandle[KEY_NOTE] = payout.note
            // No entry can also mean that it was all my own money. Only when it was more than that did I choose so.
            val none = MyWallets.NO_ENTRY.takeIf { -payout.amount > info.openAdvance }
            savedStateHandle[MyWallets.KEY_WALLET] = payout.personal?.walletId ?: none
        }
        savedStateHandle[KEY_LOADED] = true
    }

    /** [walletId] is where the payout already put money, if anywhere. */
    private class Subject(val member: Member, val info: PayoutInfo, val wallets: MyWallets, val walletId: String?)

    private companion object {
        const val KEY_AMOUNT = "amount"
        const val KEY_DATE = "date"
        const val KEY_NOTE = "note"

        /** Route properties of `PayoutRoute`. */
        const val KEY_FOR_MEMBER = "forMemberId"
        const val KEY_CONTRIBUTION_ID = "contributionId"
    }
}
