package com.nxv.fundmate.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Monthly limit for one expense category ([categoryId] is a `DefaultCategory` name or a `categories.id`). */
@Entity(tableName = "budgets")
data class BudgetEntity(@PrimaryKey val categoryId: String, val amount: Long, val updatedAt: Long)
