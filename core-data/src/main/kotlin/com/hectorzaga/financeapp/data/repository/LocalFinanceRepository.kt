package com.hectorzaga.financeapp.data.repository

import androidx.room.withTransaction
import com.hectorzaga.financeapp.data.local.FinanceDatabase
import com.hectorzaga.financeapp.data.local.entity.ActivityLogEntity
import com.hectorzaga.financeapp.data.local.entity.CategoryEntity
import com.hectorzaga.financeapp.data.local.entity.PaymentMethodEntity
import com.hectorzaga.financeapp.data.local.entity.TransactionEntity
import com.hectorzaga.financeapp.data.local.entity.WorkspaceEntity
import com.hectorzaga.financeapp.data.local.entity.WorkspaceMemberEntity
import com.hectorzaga.financeapp.domain.model.ActivityLog
import com.hectorzaga.financeapp.domain.model.ApprovalStatus
import com.hectorzaga.financeapp.domain.model.Category
import com.hectorzaga.financeapp.domain.model.CurrencyCode
import com.hectorzaga.financeapp.domain.model.PaymentMethod
import com.hectorzaga.financeapp.domain.model.Transaction
import com.hectorzaga.financeapp.domain.model.TransactionType
import com.hectorzaga.financeapp.domain.model.Workspace
import com.hectorzaga.financeapp.domain.model.WorkspaceMember
import com.hectorzaga.financeapp.domain.model.WorkspaceRole
import com.hectorzaga.financeapp.domain.repository.FinanceRepository
import com.hectorzaga.financeapp.domain.rules.FinanceRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class LocalFinanceRepository(
    private val database: FinanceDatabase
) : FinanceRepository {

    private val dao = database.financeDao()

    override fun observeWorkspaces(): Flow<List<Workspace>> =
        dao.observeWorkspaces().map { list -> list.map { it.toDomain() } }

    override fun observeWorkspaceMembers(workspaceId: String): Flow<List<WorkspaceMember>> =
        dao.observeMembers(workspaceId).map { list -> list.map { it.toDomain() } }

    override fun observeCategories(workspaceId: String): Flow<List<Category>> =
        dao.observeCategories(workspaceId).map { list -> list.map { it.toDomain() } }

    override fun observePaymentMethods(workspaceId: String): Flow<List<PaymentMethod>> =
        dao.observePaymentMethods(workspaceId).map { list -> list.map { it.toDomain() } }

    override fun observeTransactions(workspaceId: String): Flow<List<Transaction>> =
        dao.observeTransactions(workspaceId).map { list -> list.map { it.toDomain() } }

    override fun observeActivityLogs(workspaceId: String, limit: Int): Flow<List<ActivityLog>> =
        dao.observeActivityLogs(workspaceId, limit).map { list -> list.map { it.toDomain() } }

    override suspend fun ensureDefaultWorkspace(ownerUserId: String, ownerName: String): Workspace {
        val existing = dao.getFirstWorkspace()
        if (existing != null) return existing.toDomain()
        return createWorkspace(
            name = "Personal",
            currency = CurrencyCode.PEN,
            isShared = false,
            ownerUserId = ownerUserId,
            ownerName = ownerName
        )
    }

    override suspend fun createWorkspace(
        name: String,
        currency: CurrencyCode,
        isShared: Boolean,
        ownerUserId: String,
        ownerName: String
    ): Workspace {
        val trimmedName = name.trim().ifEmpty { "Espacio financiero" }
        val now = System.currentTimeMillis()
        val workspaceId = UUID.randomUUID().toString()
        val inviteCode = if (isShared) generateShortInviteCode() else null

        val workspaceEntity = WorkspaceEntity(
            id = workspaceId,
            name = trimmedName,
            currencyCode = currency.name,
            isShared = isShared,
            inviteCode = inviteCode,
            createdBy = ownerUserId,
            createdAtMillis = now,
            updatedAtMillis = now
        )

        database.withTransaction {
            dao.insertWorkspace(workspaceEntity)
            dao.insertMember(
                WorkspaceMemberEntity(
                    workspaceId = workspaceId,
                    userId = ownerUserId,
                    displayName = ownerName,
                    role = WorkspaceRole.ADMIN.name,
                    joinedAtMillis = now
                )
            )
            dao.insertCategories(defaultCategories(workspaceId))
            dao.insertPaymentMethods(defaultPaymentMethods(workspaceId))
            dao.insertActivityLog(
                ActivityLogEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = workspaceId,
                    actorId = ownerUserId,
                    actorName = ownerName,
                    entityType = "workspace",
                    entityId = workspaceId,
                    action = "created",
                    summary = "Creó el espacio \"$trimmedName\" (${currency.name})",
                    createdAtMillis = now
                )
            )
        }
        return workspaceEntity.toDomain()
    }

    override suspend fun renameWorkspace(
        workspaceId: String,
        newName: String,
        actorId: String,
        actorName: String
    ) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        val now = System.currentTimeMillis()
        database.withTransaction {
            dao.updateWorkspaceName(workspaceId, trimmed, now)
            dao.insertActivityLog(
                ActivityLogEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = workspaceId,
                    actorId = actorId,
                    actorName = actorName,
                    entityType = "workspace",
                    entityId = workspaceId,
                    action = "renamed",
                    summary = "Renombró el espacio a \"$trimmed\"",
                    createdAtMillis = now
                )
            )
        }
    }

    override suspend fun addMember(
        workspaceId: String,
        userId: String,
        displayName: String,
        role: WorkspaceRole,
        actorId: String,
        actorName: String
    ) {
        val trimmed = displayName.trim().ifEmpty { "Miembro" }
        val now = System.currentTimeMillis()
        database.withTransaction {
            dao.insertMember(
                WorkspaceMemberEntity(
                    workspaceId = workspaceId,
                    userId = userId,
                    displayName = trimmed,
                    role = role.name,
                    joinedAtMillis = now
                )
            )
            if (dao.countMembers(workspaceId) > 1) {
                dao.updateWorkspaceSharedFlag(workspaceId, isShared = true, updatedAt = now)
            }
            dao.insertActivityLog(
                ActivityLogEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = workspaceId,
                    actorId = actorId,
                    actorName = actorName,
                    entityType = "member",
                    entityId = userId,
                    action = "added",
                    summary = "Agregó a $trimmed como ${roleLabel(role)}",
                    createdAtMillis = now
                )
            )
        }
    }

    override suspend fun updateMemberRole(
        workspaceId: String,
        targetUserId: String,
        newRole: WorkspaceRole,
        actorId: String,
        actorName: String
    ) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            dao.updateMemberRole(workspaceId, targetUserId, newRole.name)
            dao.insertActivityLog(
                ActivityLogEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = workspaceId,
                    actorId = actorId,
                    actorName = actorName,
                    entityType = "member",
                    entityId = targetUserId,
                    action = "role_changed",
                    summary = "Cambió un rol a ${roleLabel(newRole)}",
                    createdAtMillis = now
                )
            )
        }
    }

    override suspend fun removeMember(
        workspaceId: String,
        targetUserId: String,
        actorId: String,
        actorName: String
    ) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            dao.deleteMember(workspaceId, targetUserId)
            dao.insertActivityLog(
                ActivityLogEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = workspaceId,
                    actorId = actorId,
                    actorName = actorName,
                    entityType = "member",
                    entityId = targetUserId,
                    action = "removed",
                    summary = "Eliminó a un miembro del espacio",
                    createdAtMillis = now
                )
            )
        }
    }

    override suspend fun createTransaction(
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
    ): Transaction {
        FinanceRules.requirePositiveAmountCents(amountCents)
        val initialStatus = FinanceRules.resolveInitialApprovalStatus(actorRole)
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val entity = TransactionEntity(
            id = id,
            workspaceId = workspaceId,
            type = type.name,
            description = description.trim(),
            amountCents = amountCents,
            occurredOnEpochDay = occurredOnEpochDay,
            categoryId = categoryId,
            paymentMethodId = paymentMethodId,
            notes = notes.trim(),
            recurringOccurrenceId = null,
            createdBy = actorId,
            createdByName = actorName,
            approvalStatus = initialStatus.name,
            reviewedBy = if (initialStatus == ApprovalStatus.APPROVED) actorId else null,
            reviewedAtMillis = if (initialStatus == ApprovalStatus.APPROVED) now else null,
            rejectionReason = null,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        database.withTransaction {
            dao.insertTransaction(entity)
            dao.insertActivityLog(
                ActivityLogEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = workspaceId,
                    actorId = actorId,
                    actorName = actorName,
                    entityType = "transaction",
                    entityId = id,
                    action = if (initialStatus == ApprovalStatus.PENDING_APPROVAL) "submitted" else "created",
                    summary = if (initialStatus == ApprovalStatus.PENDING_APPROVAL) {
                        "Envió movimiento pendiente: ${entity.description}"
                    } else {
                        "Registró ${if (type == TransactionType.INCOME) "ingreso" else "gasto"}: ${entity.description}"
                    },
                    createdAtMillis = now
                )
            )
        }
        return entity.toDomain()
    }

    override suspend fun reviewTransaction(
        transactionId: String,
        approve: Boolean,
        rejectionReason: String?,
        reviewerId: String,
        reviewerName: String
    ) {
        val tx = dao.getTransactionById(transactionId) ?: return
        val now = System.currentTimeMillis()
        val targetStatus = if (approve) ApprovalStatus.APPROVED else ApprovalStatus.REJECTED
        database.withTransaction {
            dao.updateTransactionApproval(
                transactionId = transactionId,
                status = targetStatus.name,
                reviewerId = reviewerId,
                reviewedAt = now,
                rejectionReason = if (approve) null else rejectionReason?.trim()?.takeIf { it.isNotEmpty() }
            )
            dao.insertActivityLog(
                ActivityLogEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = tx.workspaceId,
                    actorId = reviewerId,
                    actorName = reviewerName,
                    entityType = "transaction",
                    entityId = transactionId,
                    action = if (approve) "approved" else "rejected",
                    summary = "${if (approve) "Aprobó" else "Rechazó"} movimiento: ${tx.description}",
                    createdAtMillis = now
                )
            )
        }
    }

    private fun generateShortInviteCode(): String =
        UUID.randomUUID().toString().replace("-", "").take(8).uppercase()

    private fun roleLabel(role: WorkspaceRole): String = when (role) {
        WorkspaceRole.ADMIN -> "Admin"
        WorkspaceRole.EDITOR -> "Editor"
        WorkspaceRole.VIEWER -> "Lector"
    }

    private fun defaultCategories(workspaceId: String): List<CategoryEntity> {
        val income = listOf(
            Triple("Salario", "work", "#22C55E"),
            Triple("Ventas", "storefront", "#10B981"),
            Triple("Servicios", "handyman", "#14B8A6"),
            Triple("Inversiones", "trending_up", "#3B82F6"),
            Triple("Otros ingresos", "add_card", "#6366F1")
        ).map { (name, icon, color) ->
            CategoryEntity(
                id = UUID.randomUUID().toString(),
                workspaceId = workspaceId,
                name = name,
                description = "",
                iconKey = icon,
                colorHex = color,
                type = TransactionType.INCOME.name,
                isActive = true
            )
        }

        val expenses = listOf(
            Triple("Vivienda", "home", "#3B82F6"),
            Triple("Alimentación", "restaurant", "#F59E0B"),
            Triple("Transporte", "directions_car", "#8B5CF6"),
            Triple("Servicios", "bolt", "#06B6D4"),
            Triple("Salud", "medical_services", "#EF4444"),
            Triple("Educación", "school", "#EC4899"),
            Triple("Entretenimiento", "movie", "#F97316"),
            Triple("Deudas", "account_balance", "#DC2626"),
            Triple("Suscripciones", "subscriptions", "#6366F1"),
            Triple("Otros gastos", "category", "#64748B")
        ).map { (name, icon, color) ->
            CategoryEntity(
                id = UUID.randomUUID().toString(),
                workspaceId = workspaceId,
                name = name,
                description = "",
                iconKey = icon,
                colorHex = color,
                type = TransactionType.EXPENSE.name,
                isActive = true
            )
        }
        return income + expenses
    }

    private fun defaultPaymentMethods(workspaceId: String): List<PaymentMethodEntity> =
        listOf(
            "Efectivo" to "payments",
            "Tarjeta de débito" to "credit_card",
            "Tarjeta de crédito" to "credit_score",
            "Transferencia" to "account_balance",
            "Yape / Plin" to "qr_code_2"
        ).map { (name, icon) ->
            PaymentMethodEntity(
                id = UUID.randomUUID().toString(),
                workspaceId = workspaceId,
                name = name,
                iconKey = icon,
                isActive = true
            )
        }
}

private fun WorkspaceEntity.toDomain() = Workspace(
    id = id,
    name = name,
    currency = runCatching { CurrencyCode.valueOf(currencyCode) }.getOrDefault(CurrencyCode.PEN),
    isShared = isShared,
    inviteCode = inviteCode,
    createdBy = createdBy,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

private fun WorkspaceMemberEntity.toDomain() = WorkspaceMember(
    workspaceId = workspaceId,
    userId = userId,
    displayName = displayName,
    role = runCatching { WorkspaceRole.valueOf(role) }.getOrDefault(WorkspaceRole.VIEWER),
    joinedAtMillis = joinedAtMillis
)

private fun CategoryEntity.toDomain() = Category(
    id = id,
    workspaceId = workspaceId,
    name = name,
    description = description,
    iconKey = iconKey,
    colorHex = colorHex,
    type = runCatching { TransactionType.valueOf(type) }.getOrDefault(TransactionType.EXPENSE),
    isActive = isActive
)

private fun PaymentMethodEntity.toDomain() = PaymentMethod(
    id = id,
    workspaceId = workspaceId,
    name = name,
    iconKey = iconKey,
    isActive = isActive
)

private fun TransactionEntity.toDomain() = Transaction(
    id = id,
    workspaceId = workspaceId,
    type = runCatching { TransactionType.valueOf(type) }.getOrDefault(TransactionType.EXPENSE),
    description = description,
    amountCents = amountCents,
    occurredOnEpochDay = occurredOnEpochDay,
    categoryId = categoryId,
    paymentMethodId = paymentMethodId,
    notes = notes,
    recurringOccurrenceId = recurringOccurrenceId,
    createdBy = createdBy,
    createdByName = createdByName,
    approvalStatus = runCatching { ApprovalStatus.valueOf(approvalStatus) }.getOrDefault(ApprovalStatus.APPROVED),
    reviewedBy = reviewedBy,
    reviewedAtMillis = reviewedAtMillis,
    rejectionReason = rejectionReason,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

private fun ActivityLogEntity.toDomain() = ActivityLog(
    id = id,
    workspaceId = workspaceId,
    actorId = actorId,
    actorName = actorName,
    entityType = entityType,
    entityId = entityId,
    action = action,
    summary = summary,
    createdAtMillis = createdAtMillis
)
