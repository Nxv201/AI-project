package com.nxv.fundmate.feature.ledger

import androidx.annotation.StringRes
import com.nxv.fundmate.R
import com.nxv.fundmate.core.model.Category

@get:StringRes
val Category.labelRes: Int
    get() = when (this) {
        Category.FOOD -> R.string.category_food
        Category.TRANSPORT -> R.string.category_transport
        Category.SHOPPING -> R.string.category_shopping
        Category.BILLS -> R.string.category_bills
        Category.ENTERTAINMENT -> R.string.category_entertainment
        Category.HEALTH -> R.string.category_health
        Category.GROUP_FUND -> R.string.category_group_fund
        Category.OTHER_EXPENSE -> R.string.category_other_expense
        Category.SALARY -> R.string.category_salary
        Category.BONUS -> R.string.category_bonus
        Category.OTHER_INCOME -> R.string.category_other_income
    }
