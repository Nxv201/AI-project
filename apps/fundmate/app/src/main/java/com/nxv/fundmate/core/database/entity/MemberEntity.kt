package com.nxv.fundmate.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "members",
    foreignKeys = [
        ForeignKey(
            entity = GroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("groupId")]
)
data class MemberEntity(
    @PrimaryKey val id: String,
    val groupId: String,
    val name: String,
    /** [com.nxv.fundmate.core.model.MemberRole] name. */
    val role: String,
    val isMe: Boolean,
    val position: Int,
    val createdAt: Long,
    val updatedAt: Long,
    /** The day they left; null while they take part. */
    val leftEpochDay: Long? = null
)
