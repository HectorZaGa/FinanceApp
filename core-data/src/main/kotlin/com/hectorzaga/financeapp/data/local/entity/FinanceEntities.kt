// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "workspaces")
data class WorkspaceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val currencyCode: String,
    val isShared: Boolean,
    val inviteCode: String?,
    val createdBy: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(
    tableName = "workspace_members",
    primaryKeys = ["workspaceId", "userId"],
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("workspaceId")]
)
data class WorkspaceMemberEntity(
    val workspaceId: String,
    val userId: String,
    val displayName: String,
    val role: String,
    val joinedAtMillis: Long,
    val avatarIconKey: String = "person"
)

@Entity(
    tableName = "workspace_periods",
    primaryKeys = ["workspaceId", "year", "month"],
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("workspaceId")]
)
data class WorkspacePeriodEntity(
    val workspaceId: String,
    val year: Int,
    val month: Int,
    val createdAtMillis: Long
)

@Entity(
    tableName = "categories",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("workspaceId")]
)
data class CategoryEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    val name: String,
    val description: String,
    val iconKey: String,
    val colorHex: String,
    val type: String,
    val isActive: Boolean
)

@Entity(
    tableName = "payment_methods",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("workspaceId")]
)
data class PaymentMethodEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    val name: String,
    val iconKey: String,
    val isActive: Boolean
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = PaymentMethodEntity::class,
            parentColumns = ["id"],
            childColumns = ["paymentMethodId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index("workspaceId"),
        Index("categoryId"),
        Index("paymentMethodId"),
        Index(value = ["workspaceId", "occurredOnEpochDay"]),
        Index(value = ["workspaceId", "approvalStatus"])
    ]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    val type: String,
    val description: String,
    val amountCents: Long,
    val occurredOnEpochDay: Long,
    val categoryId: String,
    val paymentMethodId: String,
    val isBilled: Boolean = false,
    val notes: String,
    val recurringOccurrenceId: String?,
    val createdBy: String,
    val createdByName: String,
    val approvalStatus: String,
    val reviewedBy: String?,
    val reviewedAtMillis: Long?,
    val rejectionReason: String?,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(
    tableName = "recurring_templates",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("workspaceId"), Index("categoryId")]
)
data class RecurringTemplateEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    val type: String,
    val name: String,
    val description: String,
    val expectedAmountCents: Long,
    val categoryId: String,
    val frequency: String,
    val customIntervalDays: Int?,
    val startDateEpochDay: Long,
    val endDateEpochDay: Long?,
    val dueDayOfMonth: Int,
    val secondDueDayOfMonth: Int? = null,
    val lateFeeCents: Long = 0L,
    val responsibleUserId: String?,
    val isActive: Boolean,
    val notes: String,
    val createdBy: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(
    tableName = "recurring_occurrences",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = RecurringTemplateEntity::class,
            parentColumns = ["id"],
            childColumns = ["templateId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("workspaceId"),
        Index("templateId"),
        Index(value = ["templateId", "periodKey"], unique = true)
    ]
)
data class RecurringOccurrenceEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    val templateId: String,
    val periodKey: String,
    val titleSnapshot: String,
    val expectedAmountCents: Long,
    val paidAmountCents: Long,
    val dueDateEpochDay: Long,
    val categoryId: String,
    val responsibleUserId: String?,
    val status: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(
    tableName = "occurrence_payments",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = RecurringOccurrenceEntity::class,
            parentColumns = ["id"],
            childColumns = ["occurrenceId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index("workspaceId"),
        Index("occurrenceId"),
        Index(value = ["transactionId"], unique = true)
    ]
)
data class OccurrencePaymentEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    val occurrenceId: String,
    val transactionId: String,
    val amountCents: Long,
    val lateFeeCents: Long = 0L,
    val paidOnEpochDay: Long,
    val paymentMethodId: String,
    val notes: String,
    val createdBy: String,
    val approvalStatus: String,
    val createdAtMillis: Long
)

@Entity(
    tableName = "activity_logs",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["workspaceId", "createdAtMillis"])]
)
data class ActivityLogEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    val actorId: String,
    val actorName: String,
    val entityType: String,
    val entityId: String,
    val action: String,
    val summary: String,
    val createdAtMillis: Long
)
