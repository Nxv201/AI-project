package com.nxv.fundmate.core.model

/**
 * Built-in categories, stored by [name]. Never reorder-dependent: do not persist ordinals.
 * Ones that are not [pickable] are written by the app only (balance adjustments).
 */
enum class DefaultCategory(val type: TransactionType, val pickable: Boolean = true) {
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
    OTHER_INCOME(TransactionType.INCOME),

    /** "Điều chỉnh số dư": a wallet held more than recorded. Left out of month totals and budgets. */
    ADJUSTMENT_IN(TransactionType.INCOME, pickable = false),

    /** "Điều chỉnh số dư": a wallet held less than recorded. Left out of month totals and budgets. */
    ADJUSTMENT_OUT(TransactionType.EXPENSE, pickable = false)
}

/**
 * A ledger category. Built-in ones have [id] = [DefaultCategory.name] and no [customName]
 * (their label comes from resources) and a fixed icon; ones the user added have a random id, a [customName]
 * and the [icon] they picked ([CategoryIcon.LABEL] when null).
 */
data class Category(
    val id: String,
    val type: TransactionType,
    val customName: String? = null,
    val icon: CategoryIcon? = null
) {
    val default: DefaultCategory?
        get() = if (customName == null) DefaultCategory.entries.firstOrNull { it.name == id } else null

    /** A balance adjustment: changes a wallet's balance but is neither real income nor spending. */
    val isAdjustment: Boolean get() = default?.pickable == false

    companion object {
        const val MAX_NAME_LENGTH = 30

        fun of(default: DefaultCategory) = Category(default.name, default.type)

        val FOOD = of(DefaultCategory.FOOD)
        val GROUP_FUND = of(DefaultCategory.GROUP_FUND)
        val SALARY = of(DefaultCategory.SALARY)
        val BONUS = of(DefaultCategory.BONUS)
        val ADJUSTMENT_IN = of(DefaultCategory.ADJUSTMENT_IN)
        val ADJUSTMENT_OUT = of(DefaultCategory.ADJUSTMENT_OUT)

        /** Built-in categories the user can pick. */
        val defaults: List<Category> = DefaultCategory.entries.filter { it.pickable }.map(::of)

        /** Every built-in category, adjustments included, for reading saved entries. */
        val builtIn: List<Category> = DefaultCategory.entries.map(::of)

        /** The built-in "Khác" of [type], where entries of a deleted category go. */
        fun otherFor(type: TransactionType): Category = when (type) {
            TransactionType.EXPENSE -> of(DefaultCategory.OTHER_EXPENSE)
            TransactionType.INCOME -> of(DefaultCategory.OTHER_INCOME)
        }

        fun defaultFor(type: TransactionType): Category = when (type) {
            TransactionType.EXPENSE -> FOOD
            TransactionType.INCOME -> SALARY
        }
    }
}
