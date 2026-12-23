package com.nxv.fundmate.feature.groups

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.GroupRepository
import com.nxv.fundmate.core.data.TimeProvider
import com.nxv.fundmate.core.data.WalletRepository
import com.nxv.fundmate.core.designsystem.FormLimits
import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.NewContribution
import com.nxv.fundmate.core.model.PersonalEntry
import com.nxv.fundmate.core.model.Wallet
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AddContributionUiState(
    /** Everyone taking part, and the member this form is about, also when they left. */
    val members: List<Member> = emptyList(),
    /** Who pays in, each of them the same amount. Nobody is picked at first; exactly one person while editing. */
    val selectedIds: Set<String> = emptySet(),
    /** Members who already paid in during the month of [date]; nobody while editing. */
    val paidIds: Set<String> = emptySet(),
    val amountText: String = "",
    val date: LocalDate,
    val maxDate: LocalDate,
    val note: String = "",
    /** True when the form changes a saved contribution instead of adding new ones. */
    val isEditing: Boolean = false,
    /** True while the contribution being edited is read from the database. */
    val isLoading: Boolean = false,
    /** True when the contribution being edited has an entry in my personal ledger. */
    val hasPersonalEntry: Boolean = false,
    /** My wallets to pick from: the ones in use, and the one the entry is already in. */
    val wallets: List<Wallet> = emptyList(),
    /** What my part does in my personal ledger. */
    val personal: PersonalEntry = PersonalEntry.Default,
    val showAmountError: Boolean = false,
    val isSaving: Boolean = false,
    val saved: Boolean = false
) {
    val selectedMembers: List<Member> get() = members.filter { it.id in selectedIds }
    val allSelected: Boolean get() = members.isNotEmpty() && selectedMembers.size == members.size
    val paidMembers: List<Member> get() = members.filter { it.id in paidIds }

    /** Picked although they already paid in that month: worth a warning, not an error. */
    val payingAgain: List<Member> get() = selectedMembers.filter { it.id in paidIds }

    /** What each of [selectedMembers] pays. */
    val amount: Long get() = amountText.toLongOrNull() ?: 0L
    val total: Long get() = amount * selectedMembers.size

    /** Saving, already saved, or still loading: the form ignores Save. */
    val isBusy: Boolean get() = isSaving || saved || isLoading
    val canSave: Boolean get() = selectedMembers.isNotEmpty() && amount > 0 && !isBusy

    /** I am one of the payers, so the form asks which wallet of mine it comes from. */
    val asksForWallet: Boolean get() = selectedMembers.any { it.isMe }
    val writesPersonalEntry: Boolean get() = asksForWallet && personal != PersonalEntry.None

    /** Saving takes the entry out of my personal ledger: it is now someone else's money, or I want no entry. */
    val removesPersonalEntry: Boolean
        get() = hasPersonalEntry && selectedMembers.isNotEmpty() && !writesPersonalEntry
}

/**
 * Form for money paid into a fund. With [KEY_CONTRIBUTION_ID] in the [SavedStateHandle] it loads that contribution
 * once, then works on a draft like the add form. With [KEY_FOR_MEMBER] it starts with that member and what they owe.
 */
@HiltViewModel
class AddContributionViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: GroupRepository,
    private val walletRepository: WalletRepository,
    timeProvider: TimeProvider
) : ViewModel() {
    private val groupId: String = checkNotNull(savedStateHandle[KEY_GROUP_ID]) { "groupId missing" }
    private val editingId: String? = savedStateHandle[KEY_CONTRIBUTION_ID]
    private val forMemberId: String? = savedStateHandle[KEY_FOR_MEMBER]
    private val today = timeProvider.today()
    private val progress = MutableStateFlow(FormProgress(isLoading = editingId != null))

    /** The contribution being edited, as it is saved. */
    private val original = MutableStateFlow<Contribution?>(null)
    private val selectedIds = savedStateHandle.getStateFlow(KEY_MEMBERS, arrayListOf<String>())
    private val epochDay = savedStateHandle.getStateFlow(KEY_DATE, today.toEpochDay())

    /**
     * Read once per month chosen and not followed, or saving would warn about the people just saved. Not read while
     * editing: that never pays in twice.
     */
    private val paidInMonth: Flow<PaidInMonth?> = if (editingId != null) {
        flowOf(null)
    } else {
        epochDay.map { YearMonth.from(LocalDate.ofEpochDay(it)) }
            .distinctUntilChanged()
            .map { month ->
                PaidInMonth(month, repository.observeContributions(groupId, month).first().map { it.memberId }.toSet())
            }
    }

    /** Read once when the form opens: no wallet can change while it is on screen. */
    private val myWallets = MutableStateFlow(MyWallets())

    /** The wallets to pick from, and the pick. */
    private val personal: Flow<Pair<List<Wallet>, PersonalEntry>> =
        combine(savedStateHandle.getStateFlow<String?>(KEY_WALLET, null), myWallets, original) { picked, my, saved ->
            val choice = when (val id = picked ?: my.defaultId) {
                null -> PersonalEntry.Default
                NO_ENTRY -> PersonalEntry.None
                else -> PersonalEntry.InWallet(id)
            }
            my.wallets.filter { !it.archived || it.id == saved?.personal?.walletId } to choice
        }

    val uiState: StateFlow<AddContributionUiState> = combine(
        repository.observeMembers(groupId),
        selectedIds,
        combine(savedStateHandle.getStateFlow(KEY_AMOUNT, ""), savedStateHandle.getStateFlow(KEY_NOTE, ""), ::Pair),
        combine(epochDay, paidInMonth, ::Pair),
        combine(progress, original, personal, ::Triple)
    ) { members, selected, (amount, note), (day, paid), (p, contribution, personal) ->
        val date = LocalDate.ofEpochDay(day)
        AddContributionUiState(
            members = members.pickable(setOfNotNull(contribution?.memberId, forMemberId)),
            selectedIds = selected.toSet(),
            // Right after the date moves to another month, this is still about the previous one.
            paidIds = paid?.takeIf { it.month == YearMonth.from(date) }?.memberIds.orEmpty(),
            amountText = amount,
            date = date,
            maxDate = today,
            note = note,
            isEditing = editingId != null,
            isLoading = p.isLoading,
            hasPersonalEntry = contribution?.personal != null,
            wallets = personal.first,
            personal = personal.second,
            showAmountError = p.showAmountError,
            isSaving = p.isSaving,
            saved = p.saved
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        AddContributionUiState(
            date = today,
            maxDate = today,
            isEditing = editingId != null,
            isLoading = editingId != null
        )
    )

    init {
        viewModelScope.launch {
            // Balances add up every entry there is, so not before they are needed.
            uiState.first { it.asksForWallet }
            val wallets = walletRepository.observeBalances().first().map { it.wallet }
            myWallets.value = MyWallets(wallets, walletRepository.defaultWalletId())
        }
        if (editingId != null) {
            viewModelScope.launch { load(editingId) }
        } else if (forMemberId != null && savedStateHandle.get<Boolean>(KEY_LOADED) != true) {
            savedStateHandle[KEY_MEMBERS] = arrayListOf(forMemberId)
            // 0 leaves the amount empty.
            onAmountChange((savedStateHandle.get<Long>(KEY_OWED) ?: 0L).toString())
            savedStateHandle[KEY_LOADED] = true
        }
    }

    /** Several people can pay in at once, but a saved contribution is one person's: picking another replaces them. */
    fun onMemberToggle(memberId: String) {
        if (editingId != null) {
            savedStateHandle[KEY_MEMBERS] = arrayListOf(memberId)
            return
        }
        val picked = selectedIds.value.toMutableSet()
        if (!picked.add(memberId)) picked.remove(memberId)
        savedStateHandle[KEY_MEMBERS] = ArrayList(picked)
    }

    /** Picks everyone, or nobody when everyone is picked already. */
    fun onToggleAll() {
        val state = uiState.value
        val picked = if (state.allSelected) emptyList() else state.members.map { it.id }
        savedStateHandle[KEY_MEMBERS] = ArrayList(picked)
    }

    /** Leaves out the people who already paid in that month. */
    fun onSkipPaid() {
        val paid = uiState.value.paidIds
        savedStateHandle[KEY_MEMBERS] = ArrayList(selectedIds.value.filterNot { it in paid })
    }

    fun onAmountChange(text: String) {
        savedStateHandle[KEY_AMOUNT] = FormLimits.amountDigits(text)
        progress.update { it.copy(showAmountError = false) }
    }

    fun onDateChange(date: LocalDate) {
        savedStateHandle[KEY_DATE] = minOf(date, today).toEpochDay()
    }

    fun onNoteChange(note: String) {
        savedStateHandle[KEY_NOTE] = note.take(FormLimits.MAX_NOTE_LENGTH)
    }

    /** Picks one of [AddContributionUiState.wallets], or no entry. */
    fun onPersonalChange(choice: PersonalEntry) {
        savedStateHandle[KEY_WALLET] = (choice as? PersonalEntry.InWallet)?.walletId ?: NO_ENTRY
    }

    fun onSave() {
        val state = uiState.value
        when {
            state.isBusy -> return
            state.amount <= 0 -> progress.update { it.copy(showAmountError = true) }
            state.canSave -> save(state)
        }
    }

    private fun save(state: AddContributionUiState) {
        progress.update { it.copy(isSaving = true) }
        val inputs = state.selectedMembers.map {
            NewContribution(groupId, it.id, state.amount, state.date, state.note, state.personal)
        }
        viewModelScope.launch {
            if (editingId == null) {
                repository.addContributions(inputs)
            } else {
                repository.updateContribution(editingId, inputs.single())
            }
            progress.update { it.copy(isSaving = false, saved = true) }
        }
    }

    /**
     * Fills the form in the first time only: after the app was killed, the draft counts. The saved contribution itself
     * is read every time, because it may be gone; then there is nothing to edit and the form closes.
     */
    private suspend fun load(id: String) {
        val contribution = repository.getContribution(id)
        if (contribution != null && savedStateHandle.get<Boolean>(KEY_LOADED) != true) {
            savedStateHandle[KEY_MEMBERS] = arrayListOf(contribution.memberId)
            savedStateHandle[KEY_AMOUNT] = contribution.amount.toString()
            savedStateHandle[KEY_DATE] = contribution.date.toEpochDay()
            savedStateHandle[KEY_NOTE] = contribution.note
            // Somebody else's says nothing about my wallets: if it becomes mine, it starts with the default one.
            val isMine = repository.observeMembers(groupId).first().any { it.isMe && it.id == contribution.memberId }
            savedStateHandle[KEY_WALLET] = contribution.personal?.walletId ?: NO_ENTRY.takeIf { isMine }
            savedStateHandle[KEY_LOADED] = true
        }
        original.value = contribution
        progress.update { it.copy(isLoading = false, saved = contribution == null) }
    }

    private data class PaidInMonth(val month: YearMonth, val memberIds: Set<String>)

    private data class MyWallets(val wallets: List<Wallet> = emptyList(), val defaultId: String? = null)

    private companion object {
        const val KEY_MEMBERS = "memberIds"
        const val KEY_AMOUNT = "amount"
        const val KEY_DATE = "date"
        const val KEY_NOTE = "note"

        /** The id of the wallet picked, or [NO_ENTRY]; null until one is picked. */
        const val KEY_WALLET = "wallet"
        const val NO_ENTRY = ""

        /** Route properties of `AddContributionRoute`. */
        const val KEY_CONTRIBUTION_ID = "contributionId"
        const val KEY_FOR_MEMBER = "forMemberId"
        const val KEY_OWED = "owed"
    }
}

/** True in the draft of a form that edits something saved, once the form has been filled in with it. */
internal const val KEY_LOADED = "loaded"

internal data class FormProgress(
    /** True while the entry being edited is read from the database. */
    val isLoading: Boolean = false,
    val showAmountError: Boolean = false,
    val isSaving: Boolean = false,
    val saved: Boolean = false
)
