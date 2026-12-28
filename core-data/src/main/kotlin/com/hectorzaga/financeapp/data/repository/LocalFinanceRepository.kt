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

    // Categorías
    override suspend fun createCategory(
        workspaceId: String,
        name: String,
        description: String,
        iconKey: String,
        colorHex: String,
        type: TransactionType,
        actorId: String,
        actorName: String
    ): Category {
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) { "El nombre de la categoría es obligatorio." }
        val now = System.currentTimeMillis()
        val entity = CategoryEntity(
            id = UUID.randomUUID().toString(),
            workspaceId = workspaceId,
            name = trimmedName,
            description = description.trim(),
            iconKey = iconKey,
            colorHex = colorHex,
            type = type.name,
            isActive = true
        )
        database.withTransaction {
            dao.insertCategory(entity)
            dao.insertActivityLog(
                ActivityLogEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = workspaceId,
                    actorId = actorId,
                    actorName = actorName,
                    entityType = "category",
                    entityId = entity.id,
                    action = "created",
                    summary = "Creó categoría \"$trimmedName\"",
                    createdAtMillis = now
                )
            )
        }
        return entity.toDomain()
    }

    override suspend fun updateCategory(
        categoryId: String,
        name: String,
        description: String,
        iconKey: String,
        colorHex: String,
        actorId: String,
        actorName: String
    ) {
        val existing = dao.getCategoryById(categoryId) ?: return
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) { "El nombre de la categoría es obligatorio." }
        val now = System.currentTimeMillis()
        database.withTransaction {
            dao.updateCategory(categoryId, trimmedName, description.trim(), iconKey, colorHex)
            dao.insertActivityLog(
                ActivityLogEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = existing.workspaceId,
                    actorId = actorId,
                    actorName = actorName,
                    entityType = "category",
                    entityId = categoryId,
                    action = "updated",
                    summary = "Actualizó categoría \"$trimmedName\"",
                    createdAtMillis = now
                )
            )
        }
    }

    override suspend fun setCategoryActive(
        categoryId: String,
        isActive: Boolean,
        actorId: String,
        actorName: String
    ) {
        val existing = dao.getCategoryById(categoryId) ?: return
        val now = System.currentTimeMillis()
        database.withTransaction {
            dao.setCategoryActive(categoryId, isActive)
            dao.insertActivityLog(
                ActivityLogEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = existing.workspaceId,
                    actorId = actorId,
                    actorName = actorName,
                    entityType = "category",
                    entityId = categoryId,
                    action = if (isActive) "activated" else "deactivated",
                    summary = "${if (isActive) "Activó" else "Desactivó"} categoría \"${existing.name}\"",
                    createdAtMillis = now
                )
            )
        }
    }

    override suspend fun deleteCategoryIfUnused(
        categoryId: String,
        actorId: String,
        actorName: String
    ): Boolean {
        val existing = dao.getCategoryById(categoryId) ?: return false
        return database.withTransaction {
            val txCount = dao.countTransactionsForCategory(categoryId)
            val tplCount = dao.countTemplatesForCategory(categoryId)
            if (txCount > 0 || tplCount > 0) {
                false
            } else {
                dao.deleteCategory(categoryId)
                dao.insertActivityLog(
                    ActivityLogEntity(
                        id = UUID.randomUUID().toString(),
                        workspaceId = existing.workspaceId,
                        actorId = actorId,
                        actorName = actorName,
                        entityType = "category",
                        entityId = categoryId,
                        action = "deleted",
                        summary = "Eliminó categoría sin uso \"${existing.name}\"",
                        createdAtMillis = System.currentTimeMillis()
                    )
                )
                true
            }
        }
    }

    // Métodos de pago
    override suspend fun createPaymentMethod(
        workspaceId: String,
        name: String,
        iconKey: String,
        actorId: String,
        actorName: String
    ): PaymentMethod {
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) { "El nombre del método de pago es obligatorio." }
        val now = System.currentTimeMillis()
        val entity = PaymentMethodEntity(
            id = UUID.randomUUID().toString(),
            workspaceId = workspaceId,
            name = trimmedName,
            iconKey = iconKey,
            isActive = true
        )
        database.withTransaction {
            dao.insertPaymentMethod(entity)
            dao.insertActivityLog(
                ActivityLogEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = workspaceId,
                    actorId = actorId,
                    actorName = actorName,
                    entityType = "payment_method",
                    entityId = entity.id,
                    action = "created",
                    summary = "Creó método de pago \"$trimmedName\"",
                    createdAtMillis = now
                )
            )
        }
        return entity.toDomain()
    }

    override suspend fun updatePaymentMethod(
        paymentMethodId: String,
        name: String,
        iconKey: String,
        actorId: String,
        actorName: String
    ) {
        val existing = dao.getPaymentMethodById(paymentMethodId) ?: return
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) { "El nombre del método de pago es obligatorio." }
        database.withTransaction {
            dao.updatePaymentMethod(paymentMethodId, trimmedName, iconKey)
            dao.insertActivityLog(
                ActivityLogEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = existing.workspaceId,
                    actorId = actorId,
                    actorName = actorName,
                    entityType = "payment_method",
                    entityId = paymentMethodId,
                    action = "updated",
                    summary = "Actualizó método de pago \"$trimmedName\"",
                    createdAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    override suspend fun setPaymentMethodActive(
        paymentMethodId: String,
        isActive: Boolean,
        actorId: String,
        actorName: String
    ) {
        val existing = dao.getPaymentMethodById(paymentMethodId) ?: return
        database.withTransaction {
            dao.setPaymentMethodActive(paymentMethodId, isActive)
            dao.insertActivityLog(
                ActivityLogEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = existing.workspaceId,
                    actorId = actorId,
                    actorName = actorName,
                    entityType = "payment_method",
                    entityId = paymentMethodId,
                    action = if (isActive) "activated" else "deactivated",
                    summary = "${if (isActive) "Activó" else "Desactivó"} método \"${existing.name}\"",
                    createdAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    override suspend fun deletePaymentMethodIfUnused(
        paymentMethodId: String,
        actorId: String,
        actorName: String
    ): Boolean {
        val existing = dao.getPaymentMethodById(paymentMethodId) ?: return false
        return database.withTransaction {
            val txCount = dao.countTransactionsForPaymentMethod(paymentMethodId)
            val payCount = dao.countPaymentsForPaymentMethod(paymentMethodId)
            if (txCount > 0 || payCount > 0) {
                false
            } else {
                dao.deletePaymentMethod(paymentMethodId)
                dao.insertActivityLog(
                    ActivityLogEntity(
                        id = UUID.randomUUID().toString(),
                        workspaceId = existing.workspaceId,
                        actorId = actorId,
                        actorName = actorName,
                        entityType = "payment_method",
                        entityId = paymentMethodId,
                        action = "deleted",
                        summary = "Eliminó método de pago sin uso \"${existing.name}\"",
                        createdAtMillis = System.currentTimeMillis()
                    )
                )
                true
            }
        }
    }

    // Movimientos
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

    override suspend fun updateTransaction(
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
    ) {
        FinanceRules.requirePositiveAmountCents(amountCents)
        val existingEntity = dao.getTransactionById(transactionId) ?: return
        val existing = existingEntity.toDomain()
        require(FinanceRules.canEditTransaction(existing, actorId, actorRole)) {
            "No tienes permisos para editar este movimiento."
        }
        val now = System.currentTimeMillis()
        val nextStatus = if (actorRole == WorkspaceRole.EDITOR) {
            ApprovalStatus.PENDING_APPROVAL
        } else {
            existing.approvalStatus
        }
        val nextRejection = if (nextStatus == ApprovalStatus.PENDING_APPROVAL) null else existing.rejectionReason

        database.withTransaction {
            dao.updateTransaction(
                transactionId = transactionId,
                type = type.name,
                description = description.trim(),
                amountCents = amountCents,
                occurredOnEpochDay = occurredOnEpochDay,
                categoryId = categoryId,
                paymentMethodId = paymentMethodId,
                notes = notes.trim(),
                approvalStatus = nextStatus.name,
                rejectionReason = nextRejection,
                updatedAtMillis = now
            )
            dao.insertActivityLog(
                ActivityLogEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = existing.workspaceId,
                    actorId = actorId,
                    actorName = actorName,
                    entityType = "transaction",
                    entityId = transactionId,
                    action = "updated",
                    summary = "Editó movimiento: ${description.trim()}",
                    createdAtMillis = now
                )
            )
        }
    }

    override suspend fun deleteTransaction(
        transactionId: String,
        actorId: String,
        actorName: String,
        actorRole: WorkspaceRole
    ) {
        val existingEntity = dao.getTransactionById(transactionId) ?: return
        val existing = existingEntity.toDomain()
        require(FinanceRules.canDeleteTransaction(existing, actorId, actorRole)) {
            "No tienes permisos para eliminar este movimiento."
        }
        database.withTransaction {
            dao.deleteTransaction(transactionId)
            dao.insertActivityLog(
                ActivityLogEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = existing.workspaceId,
                    actorId = actorId,
                    actorName = actorName,
                    entityType = "transaction",
                    entityId = transactionId,
                    action = "deleted",
                    summary = "Eliminó movimiento: ${existing.description}",
                    createdAtMillis = System.currentTimeMillis()
                )
            )
        }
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
