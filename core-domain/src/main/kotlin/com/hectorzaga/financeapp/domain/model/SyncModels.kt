// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class WorkspaceSnapshot(
    val backupType: String = "workspace",
    val version: Int = 2,
    val exportedAtMillis: Long,
    val ownerProfile: LocalUserProfile? = null,
    val workspace: Workspace,
    val members: List<WorkspaceMember>,
    val removedMemberIds: List<String> = emptyList(),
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
data class AccountBackupSnapshot(
    val backupType: String = "account",
    val version: Int = 1,
    val exportedAtMillis: Long,
    val profile: LocalUserProfile,
    val themePreferences: AppThemePreferences = AppThemePreferences(),
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
    val workerBaseUrl: String = "",
    val activeWorkspaceId: String? = null,
    val workspaces: List<WorkspaceSnapshot>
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
