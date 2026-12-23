package com.nxv.fundmate.core.data

import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.dao.defaultWalletId
import com.nxv.fundmate.core.database.entity.ContributionEntity
import com.nxv.fundmate.core.database.entity.MemberEntity
import com.nxv.fundmate.core.database.entity.TransactionEntity
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.PersonalEntry
import com.nxv.fundmate.core.model.TransactionType

/**
 * Makes my personal ledger agree with [contribution], which was just saved and is [member]'s. The only place that
 * writes the linked entry; call it in the transaction that saved the contribution.
 *
 * An entry that is there already is changed in place: it keeps its id, creation time and note, and may stay in a wallet
 * that was archived since. [choice] says which wallet, or that there should be no entry.
 */
internal suspend fun FundMateDatabase.syncPersonalEntry(
    contribution: ContributionEntity,
    member: MemberEntity,
    groupName: String,
    choice: PersonalEntry,
    now: Long
) {
    val linked = transactionDao().getBySource(contribution.id)
    val walletId = if (member.isMe) walletFor(choice, linked) else null
    if (walletId == null) {
        if (linked != null) transactionDao().deleteById(linked.id)
        return
    }
    transactionDao().upsert(
        linked?.copy(
            amount = contribution.amount,
            epochDay = contribution.epochDay,
            walletId = walletId,
            updatedAt = now
        )
            ?: TransactionEntity(
                id = newId(),
                type = TransactionType.EXPENSE.name,
                amount = contribution.amount,
                category = Category.GROUP_FUND.id,
                note = "Đóng quỹ $groupName",
                epochDay = contribution.epochDay,
                sourceContributionId = contribution.id,
                walletId = walletId,
                createdAt = now,
                updatedAt = now
            )
    )
}

/** Null for no entry. Money can stay in an archived wallet, but not move into one. */
private suspend fun FundMateDatabase.walletFor(choice: PersonalEntry, linked: TransactionEntity?): String? =
    when (choice) {
        PersonalEntry.None -> null

        PersonalEntry.Default -> linked?.walletId ?: walletDao().defaultWalletId()

        is PersonalEntry.InWallet -> choice.walletId.also { id ->
            val wallet = requireNotNull(walletDao().getById(id)) { "Unknown wallet $id" }
            require(!wallet.archived || id == linked?.walletId) { "Wallet $id is archived" }
        }
    }
