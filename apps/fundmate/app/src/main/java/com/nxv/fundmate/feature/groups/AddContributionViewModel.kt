package com.nxv.fundmate.feature.groups

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.GroupRepository
import com.nxv.fundmate.core.data.TimeProvider
import com.nxv.fundmate.core.data.WalletRepository
import com.nxv.fundmate.core.designsystem.FormLimits
import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.GroupExpenseKind
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.NewContribution
import com.nxv.fundmate.core.model.NewGroupExpense
import com.nxv.fundmate.core.model.PersonalEntry
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.feature.groups.MyWallets.Companion.KEY_WALLET
import com.nxv.fundmate.feature.groups.MyWallets.Companion.NO_ENTRY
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
    /** Money that is nobody's, such as a donation or a fine, instead of money members pay in. */
    val isIncome: Boolean = false,
    /** Everyone taking part, and the people this form is about, also when they left. */
    val members: List<Member> = emptyList(),
    /**
     * Who pays in, each of them the same amount: nobody at first, exactly one person while editing. Or who an income is
     * shared among: everyone taking part at first.
     */
    val selectedIds: Set<String> = emptySet(),
    /** Members who already paid in during the month of [date]; nobody while editing or for an income. */
    val paidIds: Set<String> = emptySet(),
    val amountText: String = "",
    val date: LocalDate,
    val maxDate: LocalDate,
    val note: String = "",
    /** True when the form changes a saved entry instead of adding new ones. */
    val isEditing: Boolean = false,
    /** True while the entry being edited is read from the database. */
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

    /** What each of [selectedMembers] pays, or the whole of an income. */
    val amount: Long get() = amountText.toLongOrNull() ?: 0L

    /** What [selectedMembers] pay together. */
    val total: Long get() = amount * selectedMembers.size

    /** Saving, already saved, or still loading: the form ignores Save. */
    val isBusy: Boolean get() = isSaving || saved || isLoading
    val canSave: Boolean get() = selectedMembers.isNotEmpty() && amount > 0 && !isBusy

    /** I am one of the payers, so the form asks which wallet of mine it comes from. */
    val asksForWallet: Boolean get() = !isIncome && selectedMembers.any { it.isMe }
    val writesPersonalEntry: Boolean get() = asksForWallet && personal != PersonalEntry.None

    /** Saving takes the entry out of my personal ledger: it is now someone else's money, or I want no entry. */
    val removesPersonalEntry: Boolean
        get() = hasPersonalEntry && selectedMembers.isNotEmpty() && !writesPersonalEntry
}

/**
 * Form for money that comes into a fund: what members pay in, or an income that is nobody's. With
 * [KEY_CONTRIBUTION_ID] or [KEY_INCOME_ID] in the [SavedStateHandle] it loads that entry once, then works on a draft
 * like the add form. With [KEY_FOR_MEMBER] it starts with that member and what they owe.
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
    private val incomeId: String? = savedStateHandle[KEY_INCOME_ID]
    private val isEditing = editingId != null || incomeId != null
    private val forMemberId: String? = savedStateHandle[KEY_FOR_MEMBER]
    private val today = timeProvider.today()
    private val progress = MutableStateFlow(FormProgress(isLoading = isEditing))

    /** The contribution being edited, as it is saved. */
    private val original = MutableStateFlow<Contribution?>(null)

    /** Who is in the entry being edited, as it is saved. */
    private val originalIds = MutableStateFlow<Set<String>>(emptySet())

    /** The two kinds of money have their own pick, so that trying the other kind loses nothing. */
    private val people: Flow<People> = combine(
        repository.observeMembers(groupId),
        savedStateHandle.getStateFlow(KEY_IS_INCOME, incomeId != null),
        savedStateHandle.getStateFlow(KEY_MEMBERS, arrayListOf<String>()),
        savedStateHandle.getStateFlow<ArrayList<String>?>(KEY_SHARERS, null),
        originalIds
    ) { members, isIncome, payers, sharers, saved ->
        // Somebody who left can still pay what they owe, but has no part in what comes in from now on.
        val listed = members.pickable(if (isIncome) saved else saved + setOfNotNull(forMemberId))
        val picked = if (isIncome) sharers ?: listed.map { it.id } else payers
        People(isIncome, listed, picked.toSet())
    }
    private val epochDay = savedStateHandle.getStateFlow(KEY_DATE, today.toEpochDay())

    /**
     * Read once per month chosen and not followed, or saving would warn about the people just saved. Not read while
     * editing: that never pays in twice.
     */
    private val paidInMonth: Flow<PaidInMonth?> = if (isEditing) {
        flowOf(null)
    } else {
        epochDay.map { YearMonth.from(LocalDate.ofEpochDay(it)) }
            .distinctUntilChanged()
            .map { month ->
                val paid = repository.observeContributions(groupId, month).first().filterNot { it.isPayout }
                PaidInMonth(month, paid.map { it.memberId }.toSet())
            }
    }

    private val myWallets = MutableStateFlow(MyWallets())

    /** The wallets to pick from, and the pick. */
    private val personal: Flow<Pair<List<Wallet>, PersonalEntry>> =
        combine(savedStateHandle.getStateFlow<String?>(KEY_WALLET, null), myWallets, original) { picked, my, saved ->
            my.pickable(saved?.personal?.walletId) to my.choice(picked)
        }

    val uiState: StateFlow<AddContributionUiState> = combine(
        people,
        combine(savedStateHandle.getStateFlow(KEY_AMOUNT, ""), savedStateHandle.getStateFlow(KEY_NOTE, ""), ::Pair),
        combine(epochDay, paidInMonth, ::Pair),
        combine(progress, original, personal, ::Triple)
    ) { (isIncome, members, selectedIds), (amount, note), (day, paid), (p, contribution, personal) ->
        val date = LocalDate.ofEpochDay(day)
        AddContributionUiState(
            isIncome = isIncome,
            members = members,
            selectedIds = selectedIds,
            // Right after the date moves to another month, this is still about the previous one.
            paidIds = paid?.takeIf { !isIncome && it.month == YearMonth.from(date) }?.memberIds.orEmpty(),
            amountText = amount,
            date = date,
            maxDate = today,
            note = note,
            isEditing = isEditing,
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
            isIncome = incomeId != null,
            date = today,
            maxDate = today,
            isEditing = isEditing,
            isLoading = isEditing
        )
    )

    init {
        viewModelScope.launch {
            uiState.first { it.asksForWallet }
            myWallets.value = MyWallets.read(walletRepository)
        }
        if (editingId != null) {
            viewModelScope.launch { load(editingId) }
        } else if (incomeId != null) {
            viewModelScope.launch { loadIncome(incomeId) }
        } else if (forMemberId != null && savedStateHandle.get<Boolean>(KEY_LOADED) != true) {
            savedStateHandle[KEY_MEMBERS] = arrayListOf(forMemberId)
            // 0 leaves the amount empty.
            onAmountChange((savedStateHandle.get<Long>(KEY_OWED) ?: 0L).toString())
            savedStateHandle[KEY_LOADED] = true
        }
    }

    /** Only for something new: what is saved stays the kind it is. */
    fun onIncomeChange(isIncome: Boolean) {
        if (!isEditing) savedStateHandle[KEY_IS_INCOME] = isIncome
    }

    /** Several people can pay in at once, but a saved contribution is one person's: picking another replaces them. */
    fun onMemberToggle(memberId: String) {
        val picked = uiState.value.selectedIds
        when {
            editingId != null -> pick(listOf(memberId))
            memberId in picked -> pick(picked - memberId)
            else -> pick(picked + memberId)
        }
    }

    /** Picks everyone, or nobody when everyone is picked already. */
    fun onToggleAll() {
        val state = uiState.value
        pick(if (state.allSelected) emptyList() else state.members.map { it.id })
    }

    /** Leaves out the people who already paid in that month. */
    fun onSkipPaid() {
        val state = uiState.value
        pick(state.selectedIds - state.paidIds)
    }

    private fun pick(memberIds: Collection<String>) {
        savedStateHandle[if (uiState.value.isIncome) KEY_SHARERS else KEY_MEMBERS] = ArrayList(memberIds)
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
        savedStateHandle[KEY_WALLET] = MyWallets.draft(choice)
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
        viewModelScope.launch {
            when {
                incomeId != null -> repository.updateExpense(incomeId, state.toIncome(groupId))
                state.isIncome -> repository.addExpense(state.toIncome(groupId))
                editingId != null -> repository.updateContribution(editingId, state.toContributions(groupId).single())
                else -> repository.addContributions(state.toContributions(groupId))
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
        originalIds.value = setOfNotNull(contribution?.memberId)
        progress.update { it.copy(isLoading = false, saved = contribution == null) }
    }

    /** The same for an income. */
    private suspend fun loadIncome(id: String) {
        val income = repository.getExpense(id)
        val sharers = income?.shares.orEmpty().map { it.memberId }
        if (income != null && savedStateHandle.get<Boolean>(KEY_LOADED) != true) {
            savedStateHandle[KEY_SHARERS] = ArrayList(sharers)
            // Saved as an expense below 0.
            savedStateHandle[KEY_AMOUNT] = (-income.amount).toString()
            savedStateHandle[KEY_DATE] = income.date.toEpochDay()
            savedStateHandle[KEY_NOTE] = income.note
            savedStateHandle[KEY_LOADED] = true
        }
        originalIds.value = sharers.toSet()
        progress.update { it.copy(isLoading = false, saved = income == null) }
    }

    /** Which kind of money it is, who can be picked for it, and who is. */
    private data class People(val isIncome: Boolean, val members: List<Member>, val selectedIds: Set<String>)

    private data class PaidInMonth(val month: YearMonth, val memberIds: Set<String>)

    private companion object {
        const val KEY_IS_INCOME = "isIncome"
        const val KEY_MEMBERS = "memberIds"

        /** Who an income is shared among; null means "everyone" (the default). */
        const val KEY_SHARERS = "sharerIds"
        const val KEY_AMOUNT = "amount"
        const val KEY_DATE = "date"
        const val KEY_NOTE = "note"

        /** Route properties of `AddContributionRoute`. */
        const val KEY_CONTRIBUTION_ID = "contributionId"
        const val KEY_FOR_MEMBER = "forMemberId"
        const val KEY_OWED = "owed"
        const val KEY_INCOME_ID = "incomeId"
    }
}

private fun AddContributionUiState.toContributions(groupId: String) =
    selectedMembers.map { NewContribution(groupId, it.id, amount, date, note, personal) }

private fun AddContributionUiState.toIncome(groupId: String) = NewGroupExpense(
    groupId = groupId,
    title = NewGroupExpense.INCOME_TITLE,
    amount = amount,
    paidByMemberId = null,
    participantIds = selectedMembers.map { it.id },
    date = date,
    note = note,
    kind = GroupExpenseKind.INCOME
)

/** True in the draft of a form that edits something saved, once the form has been filled in with it. */
internal const val KEY_LOADED = "loaded"

internal data class FormProgress(
    /** True while the entry being edited is read from the database. */
    val isLoading: Boolean = false,
    val showAmountError: Boolean = false,
    val isSaving: Boolean = false,
    val saved: Boolean = false
)
