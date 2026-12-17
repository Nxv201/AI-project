package com.nxv.fundmate.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "fund_groups")
data class GroupEntity(@PrimaryKey val id: String, val name: String, val createdAt: Long, val updatedAt: Long)
