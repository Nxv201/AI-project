package com.nxv.fundmate.core.backup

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
import com.nxv.fundmate.core.model.Budget
import com.nxv.fundmate.core.model.BudgetPeriodKind
import com.nxv.fundmate.core.model.CategoryIcon
import com.nxv.fundmate.core.model.CreditCardTerms
import com.nxv.fundmate.core.model.DebtDirection
import com.nxv.fundmate.core.model.DefaultCategory
import com.nxv.fundmate.core.model.GroupExpenseKind
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.model.WalletType
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Everything FundMate stores, as database rows. */
data class BackupData(
    val categories: List<CategoryEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val groups: List<GroupEntity> = emptyList(),
    val members: List<MemberEntity> = emptyList(),
    val contributions: List<ContributionEntity> = emptyList(),
    val groupExpenses: List<GroupExpenseEntity> = emptyList(),
    val expenseShares: List<ExpenseShareEntity> = emptyList(),
    val guestPayments: List<GuestPaymentEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val debts: List<DebtEntity> = emptyList(),
    val debtPayments: List<DebtPaymentEntity> = emptyList(),
    val savingsGoals: List<SavingsGoalEntity> = emptyList(),
    val savingsMoves: List<SavingsMoveEntity> = emptyList(),
    val wallets: List<WalletEntity> = emptyList(),
    val transfers: List<TransferEntity> = emptyList()
)

/** The file is not a FundMate backup this version can read. Nothing was changed. */
class InvalidBackupException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Backup file format: one JSON object with `app`, `formatVersion` and one array per table.
 * Version 1 (release 1) has no `budgets`; version 2 adds them; version 3 adds `debts` and
 * `debtPayments`; version 4 adds `savingsGoals` and `savingsMoves`; version 5 adds `wallets` and a
 * `walletId` on every entry. All can be read; missing tables come back empty, and a file older than
 * version 5 gets the "Tiền mặt" wallet holding all its entries. Version 6 adds `transfers`. Version 7 adds
 * `creditLimit`, `statementDay` and `dueDay` to credit card wallets (left out for other wallets). Version 8
 * adds `fromMonth` (yyyyMM, 0 = every month) to budgets, allows amount 0 (limit ended) and the overall
 * limit `ALL_EXPENSES`; older budgets apply to every month. Version 9 adds an optional `walletId` to budgets
 * (left out for limits on every wallet). Version 10 adds `rollover` to budgets (false when missing).
 * Version 11 adds `period` to budgets (WEEK, MONTH, QUARTER or YEAR; MONTH when missing). Version 12 adds an optional
 * `icon` to categories (left out when the user picked none); a missing or unknown icon reads as none. Version 13 adds
 * an optional `payeeKey` to entries (left out when they weren't made from a QR code). Version 14 adds an optional
 * `leftEpochDay` to members (left out while they take part) and `kind` to group expenses (EXPENSE, INCOME or SHARE_OUT;
 * EXPENSE when missing), and allows the signed amounts those kinds and payouts need; older files hold none below 0.
 * [decode] checks the whole file (shape, enum values, references, signs) before anything is written.
 */
@Suppress("TooManyFunctions") // One encoder and one decoder per table.
object BackupSerializer {
    const val APP = "FundMate"
    const val FORMAT_VERSION = 14
    private const val FIRST_VERSION = 1
    private const val BUDGETS_VERSION = 2
    private const val DEBTS_VERSION = 3
    private const val SAVINGS_VERSION = 4
    private const val WALLETS_VERSION = 5
    private const val TRANSFERS_VERSION = 6
    private const val BUDGET_MONTHS_VERSION = 8
    private const val SIGNED_AMOUNTS_VERSION = 14
    private const val INDENT = 2

    fun encode(data: BackupData, exportedAt: Long): String = JSONObject()
        .put("app", APP)
        .put("formatVersion", FORMAT_VERSION)
        .put("exportedAt", exportedAt)
        .put("categories", data.categories.toJson { it.toJson() })
        .put("transactions", data.transactions.toJson { it.toJson() })
        .put("groups", data.groups.toJson { it.toJson() })
        .put("members", data.members.toJson { it.toJson() })
        .put("contributions", data.contributions.toJson { it.toJson() })
        .put("groupExpenses", data.groupExpenses.toJson { it.toJson() })
        .put("expenseShares", data.expenseShares.toJson { it.toJson() })
        .put("guestPayments", data.guestPayments.toJson { it.toJson() })
        .put("budgets", data.budgets.toJson { it.toJson() })
        .put("debts", data.debts.toJson { it.toJson() })
        .put("debtPayments", data.debtPayments.toJson { it.toJson() })
        .put("savingsGoals", data.savingsGoals.toJson { it.toJson() })
        .put("savingsMoves", data.savingsMoves.toJson { it.toJson() })
        .put("wallets", data.wallets.toJson { it.toJson() })
        .put("transfers", data.transfers.toJson { it.toJson() })
        .toString(INDENT)

    fun decode(text: String): BackupData {
        val data = try {
            val root = JSONObject(text)
            if (root.optString("app") != APP) invalid("Not a FundMate backup")
            val version = root.optInt("formatVersion", -1)
            if (version !in FIRST_VERSION..FORMAT_VERSION) invalid("Unsupported format version $version")
            BackupData(
                categories = root.list("categories") { it.toCategory() },
                transactions = root.list("transactions") { it.toTransaction(version) },
                groups = root.list("groups") { it.toGroup() },
                members = root.list("members") { it.toMember() },
                contributions = root.list("contributions") { it.toContribution(version) },
                groupExpenses = root.list("groupExpenses") { it.toGroupExpense(version) },
                expenseShares = root.list("expenseShares") { it.toExpenseShare(version) },
                guestPayments = root.list("guestPayments") { it.toGuestPayment() },
                budgets = root.listSince(version, BUDGETS_VERSION, "budgets") { it.toBudget(version) },
                debts = root.listSince(version, DEBTS_VERSION, "debts") { it.toDebt() },
                debtPayments = root.listSince(version, DEBTS_VERSION, "debtPayments") { it.toDebtPayment() },
                savingsGoals = root.listSince(version, SAVINGS_VERSION, "savingsGoals") { it.toSavingsGoal() },
                savingsMoves = root.listSince(version, SAVINGS_VERSION, "savingsMoves") { it.toSavingsMove() },
                wallets = if (version < WALLETS_VERSION) {
                    listOf(defaultWallet())
                } else {
                    root.list("wallets") { it.toWallet() }
                },
                transfers = root.listSince(version, TRANSFERS_VERSION, "transfers") { it.toTransfer() }
            )
        } catch (e: JSONException) {
            invalid("Malformed backup: ${e.message}", e)
        } catch (e: IllegalArgumentException) {
            invalid("Invalid value: ${e.message}", e)
        }
        checkCategories(data)
        checkWallets(data)
        checkGroupEntries(data)
        return data
    }

    /**
     * I never leave a group. Each [GroupExpenseKind] stands for one sign and one kind of payer; its shares are 0 or on
     * the same side.
     */
    private fun checkGroupEntries(data: BackupData) {
        if (data.members.any { it.isMe && it.leftEpochDay != null }) invalid("I cannot have left a group")
        data.groupExpenses.forEach {
            val valid = when (GroupExpenseKind.valueOf(it.kind)) {
                GroupExpenseKind.EXPENSE -> it.amount >= 0
                GroupExpenseKind.INCOME -> it.amount < 0 && it.paidByMemberId == null
                GroupExpenseKind.SHARE_OUT -> it.amount != 0L && it.paidByMemberId != null
            }
            if (!valid) invalid("Group expense ${it.id} is not a valid ${it.kind}")
        }
        val expenses = data.groupExpenses.associateBy { it.id }
        data.expenseShares.forEach {
            val expense = expenses[it.expenseId] ?: invalid("Share of unknown expense ${it.expenseId}")
            val sameSide = if (expense.amount < 0) it.shareAmount <= 0 else it.shareAmount >= 0
            if (!sameSide) invalid("Share of ${expense.id} has the wrong sign")
        }
    }

    private fun checkWallets(data: BackupData) {
        if (data.wallets.none { !it.archived }) invalid("No wallet that is not archived")
        val ids = data.wallets.map { it.id }.toSet()
        data.transactions.forEach {
            if (it.walletId !in ids) invalid("Entry ${it.id} has unknown wallet ${it.walletId}")
        }
        data.transfers.forEach {
            if (it.fromWalletId !in ids || it.toWalletId !in ids) invalid("Transfer ${it.id} has an unknown wallet")
            if (it.fromWalletId == it.toWalletId || it.amount <= 0) invalid("Transfer ${it.id} is not valid")
        }
        data.budgets.forEach {
            if (it.walletId != null && it.walletId !in ids) invalid("Budget ${it.id} has unknown wallet ${it.walletId}")
        }
    }

    private fun defaultWallet() = WalletEntity(
        id = Wallet.DEFAULT_ID,
        name = Wallet.DEFAULT_NAME,
        type = WalletType.CASH.name,
        initialBalance = 0,
        excludeFromTotal = false,
        archived = false,
        sortOrder = 0,
        createdAt = 0,
        updatedAt = 0
    )

    private fun checkCategories(data: BackupData) {
        val types = DefaultCategory.entries.associate { it.name to it.type.name } +
            data.categories.associate { it.id to it.type }
        data.transactions.forEach {
            if (types[it.category] != it.type) invalid("Entry ${it.id} has unknown category ${it.category}")
        }
        data.budgets.forEach {
            val known = it.categoryId == Budget.ALL_EXPENSES_ID || types[it.categoryId] == TransactionType.EXPENSE.name
            if (!known) invalid("Budget for unknown ${it.categoryId}")
        }
    }

    private fun invalid(message: String, cause: Throwable? = null): Nothing =
        throw InvalidBackupException(message, cause)

    private fun <T> List<T>.toJson(map: (T) -> JSONObject) = JSONArray().also { array ->
        forEach { array.put(map(it)) }
    }

    private fun <T> JSONObject.list(key: String, map: (JSONObject) -> T): List<T> {
        val array = getJSONArray(key)
        return (0 until array.length()).map { map(array.getJSONObject(it)) }
    }

    /** The table [key], which files older than [since] do not have. */
    private fun <T> JSONObject.listSince(version: Int, since: Int, key: String, map: (JSONObject) -> T): List<T> =
        if (version < since) emptyList() else list(key, map)

    private fun JSONObject.nullableString(key: String): String? = if (isNull(key)) null else getString(key)

    private fun JSONObject.amount(key: String): Long = getLong(key).also { require(it >= 0) { "$key < 0" } }

    /** An amount that newer files may hold below 0. */
    private fun JSONObject.signedAmount(version: Int): Long =
        if (version < SIGNED_AMOUNTS_VERSION) amount("amount") else getLong("amount")

    private fun transactionType(value: String) = TransactionType.valueOf(value).name

    private fun CategoryEntity.toJson() = JSONObject()
        .put("id", id).put("type", type).put("name", name).put("createdAt", createdAt)
        .also { json -> icon?.let { json.put("icon", it) } }

    private fun JSONObject.toCategory() = CategoryEntity(
        id = getString("id"),
        type = transactionType(getString("type")),
        name = getString("name").also { require(it.isNotBlank()) { "blank category name" } },
        createdAt = getLong("createdAt"),
        // An icon this version does not know (from a newer app) falls back to the default one.
        icon = CategoryIcon.fromKey(optString("icon").ifEmpty { null })?.name
    )

    private fun BudgetEntity.toJson() = JSONObject()
        .put("categoryId", categoryId).put("fromMonth", fromMonth).put("amount", amount).put("updatedAt", updatedAt)
        .put("rollover", rollover).put("period", period)
        .also { json -> walletId?.let { json.put("walletId", it) } }

    /** Before version 8 a budget had no month (it applied to every month) and could not be 0. */
    private fun JSONObject.toBudget(version: Int): BudgetEntity {
        val withMonths = version >= BUDGET_MONTHS_VERSION
        val amount = getLong("amount").also { require(if (withMonths) it >= 0 else it > 0) { "budget amount" } }
        val fromMonth = if (withMonths) getInt("fromMonth").also { require(it >= 0) { "fromMonth < 0" } } else 0
        val walletId = if (has("walletId")) nullableString("walletId") else null
        val rollover = optBoolean("rollover", false)
        val period = BudgetPeriodKind.valueOf(optString("period", BudgetEntity.MONTH)).name
        return BudgetEntity.of(
            getString("categoryId"),
            fromMonth,
            amount,
            getLong("updatedAt"),
            walletId,
            rollover,
            period
        )
    }

    private fun DebtEntity.toJson() = JSONObject()
        .put("id", id).put("person", person).put("direction", direction).put("amount", amount)
        .put("epochDay", epochDay).put("note", note).put("createdAt", createdAt).put("updatedAt", updatedAt)

    private fun JSONObject.toDebt() = DebtEntity(
        id = getString("id"),
        person = getString("person").also { require(it.isNotBlank()) { "blank person" } },
        direction = DebtDirection.valueOf(getString("direction")).name,
        amount = getLong("amount").also { require(it > 0) { "debt <= 0" } },
        epochDay = getLong("epochDay"),
        note = getString("note"),
        createdAt = getLong("createdAt"),
        updatedAt = getLong("updatedAt")
    )

    private fun DebtPaymentEntity.toJson() = JSONObject()
        .put("id", id).put("debtId", debtId).put("amount", amount).put("epochDay", epochDay).put("createdAt", createdAt)

    private fun JSONObject.toDebtPayment() = DebtPaymentEntity(
        id = getString("id"),
        debtId = getString("debtId"),
        amount = getLong("amount").also { require(it > 0) { "payment <= 0" } },
        epochDay = getLong("epochDay"),
        createdAt = getLong("createdAt")
    )

    private fun SavingsGoalEntity.toJson() = JSONObject()
        .put("id", id).put("name", name).put("target", target).put("createdAt", createdAt).put("updatedAt", updatedAt)

    private fun JSONObject.toSavingsGoal() = SavingsGoalEntity(
        id = getString("id"),
        name = getString("name").also { require(it.isNotBlank()) { "blank goal name" } },
        target = getLong("target").also { require(it > 0) { "target <= 0" } },
        createdAt = getLong("createdAt"),
        updatedAt = getLong("updatedAt")
    )

    private fun SavingsMoveEntity.toJson() = JSONObject()
        .put("id", id).put("goalId", goalId).put("amount", amount).put("epochDay", epochDay).put("createdAt", createdAt)

    private fun JSONObject.toSavingsMove() = SavingsMoveEntity(
        id = getString("id"),
        goalId = getString("goalId"),
        amount = getLong("amount").also { require(it != 0L) { "empty move" } },
        epochDay = getLong("epochDay"),
        createdAt = getLong("createdAt")
    )

    private fun TransactionEntity.toJson() = JSONObject()
        .put("id", id).put("type", type).put("amount", amount).put("category", category).put("note", note)
        .put("epochDay", epochDay).put("sourceContributionId", sourceContributionId ?: JSONObject.NULL)
        .put("walletId", walletId).put("createdAt", createdAt).put("updatedAt", updatedAt)
        .also { json -> payeeKey?.let { json.put("payeeKey", it) } }

    private fun JSONObject.toTransaction(version: Int) = TransactionEntity(
        id = getString("id"),
        type = transactionType(getString("type")),
        amount = amount("amount"),
        category = getString("category"),
        note = getString("note"),
        epochDay = getLong("epochDay"),
        sourceContributionId = nullableString("sourceContributionId"),
        walletId = if (version < WALLETS_VERSION) Wallet.DEFAULT_ID else getString("walletId"),
        createdAt = getLong("createdAt"),
        updatedAt = getLong("updatedAt"),
        payeeKey = optString("payeeKey").ifEmpty { null }
    )

    private fun GroupEntity.toJson() = JSONObject()
        .put("id", id).put("name", name).put("createdAt", createdAt).put("updatedAt", updatedAt)

    private fun JSONObject.toGroup() =
        GroupEntity(getString("id"), getString("name"), getLong("createdAt"), getLong("updatedAt"))

    private fun MemberEntity.toJson() = JSONObject()
        .put("id", id).put("groupId", groupId).put("name", name).put("role", role).put("isMe", isMe)
        .put("position", position).put("createdAt", createdAt).put("updatedAt", updatedAt)
        .also { json -> leftEpochDay?.let { json.put("leftEpochDay", it) } }

    private fun JSONObject.toMember() = MemberEntity(
        id = getString("id"),
        groupId = getString("groupId"),
        name = getString("name"),
        role = MemberRole.valueOf(getString("role")).name,
        isMe = getBoolean("isMe"),
        position = getInt("position"),
        createdAt = getLong("createdAt"),
        updatedAt = getLong("updatedAt"),
        leftEpochDay = if (has("leftEpochDay")) getLong("leftEpochDay") else null
    )

    private fun ContributionEntity.toJson() = JSONObject()
        .put("id", id).put("groupId", groupId).put("memberId", memberId).put("amount", amount)
        .put("epochDay", epochDay).put("note", note).put("createdAt", createdAt).put("updatedAt", updatedAt)

    private fun JSONObject.toContribution(version: Int) = ContributionEntity(
        id = getString("id"),
        groupId = getString("groupId"),
        memberId = getString("memberId"),
        amount = signedAmount(version),
        epochDay = getLong("epochDay"),
        note = getString("note"),
        createdAt = getLong("createdAt"),
        updatedAt = getLong("updatedAt")
    )

    private fun GroupExpenseEntity.toJson() = JSONObject()
        .put("id", id).put("groupId", groupId).put("title", title).put("amount", amount)
        .put("paidByMemberId", paidByMemberId ?: JSONObject.NULL).put("epochDay", epochDay).put("note", note)
        .put("createdAt", createdAt).put("updatedAt", updatedAt).put("kind", kind)

    private fun JSONObject.toGroupExpense(version: Int) = GroupExpenseEntity(
        id = getString("id"),
        groupId = getString("groupId"),
        title = getString("title"),
        amount = signedAmount(version),
        paidByMemberId = nullableString("paidByMemberId"),
        epochDay = getLong("epochDay"),
        note = getString("note"),
        createdAt = getLong("createdAt"),
        updatedAt = getLong("updatedAt"),
        kind = GroupExpenseKind.valueOf(optString("kind", GroupExpenseKind.EXPENSE.name)).name
    )

    private fun ExpenseShareEntity.toJson() = JSONObject()
        .put("expenseId", expenseId).put("memberId", memberId).put("position", position).put("amount", shareAmount)

    private fun JSONObject.toExpenseShare(version: Int) =
        ExpenseShareEntity(getString("expenseId"), getString("memberId"), getInt("position"), signedAmount(version))

    private fun GuestPaymentEntity.toJson() = JSONObject()
        .put("expenseId", expenseId).put("position", position).put("name", name).put("amount", amount)

    private fun JSONObject.toGuestPayment() =
        GuestPaymentEntity(getString("expenseId"), getInt("position"), getString("name"), amount("amount"))

    private fun WalletEntity.toJson() = JSONObject()
        .put("id", id).put("name", name).put("type", type).put("initialBalance", initialBalance)
        .put("excludeFromTotal", excludeFromTotal).put("archived", archived).put("sortOrder", sortOrder)
        .put("createdAt", createdAt).put("updatedAt", updatedAt)
        .apply {
            creditLimit?.let { put("creditLimit", it) }
            statementDay?.let { put("statementDay", it) }
            dueDay?.let { put("dueDay", it) }
        }

    private fun JSONObject.toWallet() = WalletEntity(
        id = getString("id"),
        name = getString("name").also { require(it.isNotBlank()) { "Wallet name is blank" } },
        type = WalletType.valueOf(getString("type")).name,
        initialBalance = getLong("initialBalance"),
        excludeFromTotal = getBoolean("excludeFromTotal"),
        archived = getBoolean("archived"),
        sortOrder = getInt("sortOrder"),
        createdAt = getLong("createdAt"),
        updatedAt = getLong("updatedAt"),
        creditLimit = if (has("creditLimit")) getLong("creditLimit") else null,
        statementDay = if (has("statementDay")) getInt("statementDay") else null,
        dueDay = if (has("dueDay")) getInt("dueDay") else null
    ).also { wallet ->
        val limit = wallet.creditLimit
        val statementDay = wallet.statementDay
        val dueDay = wallet.dueDay
        if (wallet.type == WalletType.CREDIT_CARD.name) {
            val valid = limit != null && statementDay != null && dueDay != null &&
                CreditCardTerms(limit, statementDay, dueDay).isValid
            require(valid) { "Credit card ${wallet.id} has a missing or invalid limit or day" }
        } else {
            require(limit == null && statementDay == null && dueDay == null) { "Wallet ${wallet.id} is not a card" }
        }
    }

    private fun TransferEntity.toJson() = JSONObject()
        .put("id", id).put("fromWalletId", fromWalletId).put("toWalletId", toWalletId).put("amount", amount)
        .put("epochDay", epochDay).put("note", note).put("createdAt", createdAt).put("updatedAt", updatedAt)

    private fun JSONObject.toTransfer() = TransferEntity(
        id = getString("id"),
        fromWalletId = getString("fromWalletId"),
        toWalletId = getString("toWalletId"),
        amount = amount("amount"),
        epochDay = getLong("epochDay"),
        note = getString("note"),
        createdAt = getLong("createdAt"),
        updatedAt = getLong("updatedAt")
    )
}
