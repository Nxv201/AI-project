package com.nxv.fundmate.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "contributions",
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
            childColumns = ["memberId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("groupId"), Index("memberId")]
)
data class ContributionEntity(
    @PrimaryKey val id: String,
    val groupId: String,
    val memberId: String,
    val amount: Long,
    val epochDay: Long,
    val note: String,
    val createdAt: Long,
    val updatedAt: Long
)
