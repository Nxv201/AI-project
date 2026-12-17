package com.nxv.fundmate.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A category the user added. Built-in categories are not stored; see `DefaultCategory`. */
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    /** [com.nxv.fundmate.core.model.TransactionType] name. */
    val type: String,
    val name: String,
    val createdAt: Long
)
