// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.data.repository

import androidx.room.withTransaction
import com.hectorzaga.financeapp.data.local.FinanceDatabase
import com.hectorzaga.financeapp.data.local.entity.ActivityLogEntity
import com.hectorzaga.financeapp.data.local.entity.CategoryEntity
import com.hectorzaga.financeapp.data.local.entity.OccurrencePaymentEntity
import com.hectorzaga.financeapp.data.local.entity.PaymentMethodEntity
import com.hectorzaga.financeapp.data.local.entity.RecurringOccurrenceEntity
import com.hectorzaga.financeapp.data.local.entity.RecurringTemplateEntity
import com.hectorzaga.financeapp.data.local.entity.TransactionEntity
import com.hectorzaga.financeapp.data.local.entity.WorkspaceEntity
import com.hectorzaga.financeapp.data.local.entity.WorkspaceMemberEntity
import com.hectorzaga.financeapp.data.local.entity.WorkspacePeriodEntity
import com.hectorzaga.financeapp.domain.model.ActivityLog
import com.hectorzaga.financeapp.domain.model.ApprovalStatus
import com.hectorzaga.financeapp.domain.model.Category
import com.hectorzaga.financeapp.domain.model.CurrencyCode
import com.hectorzaga.financeapp.domain.model.OccurrencePayment
import com.hectorzaga.financeapp.domain.model.OccurrenceStatus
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
import com.hectorzaga.financeapp.domain.repository.FinanceRepository
import com.hectorzaga.financeapp.domain.rules.FinanceRules
import com.hectorzaga.financeapp.domain.rules.RecurringScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

class LocalFinanceRepository(
    private val database: FinanceDatabase
) : FinanceRepository {

    private val dao = database.financeDao()

    override fun observeWorkspaces(): Flow<List<Workspace>> =
        dao.observeWorkspaces().map { list -> list.map { it.toDomain() } }

    override fun observeWorkspaceMembers(workspaceId: String): Flow<List<WorkspaceMember>> =
        dao.observeMembers(workspaceId).map { list -> list.map { it.toDomain() } }

    override fun observeWorkspacePeriods(workspaceId: String): Flow<List<WorkspacePeriod>> =
        dao.observeWorkspacePeriods(workspaceId).map { list -> list.map { it.toDomain() } }

    override fun observeCategories(workspaceId: String): Flow<List<Category>> =
        dao.observeCategories(workspaceId).map { list -> list.map { it.toDomain() } }

    override fun observePaymentMethods(workspaceId: String): Flow<List<PaymentMethod>> =
        dao.observePaymentMethods(workspaceId).map { list -> list.map { it.toDomain() } }

    override fun observeTransactions(workspaceId: String): Flow<List<Transaction>> =
        dao.observeTransactions(workspaceId).map { list -> list.map { it.toDomain() } }

    override fun observeRecurringTemplates(workspaceId: String): Flow<List<RecurringTemplate>> =
        dao.observeRecurringTemplates(workspaceId).map { list -> list.map { it.toDomain() } }

    override fun observeRecurringOccurrences(workspaceId: String): Flow<List<RecurringOccurrence>> =
        dao.observeRecurringOccurrences(workspaceId).map { list -> list.map { it.toDomain() } }

    override fun observeOccurrencePayments(workspaceId: String): Flow<List<OccurrencePayment>> =
        dao.observeOccurrencePayments(workspaceId).map { list -> list.map { it.toDomain() } }

    override fun observeActivityLogs(workspaceId: String, limit: Int): Flow<List<ActivityLog>> =
        dao.observeActivityLogs(workspaceId, limit).map { list -> list.map { it.toDomain() } }

    override suspend fun ensureDefaultWorkspace(
        ownerUserId: String,
        ownerName: String,
        ownerAvatarIconKey: String
    ): Workspace {
        val existing = dao.getFirstWorkspace()
        if (existing != null) return existing.toDomain()
        return createWorkspace(
            name = "Personal",
            currency = CurrencyCode.PEN,
            isShared = false,
            ownerUserId = ownerUserId,
            ownerName = ownerName,
            ownerAvatarIconKey = ownerAvatarIconKey
        )
    }

    override suspend fun createWorkspace(
        name: String,
        currency: CurrencyCode,
        isShared: Boolean,
        ownerUserId: String,
        ownerName: String,
        ownerAvatarIconKey: String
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
                    joinedAtMillis = now,
                    avatarIconKey = ownerAvatarIconKey.ifBlank { "person" }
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

    override suspend fun deleteWorkspace(workspaceId: String) {
        database.withTransaction {
            dao.deleteOccurrencePaymentsByWorkspace(workspaceId)
            dao.deleteTransactionsByWorkspace(workspaceId)
            dao.deleteRecurringOccurrencesByWorkspace(workspaceId)
            dao.deleteRecurringTemplatesByWorkspace(workspaceId)
            dao.deleteCategoriesByWorkspace(workspaceId)
            dao.deletePaymentMethodsByWorkspace(workspaceId)
            dao.deleteWorkspacePeriodsByWorkspace(workspaceId)
            dao.deleteActivityLogsByWorkspace(workspaceId)
            dao.deleteMembersByWorkspace(workspaceId)
            dao.deleteWorkspaceById(workspaceId)
        }
    }

    override suspend fun createWorkspacePeriod(
        workspaceId: String,
        year: Int,
        month: Int,
        actorId: String,
        actorName: String
    ): WorkspacePeriod {
        val ym = YearMonth.of(year, month)
        val now = System.currentTimeMillis()
        val entity = WorkspacePeriodEntity(
            workspaceId = workspaceId,
            year = ym.year,
            month = ym.monthValue,
            createdAtMillis = now
        )
        database.withTransaction {
            dao.insertWorkspacePeriodIgnore(entity)
            dao.insertActivityLog(
                ActivityLogEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = workspaceId,
                    actorId = actorId,
                    actorName = actorName,
                    entityType = "workspace_period",
                    entityId = String.format("%04d-%02d", ym.year, ym.monthValue),
                    action = "created",
                    summary = "Creó el período ${String.format("%04d-%02d", ym.year, ym.monthValue)}",
                    createdAtMillis = now
                )
            )
        }
        ensureOccurrencesForMonth(workspaceId, ym.year, ym.monthValue)
        return entity.toDomain()
    }

    override suspend fun ensureCurrentMonthPeriodIfInitialized(
        workspaceId: String,
        year: Int,
        month: Int
    ) {
        val existingCount = dao.countWorkspacePeriods(workspaceId)
        if (existingCount > 0) {
            val now = System.currentTimeMillis()
            dao.insertWorkspacePeriodIgnore(
                WorkspacePeriodEntity(
                    workspaceId = workspaceId,
                    year = year,
                    month = month,
                    createdAtMillis = now
                )
            )
            ensureOccurrencesForMonth(workspaceId, year, month)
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

    override suspend fun updateMemberProfile(
        workspaceId: String,
        targetUserId: String,
        newDisplayName: String,
        newAvatarIconKey: String,
        updateAllWorkspaces: Boolean,
        actorId: String,
        actorName: String
    ) {
        val trimmed = newDisplayName.trim()
        if (trimmed.isEmpty()) return
        val icon = newAvatarIconKey.trim().ifEmpty { "person" }
        val now = System.currentTimeMillis()
        database.withTransaction {
            if (updateAllWorkspaces) {
                dao.updateMemberProfileAcrossWorkspaces(targetUserId, trimmed, icon)
            } else {
                dao.updateMemberProfile(workspaceId, targetUserId, trimmed, icon)
            }
            dao.updateTransactionsCreatedByName(targetUserId, trimmed)
            dao.insertActivityLog(
                ActivityLogEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = workspaceId,
                    actorId = actorId,
                    actorName = actorName,
                    entityType = "member",
                    entityId = targetUserId,
                    action = "profile_updated",
                    summary = "Actualizó su perfil a \"$trimmed\"",
                    createdAtMillis = now
                )
            )
        }
    }

    override suspend fun migrateLocalUserId(
        oldUserId: String,
        newUserId: String,
        displayName: String,
        avatarIconKey: String
    ) {
        if (oldUserId.isBlank() || newUserId.isBlank() || oldUserId == newUserId) return
        val now = System.currentTimeMillis()
        val cleanName = displayName.trim().ifEmpty { "Administrador" }
        val cleanIcon = avatarIconKey.trim().ifEmpty { "person" }

        database.withTransaction {
            val allWorkspaces = dao.getAllWorkspacesOnce()
            for (ws in allWorkspaces) {
                val members = dao.getMembersOnce(ws.id)
                val oldMember = members.firstOrNull { it.userId == oldUserId }
                val existingNew = members.firstOrNull { it.userId == newUserId }
                if (oldMember != null) {
                    if (existingNew == null) {
                        dao.insertMember(
                            oldMember.copy(
                                userId = newUserId,
                                displayName = cleanName,
                                avatarIconKey = cleanIcon
                            )
                        )
                    } else {
                        dao.updateMemberProfile(ws.id, newUserId, cleanName, cleanIcon)
                    }
                    dao.deleteMember(ws.id, oldUserId)
                    dao.insertActivityLog(
                        ActivityLogEntity(
                            id = UUID.randomUUID().toString(),
                            workspaceId = ws.id,
                            actorId = newUserId,
                            actorName = cleanName,
                            entityType = "member",
                            entityId = oldUserId,
                            action = "removed",
                            summary = "Migró perfil al identificador estable del dispositivo",
                            createdAtMillis = now
                        )
                    )
                }
            }
            dao.migrateWorkspaceCreatedBy(oldUserId, newUserId)
            dao.migrateTransactionsCreatedBy(oldUserId, newUserId, cleanName)
            dao.migrateTransactionsReviewedBy(oldUserId, newUserId)
            dao.migrateTemplatesCreatedBy(oldUserId, newUserId)
            dao.migrateTemplatesResponsible(oldUserId, newUserId)
            dao.migrateOccurrencesResponsible(oldUserId, newUserId)
            dao.migratePaymentsCreatedBy(oldUserId, newUserId)
            dao.migrateActivityLogsActor(oldUserId, newUserId, cleanName)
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
        isBilled: Boolean,
        notes: String,
        actorId: String,
        actorName: String,
        actorRole: WorkspaceRole
    ): Transaction {
        FinanceRules.requirePositiveAmountCents(amountCents)
        val initialStatus = FinanceRules.resolveInitialApprovalStatus(actorRole)
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val effectiveBilled = type == TransactionType.EXPENSE && isBilled
        val entity = TransactionEntity(
            id = id,
            workspaceId = workspaceId,
            type = type.name,
            description = description.trim(),
            amountCents = amountCents,
            occurredOnEpochDay = occurredOnEpochDay,
            categoryId = categoryId,
            paymentMethodId = paymentMethodId,
            isBilled = effectiveBilled,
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
            val txDate = LocalDate.ofEpochDay(occurredOnEpochDay)
            dao.insertWorkspacePeriodIgnore(
                WorkspacePeriodEntity(
                    workspaceId = workspaceId,
                    year = txDate.year,
                    month = txDate.monthValue,
                    createdAtMillis = now
                )
            )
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
        isBilled: Boolean,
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
        val effectiveBilled = type == TransactionType.EXPENSE && isBilled

        database.withTransaction {
            dao.updateTransaction(
                transactionId = transactionId,
                type = type.name,
                description = description.trim(),
                amountCents = amountCents,
                occurredOnEpochDay = occurredOnEpochDay,
                categoryId = categoryId,
                paymentMethodId = paymentMethodId,
                isBilled = effectiveBilled,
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
            val linkedOccurrenceId = tx.recurringOccurrenceId
            if (linkedOccurrenceId != null) {
                dao.updateOccurrencePaymentApprovalByTx(transactionId, targetStatus.name)
                recalculateOccurrenceTotals(linkedOccurrenceId, now)
            }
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

    // Gastos (e ingresos) recurrentes
    override suspend fun createRecurringTemplate(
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
        secondDueDayOfMonth: Int?,
        lateFeeCents: Long,
        responsibleUserId: String?,
        notes: String,
        actorId: String,
        actorName: String
    ): RecurringTemplate {
        FinanceRules.requirePositiveAmountCents(expectedAmountCents)
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) { "El nombre del compromiso recurrente es obligatorio." }
        if (frequency == RecurringFrequency.CUSTOM) {
            require((customIntervalDays ?: 0) > 0) { "Indica un intervalo válido en días." }
        }
        val now = System.currentTimeMillis()
        val normalizedSecondDay = if (frequency == RecurringFrequency.BIWEEKLY) {
            secondDueDayOfMonth?.coerceIn(1, 31)
        } else null
        val normalizedLateFee = if (type == TransactionType.EXPENSE) lateFeeCents.coerceAtLeast(0L) else 0L
        val entity = RecurringTemplateEntity(
            id = UUID.randomUUID().toString(),
            workspaceId = workspaceId,
            type = type.name,
            name = trimmedName,
            description = description.trim(),
            expectedAmountCents = expectedAmountCents,
            categoryId = categoryId,
            frequency = frequency.name,
            customIntervalDays = if (frequency == RecurringFrequency.CUSTOM) customIntervalDays else null,
            startDateEpochDay = startDateEpochDay,
            endDateEpochDay = endDateEpochDay,
            dueDayOfMonth = dueDayOfMonth.coerceIn(1, 31),
            secondDueDayOfMonth = normalizedSecondDay,
            lateFeeCents = normalizedLateFee,
            responsibleUserId = responsibleUserId,
            isActive = true,
            notes = notes.trim(),
            createdBy = actorId,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        database.withTransaction {
            dao.insertRecurringTemplate(entity)
            dao.insertActivityLog(
                ActivityLogEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = workspaceId,
                    actorId = actorId,
                    actorName = actorName,
                    entityType = "recurring_template",
                    entityId = entity.id,
                    action = "created",
                    summary = "Creó recurrente \"$trimmedName\"",
                    createdAtMillis = now
                )
            )
        }
        return entity.toDomain()
    }

    override suspend fun updateRecurringTemplate(
        templateId: String,
        name: String,
        description: String,
        expectedAmountCents: Long,
        categoryId: String,
        frequency: RecurringFrequency,
        customIntervalDays: Int?,
        endDateEpochDay: Long?,
        dueDayOfMonth: Int,
        secondDueDayOfMonth: Int?,
        lateFeeCents: Long,
        responsibleUserId: String?,
        isActive: Boolean,
        notes: String,
        applyToPendingFromEpochDay: Long?,
        actorId: String,
        actorName: String
    ) {
        FinanceRules.requirePositiveAmountCents(expectedAmountCents)
        val existing = dao.getRecurringTemplateById(templateId) ?: return
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) { "El nombre del compromiso recurrente es obligatorio." }
        val now = System.currentTimeMillis()
        val normalizedSecondDay = if (frequency == RecurringFrequency.BIWEEKLY) {
            secondDueDayOfMonth?.coerceIn(1, 31)
        } else null
        val normalizedLateFee = if (existing.type == TransactionType.EXPENSE.name) {
            lateFeeCents.coerceAtLeast(0L)
        } else 0L
        database.withTransaction {
            dao.updateRecurringTemplate(
                templateId = templateId,
                name = trimmedName,
                description = description.trim(),
                expectedAmountCents = expectedAmountCents,
                categoryId = categoryId,
                frequency = frequency.name,
                customIntervalDays = if (frequency == RecurringFrequency.CUSTOM) customIntervalDays else null,
                endDateEpochDay = endDateEpochDay,
                dueDayOfMonth = dueDayOfMonth.coerceIn(1, 31),
                secondDueDayOfMonth = normalizedSecondDay,
                lateFeeCents = normalizedLateFee,
                responsibleUserId = responsibleUserId,
                isActive = isActive,
                notes = notes.trim(),
                updatedAtMillis = now
            )
            // Solo actualiza obligaciones futuras aún en PENDING sin pagos; nunca altera historial.
            if (applyToPendingFromEpochDay != null) {
                dao.updatePendingOccurrencesFrom(
                    templateId = templateId,
                    fromEpochDay = applyToPendingFromEpochDay,
                    titleSnapshot = trimmedName,
                    expectedAmountCents = expectedAmountCents,
                    categoryId = categoryId,
                    responsibleUserId = responsibleUserId,
                    updatedAtMillis = now
                )
            }
            dao.insertActivityLog(
                ActivityLogEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = existing.workspaceId,
                    actorId = actorId,
                    actorName = actorName,
                    entityType = "recurring_template",
                    entityId = templateId,
                    action = "updated",
                    summary = "Actualizó recurrente \"$trimmedName\"",
                    createdAtMillis = now
                )
            )
        }
    }

    override suspend fun setRecurringTemplateActive(
        templateId: String,
        isActive: Boolean,
        actorId: String,
        actorName: String
    ) {
        val existing = dao.getRecurringTemplateById(templateId) ?: return
        val now = System.currentTimeMillis()
        database.withTransaction {
            dao.setRecurringTemplateActive(templateId, isActive, now)
            dao.insertActivityLog(
                ActivityLogEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = existing.workspaceId,
                    actorId = actorId,
                    actorName = actorName,
                    entityType = "recurring_template",
                    entityId = templateId,
                    action = if (isActive) "activated" else "paused",
                    summary = "${if (isActive) "Reactivó" else "Pausó"} recurrente \"${existing.name}\"",
                    createdAtMillis = now
                )
            )
        }
    }

    override suspend fun ensureOccurrencesForMonth(
        workspaceId: String,
        year: Int,
        month: Int
    ) {
        val targetMonth = YearMonth.of(year, month)
        val templates = dao.getActiveRecurringTemplates(workspaceId).map { it.toDomain() }
        if (templates.isEmpty()) return
        val now = System.currentTimeMillis()
        val toInsert = mutableListOf<RecurringOccurrenceEntity>()
        for (tpl in templates) {
            val specs = RecurringScheduler.computeOccurrencesForMonth(tpl, targetMonth)
            for (spec in specs) {
                toInsert += RecurringOccurrenceEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = workspaceId,
                    templateId = tpl.id,
                    periodKey = spec.periodKey,
                    titleSnapshot = tpl.name,
                    expectedAmountCents = tpl.expectedAmountCents,
                    paidAmountCents = 0L,
                    dueDateEpochDay = spec.dueDateEpochDay,
                    categoryId = tpl.categoryId,
                    responsibleUserId = tpl.responsibleUserId,
                    status = OccurrenceStatus.PENDING.name,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            }
        }
        if (toInsert.isNotEmpty()) {
            dao.insertRecurringOccurrencesIgnore(toInsert)
        }
    }

    override suspend fun recordOccurrencePayment(
        occurrenceId: String,
        amountCents: Long,
        lateFeeCents: Long,
        paidOnEpochDay: Long,
        paymentMethodId: String,
        isBilled: Boolean,
        notes: String,
        actorId: String,
        actorName: String,
        actorRole: WorkspaceRole
    ): OccurrencePayment {
        FinanceRules.requirePositiveAmountCents(amountCents)
        val safeLateFee = lateFeeCents.coerceAtLeast(0L)
        val initialStatus = FinanceRules.resolveInitialApprovalStatus(actorRole)
        val now = System.currentTimeMillis()

        return database.withTransaction {
            val occurrence = dao.getRecurringOccurrenceById(occurrenceId)
                ?: throw IllegalStateException("No se encontró la obligación seleccionada.")
            require(occurrence.status != OccurrenceStatus.CANCELLED.name) {
                "No se puede registrar un pago sobre una obligación cancelada."
            }
            val template = dao.getRecurringTemplateById(occurrence.templateId)
            val txType = template?.type ?: TransactionType.EXPENSE.name
            val effectiveLateFee = if (txType == TransactionType.EXPENSE.name) safeLateFee else 0L
            val totalTxCents = amountCents + effectiveLateFee
            val finalNotes = buildString {
                if (effectiveLateFee > 0L) {
                    val feeStr = String.format(java.util.Locale.US, "%.2f", effectiveLateFee / 100.0)
                    append("Incluye mora: $feeStr")
                }
                val trimmed = notes.trim()
                if (trimmed.isNotEmpty()) {
                    if (isNotEmpty()) append(" · ")
                    append(trimmed)
                }
            }

            val txId = UUID.randomUUID().toString()
            val txEntity = TransactionEntity(
                id = txId,
                workspaceId = occurrence.workspaceId,
                type = txType,
                description = "${occurrence.titleSnapshot} (${occurrence.periodKey})",
                amountCents = totalTxCents,
                occurredOnEpochDay = paidOnEpochDay,
                categoryId = occurrence.categoryId,
                paymentMethodId = paymentMethodId,
                isBilled = txType == TransactionType.EXPENSE.name && isBilled,
                notes = finalNotes,
                recurringOccurrenceId = occurrence.id,
                createdBy = actorId,
                createdByName = actorName,
                approvalStatus = initialStatus.name,
                reviewedBy = if (initialStatus == ApprovalStatus.APPROVED) actorId else null,
                reviewedAtMillis = if (initialStatus == ApprovalStatus.APPROVED) now else null,
                rejectionReason = null,
                createdAtMillis = now,
                updatedAtMillis = now
            )
            val payDate = LocalDate.ofEpochDay(paidOnEpochDay)
            dao.insertWorkspacePeriodIgnore(
                WorkspacePeriodEntity(
                    workspaceId = occurrence.workspaceId,
                    year = payDate.year,
                    month = payDate.monthValue,
                    createdAtMillis = now
                )
            )
            dao.insertTransaction(txEntity)

            val paymentEntity = OccurrencePaymentEntity(
                id = UUID.randomUUID().toString(),
                workspaceId = occurrence.workspaceId,
                occurrenceId = occurrence.id,
                transactionId = txId,
                amountCents = amountCents,
                lateFeeCents = effectiveLateFee,
                paidOnEpochDay = paidOnEpochDay,
                paymentMethodId = paymentMethodId,
                notes = finalNotes,
                createdBy = actorId,
                approvalStatus = initialStatus.name,
                createdAtMillis = now
            )
            dao.insertOccurrencePayment(paymentEntity)

            if (initialStatus == ApprovalStatus.APPROVED) {
                recalculateOccurrenceTotals(occurrence.id, now)
            }

            dao.insertActivityLog(
                ActivityLogEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = occurrence.workspaceId,
                    actorId = actorId,
                    actorName = actorName,
                    entityType = "occurrence_payment",
                    entityId = paymentEntity.id,
                    action = if (initialStatus == ApprovalStatus.PENDING_APPROVAL) "submitted" else "paid",
                    summary = if (initialStatus == ApprovalStatus.PENDING_APPROVAL) {
                        "Envió pago pendiente para ${occurrence.titleSnapshot} (${occurrence.periodKey})"
                    } else {
                        "Registró pago de ${occurrence.titleSnapshot} (${occurrence.periodKey})"
                    },
                    createdAtMillis = now
                )
            )
            paymentEntity.toDomain()
        }
    }

    override suspend fun setOccurrenceCancelled(
        occurrenceId: String,
        cancelled: Boolean,
        actorId: String,
        actorName: String
    ) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            val occ = dao.getRecurringOccurrenceById(occurrenceId) ?: return@withTransaction
            val approvedPaid = dao.sumApprovedPaymentsForOccurrence(occurrenceId)
            val nextStatus = if (cancelled) {
                OccurrenceStatus.CANCELLED
            } else {
                FinanceRules.resolveOccurrenceStatus(
                    expectedAmountCents = occ.expectedAmountCents,
                    approvedPaidAmountCents = approvedPaid,
                    currentStatus = OccurrenceStatus.PENDING
                )
            }
            dao.updateOccurrencePaymentTotals(
                occurrenceId = occurrenceId,
                paidAmountCents = approvedPaid,
                status = nextStatus.name,
                updatedAtMillis = now
            )
            dao.insertActivityLog(
                ActivityLogEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = occ.workspaceId,
                    actorId = actorId,
                    actorName = actorName,
                    entityType = "recurring_occurrence",
                    entityId = occurrenceId,
                    action = if (cancelled) "cancelled" else "reopened",
                    summary = "${if (cancelled) "Canceló" else "Reabrió"} obligación ${occ.titleSnapshot} (${occ.periodKey})",
                    createdAtMillis = now
                )
            )
        }
    }

    override suspend fun voidOccurrencePayment(
        paymentId: String,
        actorId: String,
        actorName: String
    ) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            val payment = dao.getOccurrencePaymentById(paymentId) ?: return@withTransaction
            dao.deleteOccurrencePayment(paymentId)
            dao.deleteTransaction(payment.transactionId)
            recalculateOccurrenceTotals(payment.occurrenceId, now)
            dao.insertActivityLog(
                ActivityLogEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = payment.workspaceId,
                    actorId = actorId,
                    actorName = actorName,
                    entityType = "occurrence_payment",
                    entityId = paymentId,
                    action = "voided",
                    summary = "Anuló pago de obligación recurrente",
                    createdAtMillis = now
                )
            )
        }
    }

    override suspend fun exportWorkspaceSnapshot(workspaceId: String): WorkspaceSnapshot? {
        val ws = dao.getWorkspaceById(workspaceId) ?: return null
        val members = dao.getMembersOnce(workspaceId).map { it.toDomain() }
        val activeMemberIds = members.map { it.userId }.toSet()
        val removedMemberIds = dao.getMemberRemovalLogsOnce(workspaceId)
            .map { it.entityId }
            .distinct()
            .filter { it.isNotBlank() && it !in activeMemberIds }

        return WorkspaceSnapshot(
            version = 2,
            exportedAtMillis = System.currentTimeMillis(),
            workspace = ws.toDomain(),
            members = members,
            removedMemberIds = removedMemberIds,
            periods = dao.getWorkspacePeriodsOnce(workspaceId).map { it.toDomain() },
            categories = dao.getCategoriesOnce(workspaceId).map { it.toDomain() },
            paymentMethods = dao.getPaymentMethodsOnce(workspaceId).map { it.toDomain() },
            transactions = dao.getTransactionsOnce(workspaceId).map { it.toDomain() },
            recurringTemplates = dao.getRecurringTemplatesOnce(workspaceId).map { it.toDomain() },
            recurringOccurrences = dao.getRecurringOccurrencesOnce(workspaceId).map { it.toDomain() },
            occurrencePayments = dao.getOccurrencePaymentsOnce(workspaceId).map { it.toDomain() },
            activityLogs = dao.getActivityLogsOnce(workspaceId).map { it.toDomain() }
        )
    }

    override suspend fun linkWorkspaceInviteCode(
        workspaceId: String,
        inviteCode: String,
        actorId: String,
        actorName: String
    ) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            dao.updateWorkspaceInviteCode(workspaceId, inviteCode, now)
            dao.insertActivityLog(
                ActivityLogEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = workspaceId,
                    actorId = actorId,
                    actorName = actorName,
                    entityType = "workspace",
                    entityId = workspaceId,
                    action = "linked_remote",
                    summary = "Generó enlace remoto de invitación ($inviteCode)",
                    createdAtMillis = now
                )
            )
        }
    }

    override suspend fun importOrMergeWorkspaceSnapshot(
        snapshot: WorkspaceSnapshot,
        localUserId: String,
        localDisplayName: String,
        localAvatarIconKey: String,
        assignedRoleIfJoining: WorkspaceRole?,
        remoteInviteCode: String?,
        isJoiningViaInvite: Boolean
    ): Workspace {
        val now = System.currentTimeMillis()
        val cleanIcon = localAvatarIconKey.trim().ifEmpty { "person" }
        val removedSet = snapshot.removedMemberIds.toMutableSet()
        if (isJoiningViaInvite) {
            removedSet.remove(localUserId)
        }
        val activeMembersFromSnapshot = snapshot.members
            .filter { it.userId !in removedSet }
            .associateBy { it.userId }
            .values
            .toMutableList()

        val ws = snapshot.workspace.copy(
            isShared = snapshot.workspace.isShared || remoteInviteCode != null || activeMembersFromSnapshot.size > 1,
            inviteCode = remoteInviteCode ?: snapshot.workspace.inviteCode
        )

        database.withTransaction {
            dao.insertWorkspace(
                WorkspaceEntity(
                    id = ws.id,
                    name = ws.name,
                    currencyCode = ws.currency.name,
                    isShared = ws.isShared,
                    inviteCode = ws.inviteCode,
                    createdBy = ws.createdBy,
                    createdAtMillis = ws.createdAtMillis,
                    updatedAtMillis = maxOf(ws.updatedAtMillis, now)
                )
            )

            // Eliminar localmente cualquier miembro marcado como eliminado en el snapshot
            for (removedId in removedSet) {
                dao.deleteMember(ws.id, removedId)
            }
            if (isJoiningViaInvite) {
                dao.clearMemberRemovalLogs(ws.id, localUserId)
            }

            // Asegurar que el usuario local figure una sola vez con su nombre e ícono actual
            val existingLocalIdx = activeMembersFromSnapshot.indexOfFirst { it.userId == localUserId }
            if (existingLocalIdx >= 0) {
                val cur = activeMembersFromSnapshot[existingLocalIdx]
                activeMembersFromSnapshot[existingLocalIdx] = cur.copy(
                    displayName = localDisplayName,
                    avatarIconKey = cleanIcon
                )
            } else if (localUserId !in removedSet && (isJoiningViaInvite || remoteInviteCode == null)) {
                activeMembersFromSnapshot += WorkspaceMember(
                    workspaceId = ws.id,
                    userId = localUserId,
                    displayName = localDisplayName,
                    role = assignedRoleIfJoining ?: WorkspaceRole.ADMIN,
                    joinedAtMillis = now,
                    avatarIconKey = cleanIcon
                )
            }

            // Si viene de sincronización remota, alinear la lista local de miembros exactamente por UID con el servidor
            if (remoteInviteCode != null) {
                val activeUids = activeMembersFromSnapshot.map { it.userId }.toSet()
                val existingLocalMembers = dao.getMembersOnce(ws.id)
                for (localMember in existingLocalMembers) {
                    if (localMember.userId !in activeUids) {
                        dao.deleteMember(ws.id, localMember.userId)
                    }
                }
            }

            dao.insertMembers(
                activeMembersFromSnapshot.map { m ->
                    WorkspaceMemberEntity(
                        workspaceId = ws.id,
                        userId = m.userId,
                        displayName = m.displayName,
                        role = m.role.name,
                        joinedAtMillis = m.joinedAtMillis,
                        avatarIconKey = m.avatarIconKey.ifBlank { "person" }
                    )
                }
            )
            // Propagar el nombre actualizado de cada miembro a sus movimientos locales
            for (m in activeMembersFromSnapshot) {
                if (m.displayName.isNotBlank()) {
                    dao.updateTransactionsCreatedByName(m.userId, m.displayName)
                }
            }

            if (snapshot.periods.isNotEmpty()) {
                dao.insertWorkspacePeriods(
                    snapshot.periods.map { p ->
                        WorkspacePeriodEntity(
                            workspaceId = ws.id,
                            year = p.year,
                            month = p.month,
                            createdAtMillis = p.createdAtMillis
                        )
                    }
                )
            }

            if (snapshot.categories.isNotEmpty()) {
                dao.insertCategories(
                    snapshot.categories.map { c ->
                        CategoryEntity(
                            id = c.id,
                            workspaceId = ws.id,
                            name = c.name,
                            description = c.description,
                            iconKey = c.iconKey,
                            colorHex = c.colorHex,
                            type = c.type.name,
                            isActive = c.isActive
                        )
                    }
                )
            }

            if (snapshot.paymentMethods.isNotEmpty()) {
                dao.insertPaymentMethods(
                    snapshot.paymentMethods.map { pm ->
                        PaymentMethodEntity(
                            id = pm.id,
                            workspaceId = ws.id,
                            name = pm.name,
                            iconKey = pm.iconKey,
                            isActive = pm.isActive
                        )
                    }
                )
            }

            if (snapshot.recurringTemplates.isNotEmpty()) {
                dao.insertRecurringTemplates(
                    snapshot.recurringTemplates.map { t ->
                        RecurringTemplateEntity(
                            id = t.id,
                            workspaceId = ws.id,
                            type = t.type.name,
                            name = t.name,
                            description = t.description,
                            expectedAmountCents = t.expectedAmountCents,
                            categoryId = t.categoryId,
                            frequency = t.frequency.name,
                            customIntervalDays = t.customIntervalDays,
                            startDateEpochDay = t.startDateEpochDay,
                            endDateEpochDay = t.endDateEpochDay,
                            dueDayOfMonth = t.dueDayOfMonth,
                            secondDueDayOfMonth = t.secondDueDayOfMonth,
                            lateFeeCents = t.lateFeeCents,
                            responsibleUserId = t.responsibleUserId,
                            isActive = t.isActive,
                            notes = t.notes,
                            createdBy = t.createdBy,
                            createdAtMillis = t.createdAtMillis,
                            updatedAtMillis = t.updatedAtMillis
                        )
                    }
                )
            }

            if (snapshot.recurringOccurrences.isNotEmpty()) {
                dao.insertRecurringOccurrencesReplace(
                    snapshot.recurringOccurrences.map { o ->
                        RecurringOccurrenceEntity(
                            id = o.id,
                            workspaceId = ws.id,
                            templateId = o.templateId,
                            periodKey = o.periodKey,
                            titleSnapshot = o.titleSnapshot,
                            expectedAmountCents = o.expectedAmountCents,
                            paidAmountCents = o.paidAmountCents,
                            dueDateEpochDay = o.dueDateEpochDay,
                            categoryId = o.categoryId,
                            responsibleUserId = o.responsibleUserId,
                            status = o.status.name,
                            createdAtMillis = o.createdAtMillis,
                            updatedAtMillis = o.updatedAtMillis
                        )
                    }
                )
            }

            if (snapshot.transactions.isNotEmpty()) {
                dao.insertTransactions(
                    snapshot.transactions.map { tx ->
                        TransactionEntity(
                            id = tx.id,
                            workspaceId = ws.id,
                            type = tx.type.name,
                            description = tx.description,
                            amountCents = tx.amountCents,
                            occurredOnEpochDay = tx.occurredOnEpochDay,
                            categoryId = tx.categoryId,
                            paymentMethodId = tx.paymentMethodId,
                            isBilled = tx.isBilled,
                            notes = tx.notes,
                            recurringOccurrenceId = tx.recurringOccurrenceId,
                            createdBy = tx.createdBy,
                            createdByName = tx.createdByName,
                            approvalStatus = tx.approvalStatus.name,
                            reviewedBy = tx.reviewedBy,
                            reviewedAtMillis = tx.reviewedAtMillis,
                            rejectionReason = tx.rejectionReason,
                            createdAtMillis = tx.createdAtMillis,
                            updatedAtMillis = tx.updatedAtMillis
                        )
                    }
                )
            }

            if (snapshot.occurrencePayments.isNotEmpty()) {
                dao.insertOccurrencePayments(
                    snapshot.occurrencePayments.map { p ->
                        OccurrencePaymentEntity(
                            id = p.id,
                            workspaceId = ws.id,
                            occurrenceId = p.occurrenceId,
                            transactionId = p.transactionId,
                            amountCents = p.amountCents,
                            lateFeeCents = p.lateFeeCents,
                            paidOnEpochDay = p.paidOnEpochDay,
                            paymentMethodId = p.paymentMethodId,
                            notes = p.notes,
                            createdBy = p.createdBy,
                            approvalStatus = p.approvalStatus.name,
                            createdAtMillis = p.createdAtMillis
                        )
                    }
                )
            }

            if (snapshot.activityLogs.isNotEmpty()) {
                dao.insertActivityLogs(
                    snapshot.activityLogs.map { l ->
                        ActivityLogEntity(
                            id = l.id,
                            workspaceId = ws.id,
                            actorId = l.actorId,
                            actorName = l.actorName,
                            entityType = l.entityType,
                            entityId = l.entityId,
                            action = l.action,
                            summary = l.summary,
                            createdAtMillis = l.createdAtMillis
                        )
                    }
                )
            }
        }
        return ws
    }

    private suspend fun recalculateOccurrenceTotals(occurrenceId: String, now: Long) {
        val occ = dao.getRecurringOccurrenceById(occurrenceId) ?: return
        val approvedPaid = dao.sumApprovedPaymentsForOccurrence(occurrenceId)
        val currentStatus = runCatching { OccurrenceStatus.valueOf(occ.status) }
            .getOrDefault(OccurrenceStatus.PENDING)
        val nextStatus = FinanceRules.resolveOccurrenceStatus(
            expectedAmountCents = occ.expectedAmountCents,
            approvedPaidAmountCents = approvedPaid,
            currentStatus = currentStatus
        )
        dao.updateOccurrencePaymentTotals(
            occurrenceId = occurrenceId,
            paidAmountCents = approvedPaid,
            status = nextStatus.name,
            updatedAtMillis = now
        )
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
    joinedAtMillis = joinedAtMillis,
    avatarIconKey = avatarIconKey.ifBlank { "person" }
)

private fun WorkspacePeriodEntity.toDomain() = WorkspacePeriod(
    workspaceId = workspaceId,
    year = year,
    month = month,
    createdAtMillis = createdAtMillis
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
    isBilled = isBilled,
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

private fun RecurringTemplateEntity.toDomain() = RecurringTemplate(
    id = id,
    workspaceId = workspaceId,
    type = runCatching { TransactionType.valueOf(type) }.getOrDefault(TransactionType.EXPENSE),
    name = name,
    description = description,
    expectedAmountCents = expectedAmountCents,
    categoryId = categoryId,
    frequency = runCatching { RecurringFrequency.valueOf(frequency) }.getOrDefault(RecurringFrequency.MONTHLY),
    customIntervalDays = customIntervalDays,
    startDateEpochDay = startDateEpochDay,
    endDateEpochDay = endDateEpochDay,
    dueDayOfMonth = dueDayOfMonth,
    secondDueDayOfMonth = secondDueDayOfMonth,
    lateFeeCents = lateFeeCents,
    responsibleUserId = responsibleUserId,
    isActive = isActive,
    notes = notes,
    createdBy = createdBy,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

private fun RecurringOccurrenceEntity.toDomain() = RecurringOccurrence(
    id = id,
    workspaceId = workspaceId,
    templateId = templateId,
    periodKey = periodKey,
    titleSnapshot = titleSnapshot,
    expectedAmountCents = expectedAmountCents,
    paidAmountCents = paidAmountCents,
    dueDateEpochDay = dueDateEpochDay,
    categoryId = categoryId,
    responsibleUserId = responsibleUserId,
    status = runCatching { OccurrenceStatus.valueOf(status) }.getOrDefault(OccurrenceStatus.PENDING),
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

private fun OccurrencePaymentEntity.toDomain() = OccurrencePayment(
    id = id,
    workspaceId = workspaceId,
    occurrenceId = occurrenceId,
    transactionId = transactionId,
    amountCents = amountCents,
    lateFeeCents = lateFeeCents,
    paidOnEpochDay = paidOnEpochDay,
    paymentMethodId = paymentMethodId,
    notes = notes,
    createdBy = createdBy,
    approvalStatus = runCatching { ApprovalStatus.valueOf(approvalStatus) }.getOrDefault(ApprovalStatus.APPROVED),
    createdAtMillis = createdAtMillis
)
