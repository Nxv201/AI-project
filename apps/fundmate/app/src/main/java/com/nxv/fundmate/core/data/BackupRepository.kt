package com.nxv.fundmate.core.data

import androidx.room.withTransaction
import com.nxv.fundmate.core.backup.BackupData
import com.nxv.fundmate.core.backup.BackupSerializer
import com.nxv.fundmate.core.backup.InvalidBackupException
import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.dao.BackupDao
import javax.inject.Inject

/** Exports all data to a backup file's text and imports it back, replacing what is stored. */
class BackupRepository @Inject constructor(
    private val database: FundMateDatabase,
    private val dao: BackupDao,
    private val timeProvider: TimeProvider
) {
    suspend fun export(): String {
        val data = database.withTransaction {
            BackupData(
                categories = dao.categories(),
                transactions = dao.transactions(),
                groups = dao.groups(),
                members = dao.members(),
                contributions = dao.contributions(),
                groupExpenses = dao.groupExpenses(),
                expenseShares = dao.expenseShares(),
                guestPayments = dao.guestPayments(),
                budgets = dao.budgets(),
                debts = dao.debts(),
                debtPayments = dao.debtPayments(),
                savingsGoals = dao.savingsGoals(),
                savingsMoves = dao.savingsMoves(),
                wallets = dao.wallets(),
                transfers = dao.transfers()
            )
        }
        return BackupSerializer.encode(data, exportedAt = timeProvider.nowMillis())
    }

    /**
     * Replaces all data with the backup in [text]. Either everything is replaced or, on
     * [InvalidBackupException], nothing changes: the file is checked first and written in one transaction.
     */
    suspend fun import(text: String) {
        val data = BackupSerializer.decode(text)
        try {
            database.withTransaction {
                clearAll()
                // Parents before children, so every foreign key finds its row.
                dao.insertCategories(data.categories)
                dao.insertBudgets(data.budgets)
                dao.insertGroups(data.groups)
                dao.insertMembers(data.members)
                dao.insertContributions(data.contributions)
                dao.insertGroupExpenses(data.groupExpenses)
                dao.insertExpenseShares(data.expenseShares)
                dao.insertGuestPayments(data.guestPayments)
                dao.insertWallets(data.wallets)
                dao.insertTransactions(data.transactions)
                dao.insertTransfers(data.transfers)
                dao.insertDebts(data.debts)
                dao.insertDebtPayments(data.debtPayments)
                dao.insertSavingsGoals(data.savingsGoals)
                dao.insertSavingsMoves(data.savingsMoves)
            }
        } catch (e: android.database.SQLException) {
            // Duplicate ids or a row pointing at a missing parent; the transaction was rolled back.
            throw InvalidBackupException("Inconsistent backup: ${e.message}", e)
        }
    }

    private suspend fun clearAll() {
        dao.clearSavingsMoves()
        dao.clearSavingsGoals()
        dao.clearDebtPayments()
        dao.clearDebts()
        dao.clearTransactions()
        dao.clearTransfers()
        dao.clearWallets()
        dao.clearGuestPayments()
        dao.clearExpenseShares()
        dao.clearGroupExpenses()
        dao.clearContributions()
        dao.clearMembers()
        dao.clearGroups()
        dao.clearCategories()
        dao.clearBudgets()
    }
}
