package com.nxv.fundmate.core.model

/** Built-in categories, stored by [name]. Never reorder-dependent: do not persist ordinals. */
enum class DefaultCategory(val type: TransactionType) {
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
}

/**
 * A ledger category. Built-in ones have [id] = [DefaultCategory.name] and no [customName]
 * (their label comes from resources); ones the user added have a random id and a [customName].
 */
data class Category(val id: String, val type: TransactionType, val customName: String? = null) {
    val default: DefaultCategory?
        get() = if (customName == null) DefaultCategory.entries.firstOrNull { it.name == id } else null

    companion object {
        const val MAX_NAME_LENGTH = 30

        fun of(default: DefaultCategory) = Category(default.name, default.type)

        val FOOD = of(DefaultCategory.FOOD)
        val GROUP_FUND = of(DefaultCategory.GROUP_FUND)
        val SALARY = of(DefaultCategory.SALARY)
        val BONUS = of(DefaultCategory.BONUS)

        val defaults: List<Category> = DefaultCategory.entries.map(::of)

        fun defaultFor(type: TransactionType): Category = when (type) {
            TransactionType.EXPENSE -> FOOD
            TransactionType.INCOME -> SALARY
        }
    }
}
