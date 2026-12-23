package com.nxv.fundmate.feature.ledger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.LedgerRepository
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.payment.BankApp
import com.nxv.fundmate.core.payment.BankLauncher
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A payment the ledger asks "Đã chuyển chưa?" about, and the bank apps on this phone that can open it again. */
data class AwaitingPayment(val transaction: Transaction, val bankApps: List<BankApp>)

/**
 * FundMate can't see what happens in the bank app, so the ledger asks. The payment is read from the database: the
 * question is still there after Android has closed FundMate behind the bank app.
 */
@HiltViewModel
class AwaitingPaymentViewModel @Inject constructor(
    private val repository: LedgerRepository,
    private val bankLauncher: BankLauncher
) : ViewModel() {

    /** Null when there is nothing to ask. */
    val payment: StateFlow<AwaitingPayment?> = repository.observeAwaitingPayment()
        .map { waiting -> waiting?.let { AwaitingPayment(it, bankLauncher.installed()) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun onSeen(transaction: Transaction) {
        viewModelScope.launch { repository.markAsked(transaction.id) }
    }

    fun onPaid(transaction: Transaction) {
        viewModelScope.launch { repository.confirmPaid(transaction.id) }
    }

    /** Opens [app] with exactly the code it was given the first time. False when it can't be opened. */
    fun openAgain(app: BankApp, transaction: Transaction): Boolean =
        bankLauncher.open(app, transaction.awaitingQr?.ifEmpty { null })

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
