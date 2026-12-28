package com.hectorzaga.financeapp.domain.repository

import com.hectorzaga.financeapp.domain.model.ActivityLog
import com.hectorzaga.financeapp.domain.model.Category
import com.hectorzaga.financeapp.domain.model.CurrencyCode
import com.hectorzaga.financeapp.domain.model.PaymentMethod
import com.hectorzaga.financeapp.domain.model.Transaction
import com.hectorzaga.financeapp.domain.model.TransactionType
import com.hectorzaga.financeapp.domain.model.Workspace
import com.hectorzaga.financeapp.domain.model.WorkspaceMember
import com.hectorzaga.financeapp.domain.model.WorkspaceRole
import kotlinx.coroutines.flow.Flow

interface FinanceRepository {
    fun observeWorkspaces(): Flow<List<Workspace>>
    fun observeWorkspaceMembers(workspaceId: String): Flow<List<WorkspaceMember>>
    fun observeCategories(workspaceId: String): Flow<List<Category>>
    fun observePaymentMethods(workspaceId: String): Flow<List<PaymentMethod>>
    fun observeTransactions(workspaceId: String): Flow<List<Transaction>>
    fun observeActivityLogs(workspaceId: String, limit: Int = 30): Flow<List<ActivityLog>>

    suspend fun ensureDefaultWorkspace(ownerUserId: String, ownerName: String): Workspace

    suspend fun createWorkspace(
        name: String,
        currency: CurrencyCode,
        isShared: Boolean,
        ownerUserId: String,
        ownerName: String
    ): Workspace

    suspend fun renameWorkspace(workspaceId: String, newName: String, actorId: String, actorName: String)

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
}
