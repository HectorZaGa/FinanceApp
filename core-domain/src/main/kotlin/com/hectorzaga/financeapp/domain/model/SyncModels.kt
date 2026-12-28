package com.hectorzaga.financeapp.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class WorkspaceSnapshot(
    val version: Int = 1,
    val exportedAtMillis: Long,
    val workspace: Workspace,
    val members: List<WorkspaceMember>,
    val periods: List<WorkspacePeriod> = emptyList(),
    val categories: List<Category>,
    val paymentMethods: List<PaymentMethod>,
    val transactions: List<Transaction>,
    val recurringTemplates: List<RecurringTemplate>,
    val recurringOccurrences: List<RecurringOccurrence>,
    val occurrencePayments: List<OccurrencePayment>,
    val activityLogs: List<ActivityLog>
)

@Serializable
data class InviteLinkResult(
    val code: String,
    val assignedRole: WorkspaceRole,
    val joinUrl: String,
    val deepLink: String,
    val expiresAtMillis: Long,
    val revision: Int
)

@Serializable
data class RemoteInvitePreview(
    val code: String,
    val workspaceId: String,
    val workspaceName: String,
    val currency: CurrencyCode,
    val assignedRole: WorkspaceRole,
    val hostDisplayName: String,
    val expiresAtMillis: Long,
    val snapshot: WorkspaceSnapshot
)
