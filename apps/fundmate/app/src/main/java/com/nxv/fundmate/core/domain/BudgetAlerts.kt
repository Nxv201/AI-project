package com.nxv.fundmate.core.domain

import com.nxv.fundmate.core.data.LedgerRepository
import com.nxv.fundmate.core.data.TimeProvider
import com.nxv.fundmate.core.data.WalletRepository
import com.nxv.fundmate.core.model.Budget
import com.nxv.fundmate.core.model.BudgetPeriod
import com.nxv.fundmate.core.model.BudgetPeriodKind
import com.nxv.fundmate.core.model.BudgetSpan
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.MonthBudgets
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
    /** False when nothing would be shown (no permission, or turned off in system settings). */
    val canNotify: Boolean get() = true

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
    /**
     * Runs [save] for an entry dated [date] in [walletId], then notifies the limits it took over. Spending is
     * only read for periods that have a limit, so without one this costs little more than [save].
     */
    suspend fun <T> watch(date: LocalDate, walletId: String, save: suspend () -> T): T {
        val watched = watchedLimits(date, walletId)
        if (watched.isEmpty()) return save()
        val before = watched.flatMap { overLimits(it) }.map { it.key }.toSet()
        val result = save()
        // Limits are read again: moving an entry out of a past period can change what was carried over from it.
        val crossed = watchedLimits(date, walletId).flatMap { overLimits(it) }.filterNot { it.key in before }
        if (crossed.isNotEmpty()) notifier.notify(withWalletNames(crossed))
        return result
    }

    /**
     * The limits in force in the periods [date] is in (when they are the current ones), for every wallet and for
     * [walletId]. Empty when no alert could be shown.
     */
    private suspend fun watchedLimits(date: LocalDate, walletId: String): List<WatchedLimits> {
        if (!notifier.canNotify || !settings.alertsEnabled.first()) return emptyList()
        val startDay = settings.startDay.first()
        val today = timeProvider.today()
        return BudgetPeriodKind.entries
            .map { BudgetSpan.of(it, date, startDay) }
            .filter { it == BudgetSpan.of(it.kind, today, startDay) }
            .flatMap { span ->
                listOf(null, walletId).map { scope ->
                    val budgets = repository.observeBudgets(span, scope, startDay).first()
                    WatchedLimits(span.kind, span.period(startDay), scope, budgets)
                }
            }
            .filterNot { it.budgets.isEmpty }
    }

    /** The limits of [watched] that spending is over now, without wallet names. */
    private suspend fun overLimits(watched: WatchedLimits): List<BudgetAlert> {
        val period = watched.period
        val walletId = watched.walletId
        val spending = repository.spendingBetween(period.start, period.end, walletId)
        val total = spending.values.sum()
        val overall = watched.budgets.overall?.takeIf { total > it }?.let {
            BudgetAlert(Budget.ALL_EXPENSES_ID, null, walletId, null, it, total, watched.kind)
        }
        return listOfNotNull(overall) + watched.budgets.categories.mapNotNull { (category, limit) ->
            val spent = spending[category.id] ?: 0L
            if (spent > limit) {
                BudgetAlert(category.id, category, walletId, null, limit, spent, watched.kind)
            } else {
                null
            }
        }
    }

    private suspend fun withWalletNames(alerts: List<BudgetAlert>): List<BudgetAlert> {
        if (alerts.all { it.walletId == null }) return alerts
        val names = walletRepository.observeBalances().first().associate { it.wallet.id to it.wallet.name }
        return alerts.map { it.copy(walletName = names[it.walletId]) }
    }

    /** The limits of one period, for every wallet ([walletId] null) or one. */
    private data class WatchedLimits(
        val kind: BudgetPeriodKind,
        val period: BudgetPeriod,
        val walletId: String?,
        val budgets: MonthBudgets
    )
}
