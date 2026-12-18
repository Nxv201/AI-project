package com.nxv.fundmate.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.nxv.fundmate.core.database.entity.BudgetEntity
import com.nxv.fundmate.core.database.entity.CategoryEntity
import com.nxv.fundmate.core.database.entity.ContributionEntity
import com.nxv.fundmate.core.database.entity.DebtEntity
import com.nxv.fundmate.core.database.entity.DebtPaymentEntity
import com.nxv.fundmate.core.database.entity.ExpenseShareEntity
import com.nxv.fundmate.core.database.entity.GroupEntity
import com.nxv.fundmate.core.database.entity.GroupExpenseEntity
import com.nxv.fundmate.core.database.entity.GuestPaymentEntity
import com.nxv.fundmate.core.database.entity.MemberEntity
import com.nxv.fundmate.core.database.entity.SavingsGoalEntity
import com.nxv.fundmate.core.database.entity.SavingsMoveEntity
import com.nxv.fundmate.core.database.entity.TransactionEntity
import com.nxv.fundmate.core.database.entity.TransferEntity
import com.nxv.fundmate.core.database.entity.WalletEntity

/** Whole-table reads and writes for backup export and import. Call the writes inside one transaction. */
@Dao
@Suppress("TooManyFunctions") // One read, insert and clear per table is the point of this DAO.
interface BackupDao {
    @Query("SELECT * FROM categories ORDER BY createdAt, id")
    suspend fun categories(): List<CategoryEntity>

    @Query("SELECT * FROM budgets ORDER BY categoryId")
    suspend fun budgets(): List<BudgetEntity>

    @Query("SELECT * FROM debts ORDER BY epochDay, createdAt, id")
    suspend fun debts(): List<DebtEntity>

    @Query("SELECT * FROM debt_payments ORDER BY epochDay, createdAt, id")
    suspend fun debtPayments(): List<DebtPaymentEntity>

    @Query("SELECT * FROM savings_goals ORDER BY createdAt, id")
    suspend fun savingsGoals(): List<SavingsGoalEntity>

    @Query("SELECT * FROM savings_moves ORDER BY epochDay, createdAt, id")
    suspend fun savingsMoves(): List<SavingsMoveEntity>

    @Query("SELECT * FROM wallets ORDER BY sortOrder, createdAt, id")
    suspend fun wallets(): List<WalletEntity>

    @Query("SELECT * FROM transfers ORDER BY epochDay, createdAt, id")
    suspend fun transfers(): List<TransferEntity>

    @Query("SELECT * FROM transactions ORDER BY epochDay, createdAt, id")
    suspend fun transactions(): List<TransactionEntity>

    @Query("SELECT * FROM fund_groups ORDER BY createdAt, id")
    suspend fun groups(): List<GroupEntity>

    @Query("SELECT * FROM members ORDER BY groupId, position")
    suspend fun members(): List<MemberEntity>

    @Query("SELECT * FROM contributions ORDER BY epochDay, createdAt, id")
    suspend fun contributions(): List<ContributionEntity>

    @Query("SELECT * FROM group_expenses ORDER BY epochDay, createdAt, id")
    suspend fun groupExpenses(): List<GroupExpenseEntity>

    @Query("SELECT * FROM expense_shares ORDER BY expenseId, position")
    suspend fun expenseShares(): List<ExpenseShareEntity>

    @Query("SELECT * FROM guest_payments ORDER BY expenseId, position")
    suspend fun guestPayments(): List<GuestPaymentEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCategories(items: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBudgets(items: List<BudgetEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDebts(items: List<DebtEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDebtPayments(items: List<DebtPaymentEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSavingsGoals(items: List<SavingsGoalEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSavingsMoves(items: List<SavingsMoveEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertWallets(items: List<WalletEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransfers(items: List<TransferEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransactions(items: List<TransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertGroups(items: List<GroupEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMembers(items: List<MemberEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertContributions(items: List<ContributionEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertGroupExpenses(items: List<GroupExpenseEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertExpenseShares(items: List<ExpenseShareEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertGuestPayments(items: List<GuestPaymentEntity>)

    // Children before parents, so no foreign key is ever left dangling.
    @Query("DELETE FROM transactions")
    suspend fun clearTransactions()

    @Query("DELETE FROM wallets")
    suspend fun clearWallets()

    @Query("DELETE FROM transfers")
    suspend fun clearTransfers()

    @Query("DELETE FROM guest_payments")
    suspend fun clearGuestPayments()

    @Query("DELETE FROM expense_shares")
    suspend fun clearExpenseShares()

    @Query("DELETE FROM group_expenses")
    suspend fun clearGroupExpenses()

    @Query("DELETE FROM contributions")
    suspend fun clearContributions()

    @Query("DELETE FROM members")
    suspend fun clearMembers()

    @Query("DELETE FROM fund_groups")
    suspend fun clearGroups()

    @Query("DELETE FROM categories")
    suspend fun clearCategories()

    @Query("DELETE FROM budgets")
    suspend fun clearBudgets()

    @Query("DELETE FROM debt_payments")
    suspend fun clearDebtPayments()

    @Query("DELETE FROM debts")
    suspend fun clearDebts()

    @Query("DELETE FROM savings_moves")
    suspend fun clearSavingsMoves()

    @Query("DELETE FROM savings_goals")
    suspend fun clearSavingsGoals()
}
