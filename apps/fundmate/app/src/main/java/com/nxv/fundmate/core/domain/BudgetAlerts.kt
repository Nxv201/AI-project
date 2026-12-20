package com.nxv.fundmate.core.domain

import com.nxv.fundmate.core.data.LedgerRepository
import com.nxv.fundmate.core.data.TimeProvider
import com.nxv.fundmate.core.data.WalletRepository
import com.nxv.fundmate.core.model.Budget
import com.nxv.fundmate.core.model.BudgetOverview
import com.nxv.fundmate.core.model.BudgetPeriodKind
import com.nxv.fundmate.core.model.BudgetSpan
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.MonthSummary
import com.nxv.fundmate.core.preferences.BudgetSettings
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * A limit that spending went over. [categoryId] is a category id or [Budget.ALL_EXPENSES_ID] ([category] null);
 * [walletName] is set for the limit of one wallet; [kind] says whether it is a weekly, monthly, quarterly or
 * yearly one.
 */
data class BudgetAlert(
    val categoryId: String,
    val category: Category?,
    val walletId: String?,
    val walletName: String?,
    val limit: Long,
    val spent: Long,
    val kind: BudgetPeriodKind = BudgetPeriodKind.MONTH
) {
    val key: String get() = "$categoryId@${walletId.orEmpty()}#${kind.name}"
}

/** Shows [BudgetAlert]s to the user; the app posts Android notifications. */
fun interface BudgetNotifier {
    fun notify(alerts: List<BudgetAlert>)
}

/**
 * "Báo khi vượt ngân sách": wraps saving an entry and tells [BudgetNotifier] about each limit that the save took
 * over. For each kind of period, only the one today is in counts (an old entry changing an old week or month
 * stays quiet), and nothing is said while alerts are off in [BudgetSettings].
 */
class BudgetAlerts @Inject constructor(
    private val repository: LedgerRepository,
    private val walletRepository: WalletRepository,
    private val settings: BudgetSettings,
    private val notifier: BudgetNotifier,
    private val timeProvider: TimeProvider
) {
    /** Runs [save] for an entry dated [date] in [walletId], then notifies the limits it took over. */
    suspend fun <T> watch(date: LocalDate, walletId: String, save: suspend () -> T): T {
        val before = overLimits(date, walletId).map { it.key }.toSet()
        val result = save()
        val crossed = overLimits(date, walletId).filterNot { it.key in before }
        if (crossed.isNotEmpty()) notifier.notify(crossed)
        return result
    }

    /**
     * The limits that are over in the periods [date] is in (when they are the current ones), for every wallet
     * and for [walletId].
     */
    suspend fun overLimits(date: LocalDate, walletId: String): List<BudgetAlert> {
        if (!settings.alertsEnabled.first()) return emptyList()
        val startDay = settings.startDay.first()
        val today = timeProvider.today()
        return BudgetPeriodKind.entries
            .map { BudgetSpan.of(it, date, startDay) }
            .filter { it == BudgetSpan.of(it.kind, today, startDay) }
            .flatMap { overLimitsIn(it, startDay, today, walletId) }
    }

    private suspend fun overLimitsIn(
        span: BudgetSpan,
        startDay: Int,
        today: LocalDate,
        walletId: String
    ): List<BudgetAlert> {
        val period = span.period(startDay)
        val items = repository.observeBetween(period.start, period.end).first()
        val walletName = walletRepository.observeBalances().first().firstOrNull {
            it.wallet.id == walletId
        }?.wallet?.name
        return listOf(null, walletId).flatMap { scope ->
            val budgets = repository.observeBudgets(span, scope, startDay).first()
            val counted = if (scope == null) items else items.filter { it.walletId == scope }
            val overview = BudgetOverview.of(budgets, MonthSummary.from(counted), period, today)
            val name = walletName.takeIf { scope != null }
            listOfNotNull(
                overview.overall?.takeIf { it.spent > it.limit }?.let {
                    BudgetAlert(Budget.ALL_EXPENSES_ID, null, scope, name, it.limit, it.spent, span.kind)
                }
            ) + overview.rows.filter { it.spent > it.budget.amount }.map {
                BudgetAlert(
                    it.budget.category.id,
                    it.budget.category,
                    scope,
                    name,
                    it.budget.amount,
                    it.spent,
                    span.kind
                )
            }
        }
    }
}
