package com.nxv.fundmate.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "group_expenses",
    foreignKeys = [
        ForeignKey(
            entity = GroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MemberEntity::class,
            parentColumns = ["id"],
            childColumns = ["paidByMemberId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("groupId"), Index("paidByMemberId")]
)
data class GroupExpenseEntity(
    @PrimaryKey val id: String,
    val groupId: String,
    val title: String,
    val amount: Long,
    /** Null when paid from the fund. */
    val paidByMemberId: String?,
    val epochDay: Long,
    val note: String,
    val createdAt: Long,
    val updatedAt: Long,
    /** [com.nxv.fundmate.core.model.GroupExpenseKind] name. */
    @ColumnInfo(defaultValue = "EXPENSE") val kind: String = "EXPENSE"
)
