package com.nxv.fundmate.core.data

import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.dao.AdvanceMove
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
 * that was archived since. [choice] says which wallet, or that there should be no entry. Nor is there one when I only
 * got back what I had paid out of pocket.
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
    val amount = if (walletId == null) 0L else bookedAmount(contribution)
    if (walletId == null || amount == 0L) {
        if (linked != null) transactionDao().deleteById(linked.id)
        return
    }
    val isPayout = contribution.amount < 0
    val category = if (isPayout) Category.otherFor(TransactionType.INCOME) else Category.GROUP_FUND
    transactionDao().upsert(
        linked?.copy(
            amount = amount,
            epochDay = contribution.epochDay,
            walletId = walletId,
            updatedAt = now
        )
            ?: TransactionEntity(
                id = newId(),
                type = category.type.name,
                amount = amount,
                category = category.id,
                note = if (isPayout) "$groupName trả lại" else "Đóng quỹ $groupName",
                epochDay = contribution.epochDay,
                sourceContributionId = contribution.id,
                walletId = walletId,
                createdAt = now,
                updatedAt = now
            )
    )
}

/**
 * What my ledger has to say about [contribution]. Paying for the group out of pocket wrote nothing there, so getting
 * that back must not either: of a payout only the rest is income. Worked out again on every save.
 */
private suspend fun FundMateDatabase.bookedAmount(contribution: ContributionEntity): Long {
    if (contribution.amount >= 0) return contribution.amount
    val openAdvance = memberDao().advanceMoves(contribution.memberId).openAdvance(beforeId = contribution.id)
    return maxOf(0L, -contribution.amount - openAdvance)
}

/**
 * What I paid out of pocket and have not got back. [beforeId]: count only what was recorded before this payout. Never
 * below 0, or getting back more than I paid once would count against what I pay later.
 */
internal fun List<AdvanceMove>.openAdvance(beforeId: String?): Long =
    takeWhile { it.id != beforeId }.fold(0L) { open, move -> maxOf(0L, open + move.delta) }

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
