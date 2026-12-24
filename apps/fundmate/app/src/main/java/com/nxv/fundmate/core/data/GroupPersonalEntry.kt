package com.nxv.fundmate.core.data

import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.dao.defaultWalletId
import com.nxv.fundmate.core.database.entity.ContributionEntity
import com.nxv.fundmate.core.database.entity.MemberEntity
import com.nxv.fundmate.core.database.entity.TransactionEntity
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.TransactionType

/**
 * Makes my personal ledger agree with [contribution], which was just saved and is [member]'s. The only place that
 * writes the linked entry; call it in the transaction that saved the contribution.
 *
 * An entry that is there already keeps its id, creation time, note and wallet, even an archived one. A new one goes
 * into the default wallet.
 */
internal suspend fun FundMateDatabase.syncPersonalEntry(
    contribution: ContributionEntity,
    member: MemberEntity,
    groupName: String,
    now: Long
) {
    val linked = transactionDao().getBySource(contribution.id)
    if (!member.isMe) {
        if (linked != null) transactionDao().deleteById(linked.id)
        return
    }
    transactionDao().upsert(
        linked?.copy(amount = contribution.amount, epochDay = contribution.epochDay, updatedAt = now)
            ?: TransactionEntity(
                id = newId(),
                type = TransactionType.EXPENSE.name,
                amount = contribution.amount,
                category = Category.GROUP_FUND.id,
                note = "Đóng quỹ $groupName",
                epochDay = contribution.epochDay,
                sourceContributionId = contribution.id,
                walletId = walletDao().defaultWalletId(),
                createdAt = now,
                updatedAt = now
            )
    )
}
