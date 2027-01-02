// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.domain.repository

import com.hectorzaga.financeapp.domain.model.ActivityLog
import com.hectorzaga.financeapp.domain.model.Category
import com.hectorzaga.financeapp.domain.model.CurrencyCode
import com.hectorzaga.financeapp.domain.model.OccurrencePayment
import com.hectorzaga.financeapp.domain.model.PaymentMethod
import com.hectorzaga.financeapp.domain.model.RecurringFrequency
import com.hectorzaga.financeapp.domain.model.RecurringOccurrence
import com.hectorzaga.financeapp.domain.model.RecurringTemplate
import com.hectorzaga.financeapp.domain.model.Transaction
import com.hectorzaga.financeapp.domain.model.TransactionType
import com.hectorzaga.financeapp.domain.model.Workspace
import com.hectorzaga.financeapp.domain.model.WorkspaceMember
import com.hectorzaga.financeapp.domain.model.WorkspacePeriod
import com.hectorzaga.financeapp.domain.model.WorkspaceRole
import com.hectorzaga.financeapp.domain.model.WorkspaceSnapshot
import kotlinx.coroutines.flow.Flow

interface FinanceRepository {
    fun observeWorkspaces(): Flow<List<Workspace>>
    fun observeWorkspaceMembers(workspaceId: String): Flow<List<WorkspaceMember>>
    fun observeWorkspacePeriods(workspaceId: String): Flow<List<WorkspacePeriod>>
    fun observeCategories(workspaceId: String): Flow<List<Category>>
    fun observePaymentMethods(workspaceId: String): Flow<List<PaymentMethod>>
    fun observeTransactions(workspaceId: String): Flow<List<Transaction>>
    fun observeRecurringTemplates(workspaceId: String): Flow<List<RecurringTemplate>>
    fun observeRecurringOccurrences(workspaceId: String): Flow<List<RecurringOccurrence>>
    fun observeOccurrencePayments(workspaceId: String): Flow<List<OccurrencePayment>>
    fun observeActivityLogs(workspaceId: String, limit: Int = 30): Flow<List<ActivityLog>>

    suspend fun ensureDefaultWorkspace(
        ownerUserId: String,
        ownerName: String,
        ownerAvatarIconKey: String = "person"
    ): Workspace

    suspend fun createWorkspace(
        name: String,
        currency: CurrencyCode,
        isShared: Boolean,
        ownerUserId: String,
        ownerName: String,
        ownerAvatarIconKey: String = "person"
    ): Workspace

    suspend fun renameWorkspace(workspaceId: String, newName: String, actorId: String, actorName: String)

    suspend fun deleteWorkspace(workspaceId: String)

    // Períodos mensuales activos
    suspend fun createWorkspacePeriod(
        workspaceId: String,
        year: Int,
        month: Int,
        actorId: String,
        actorName: String
    ): WorkspacePeriod

    suspend fun ensureCurrentMonthPeriodIfInitialized(
        workspaceId: String,
        year: Int,
        month: Int
    )

    suspend fun addMember(
        workspaceId: String,
        userId: String,
        displayName: String,
        role: WorkspaceRole,
        actorId: String,
        actorName: String
    )

    suspend fun updateMemberRole(
        workspaceId: String,
        targetUserId: String,
        newRole: WorkspaceRole,
        actorId: String,
        actorName: String
    )

    suspend fun updateMemberProfile(
        workspaceId: String,
        targetUserId: String,
        newDisplayName: String,
        newAvatarIconKey: String,
        updateAllWorkspaces: Boolean,
        actorId: String,
        actorName: String
    )

    suspend fun migrateLocalUserId(
        oldUserId: String,
        newUserId: String,
        displayName: String,
        avatarIconKey: String
    )

    suspend fun removeMember(
        workspaceId: String,
        targetUserId: String,
        actorId: String,
        actorName: String
    )

    // Categorías
    suspend fun createCategory(
        workspaceId: String,
        name: String,
        description: String,
        iconKey: String,
        colorHex: String,
        type: TransactionType,
        actorId: String,
        actorName: String
    ): Category

    suspend fun updateCategory(
        categoryId: String,
        name: String,
        description: String,
        iconKey: String,
        colorHex: String,
        actorId: String,
        actorName: String
    )

    suspend fun setCategoryActive(
        categoryId: String,
        isActive: Boolean,
        actorId: String,
        actorName: String
    )

    suspend fun deleteCategoryIfUnused(
        categoryId: String,
        actorId: String,
        actorName: String
    ): Boolean

    // Métodos de pago
    suspend fun createPaymentMethod(
        workspaceId: String,
        name: String,
        iconKey: String,
        actorId: String,
        actorName: String
    ): PaymentMethod

    suspend fun updatePaymentMethod(
        paymentMethodId: String,
        name: String,
        iconKey: String,
        actorId: String,
        actorName: String
    )

    suspend fun setPaymentMethodActive(
        paymentMethodId: String,
        isActive: Boolean,
        actorId: String,
        actorName: String
    )

    suspend fun deletePaymentMethodIfUnused(
        paymentMethodId: String,
        actorId: String,
        actorName: String
    ): Boolean

    // Movimientos y aprobaciones
    suspend fun createTransaction(
        workspaceId: String,
        type: TransactionType,
        description: String,
        amountCents: Long,
        occurredOnEpochDay: Long,
        categoryId: String,
        paymentMethodId: String,
        isBilled: Boolean = false,
        notes: String,
        actorId: String,
        actorName: String,
        actorRole: WorkspaceRole
    ): Transaction

    suspend fun updateTransaction(
        transactionId: String,
        type: TransactionType,
        description: String,
        amountCents: Long,
        occurredOnEpochDay: Long,
        categoryId: String,
        paymentMethodId: String,
        isBilled: Boolean = false,
        notes: String,
        actorId: String,
        actorName: String,
        actorRole: WorkspaceRole
    )

    suspend fun deleteTransaction(
        transactionId: String,
        actorId: String,
        actorName: String,
        actorRole: WorkspaceRole
    )

    suspend fun reviewTransaction(
        transactionId: String,
        approve: Boolean,
        rejectionReason: String?,
        reviewerId: String,
        reviewerName: String
    )

    // Gastos (e ingresos) recurrentes
    suspend fun createRecurringTemplate(
        workspaceId: String,
        type: TransactionType,
        name: String,
        description: String,
        expectedAmountCents: Long,
        categoryId: String,
        frequency: RecurringFrequency,
        customIntervalDays: Int?,
        startDateEpochDay: Long,
        endDateEpochDay: Long?,
        dueDayOfMonth: Int,
        secondDueDayOfMonth: Int? = null,
        lateFeeCents: Long = 0L,
        responsibleUserId: String?,
        notes: String,
        actorId: String,
        actorName: String
    ): RecurringTemplate

    suspend fun updateRecurringTemplate(
        templateId: String,
        name: String,
        description: String,
        expectedAmountCents: Long,
        categoryId: String,
        frequency: RecurringFrequency,
        customIntervalDays: Int?,
        endDateEpochDay: Long?,
        dueDayOfMonth: Int,
        secondDueDayOfMonth: Int? = null,
        lateFeeCents: Long = 0L,
        responsibleUserId: String?,
        isActive: Boolean,
        notes: String,
        applyToPendingFromEpochDay: Long?,
        actorId: String,
        actorName: String
    )

    suspend fun setRecurringTemplateActive(
        templateId: String,
        isActive: Boolean,
        actorId: String,
        actorName: String
    )

    suspend fun ensureOccurrencesForMonth(
        workspaceId: String,
        year: Int,
        month: Int
    )

    suspend fun recordOccurrencePayment(
        occurrenceId: String,
        amountCents: Long,
        lateFeeCents: Long = 0L,
        paidOnEpochDay: Long,
        paymentMethodId: String,
        isBilled: Boolean = false,
        notes: String,
        actorId: String,
        actorName: String,
        actorRole: WorkspaceRole
    ): OccurrencePayment

    suspend fun setOccurrenceCancelled(
        occurrenceId: String,
        cancelled: Boolean,
        actorId: String,
        actorName: String
    )

    suspend fun voidOccurrencePayment(
        paymentId: String,
        actorId: String,
        actorName: String
    )

    // Respaldo y sincronización remota
    suspend fun exportWorkspaceSnapshot(workspaceId: String): WorkspaceSnapshot?

    suspend fun linkWorkspaceInviteCode(
        workspaceId: String,
        inviteCode: String,
        actorId: String,
        actorName: String
    )

    suspend fun importOrMergeWorkspaceSnapshot(
        snapshot: WorkspaceSnapshot,
        localUserId: String,
        localDisplayName: String,
        localAvatarIconKey: String = "person",
        assignedRoleIfJoining: WorkspaceRole? = null,
        remoteInviteCode: String? = null,
        isJoiningViaInvite: Boolean = false
    ): Workspace
}
