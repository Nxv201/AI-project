package com.nxv.fundmate.core.model

/** Fixed categories, stored by [name]. Never reorder-dependent: do not persist ordinals. */
enum class Category(val type: TransactionType) {
    FOOD(TransactionType.EXPENSE),
    TRANSPORT(TransactionType.EXPENSE),
    SHOPPING(TransactionType.EXPENSE),
    BILLS(TransactionType.EXPENSE),
    ENTERTAINMENT(TransactionType.EXPENSE),
    HEALTH(TransactionType.EXPENSE),
    GROUP_FUND(TransactionType.EXPENSE),
    OTHER_EXPENSE(TransactionType.EXPENSE),
    SALARY(TransactionType.INCOME),
    BONUS(TransactionType.INCOME),
    OTHER_INCOME(TransactionType.INCOME)
    ;

    companion object {
        fun forType(type: TransactionType): List<Category> = entries.filter { it.type == type }

        fun defaultFor(type: TransactionType): Category = when (type) {
            TransactionType.EXPENSE -> FOOD
            TransactionType.INCOME -> SALARY
        }
    }
}
