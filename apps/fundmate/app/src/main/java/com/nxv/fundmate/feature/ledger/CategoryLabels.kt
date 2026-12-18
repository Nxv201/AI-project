package com.nxv.fundmate.feature.ledger

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.nxv.fundmate.R
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.DefaultCategory

@get:StringRes
val DefaultCategory.labelRes: Int
    get() = when (this) {
        DefaultCategory.FOOD -> R.string.category_food
        DefaultCategory.TRANSPORT -> R.string.category_transport
        DefaultCategory.SHOPPING -> R.string.category_shopping
        DefaultCategory.BILLS -> R.string.category_bills
        DefaultCategory.ENTERTAINMENT -> R.string.category_entertainment
        DefaultCategory.HEALTH -> R.string.category_health
        DefaultCategory.GROUP_FUND -> R.string.category_group_fund
        DefaultCategory.OTHER_EXPENSE -> R.string.category_other_expense
        DefaultCategory.SALARY -> R.string.category_salary
        DefaultCategory.BONUS -> R.string.category_bonus
        DefaultCategory.OTHER_INCOME -> R.string.category_other_income
        DefaultCategory.ADJUSTMENT_IN, DefaultCategory.ADJUSTMENT_OUT -> R.string.category_adjustment
    }

/** What the user sees for [category]: the built-in label, or the name they typed. */
@Composable
fun categoryLabel(category: Category): String =
    category.default?.let { stringResource(it.labelRes) } ?: category.customName ?: category.id
