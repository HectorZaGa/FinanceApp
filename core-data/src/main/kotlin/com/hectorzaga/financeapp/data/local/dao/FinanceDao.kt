// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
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
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceDao {

    // Workspaces
    @Query("SELECT * FROM workspaces ORDER BY createdAtMillis ASC")
    fun observeWorkspaces(): Flow<List<WorkspaceEntity>>

    @Query("SELECT * FROM workspaces ORDER BY createdAtMillis ASC")
    suspend fun getAllWorkspacesOnce(): List<WorkspaceEntity>

    @Query("SELECT * FROM workspaces ORDER BY createdAtMillis ASC LIMIT 1")
    suspend fun getFirstWorkspace(): WorkspaceEntity?

    @Query("SELECT * FROM workspaces WHERE id = :workspaceId LIMIT 1")
    suspend fun getWorkspaceById(workspaceId: String): WorkspaceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkspace(workspace: WorkspaceEntity)

    @Query("UPDATE workspaces SET name = :newName, updatedAtMillis = :updatedAt WHERE id = :workspaceId")
    suspend fun updateWorkspaceName(workspaceId: String, newName: String, updatedAt: Long)

    @Query("UPDATE workspaces SET isShared = :isShared, updatedAtMillis = :updatedAt WHERE id = :workspaceId")
    suspend fun updateWorkspaceSharedFlag(workspaceId: String, isShared: Boolean, updatedAt: Long)

    @Query("UPDATE workspaces SET isShared = 1, inviteCode = :inviteCode, updatedAtMillis = :updatedAt WHERE id = :workspaceId")
    suspend fun updateWorkspaceInviteCode(workspaceId: String, inviteCode: String, updatedAt: Long)

    @Query("DELETE FROM occurrence_payments WHERE workspaceId = :workspaceId")
    suspend fun deleteOccurrencePaymentsByWorkspace(workspaceId: String)

    @Query("DELETE FROM transactions WHERE workspaceId = :workspaceId")
    suspend fun deleteTransactionsByWorkspace(workspaceId: String)

    @Query("DELETE FROM recurring_occurrences WHERE workspaceId = :workspaceId")
    suspend fun deleteRecurringOccurrencesByWorkspace(workspaceId: String)

    @Query("DELETE FROM recurring_templates WHERE workspaceId = :workspaceId")
    suspend fun deleteRecurringTemplatesByWorkspace(workspaceId: String)

    @Query("DELETE FROM categories WHERE workspaceId = :workspaceId")
    suspend fun deleteCategoriesByWorkspace(workspaceId: String)

    @Query("DELETE FROM payment_methods WHERE workspaceId = :workspaceId")
    suspend fun deletePaymentMethodsByWorkspace(workspaceId: String)

    @Query("DELETE FROM workspace_periods WHERE workspaceId = :workspaceId")
    suspend fun deleteWorkspacePeriodsByWorkspace(workspaceId: String)

    @Query("DELETE FROM activity_logs WHERE workspaceId = :workspaceId")
    suspend fun deleteActivityLogsByWorkspace(workspaceId: String)

    @Query("DELETE FROM workspace_members WHERE workspaceId = :workspaceId")
    suspend fun deleteMembersByWorkspace(workspaceId: String)

    @Query("DELETE FROM workspaces WHERE id = :workspaceId")
    suspend fun deleteWorkspaceById(workspaceId: String)

    // Members
    @Query("SELECT * FROM workspace_members WHERE workspaceId = :workspaceId ORDER BY joinedAtMillis ASC")
    fun observeMembers(workspaceId: String): Flow<List<WorkspaceMemberEntity>>

    @Query("SELECT COUNT(*) FROM workspace_members WHERE workspaceId = :workspaceId")
    suspend fun countMembers(workspaceId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: WorkspaceMemberEntity)

    @Query("UPDATE workspace_members SET role = :newRole WHERE workspaceId = :workspaceId AND userId = :userId")
    suspend fun updateMemberRole(workspaceId: String, userId: String, newRole: String)

    @Query("UPDATE workspace_members SET displayName = :displayName, avatarIconKey = :avatarIconKey WHERE workspaceId = :workspaceId AND userId = :userId")
    suspend fun updateMemberProfile(workspaceId: String, userId: String, displayName: String, avatarIconKey: String)

    @Query("UPDATE workspace_members SET displayName = :displayName, avatarIconKey = :avatarIconKey WHERE userId = :userId")
    suspend fun updateMemberProfileAcrossWorkspaces(userId: String, displayName: String, avatarIconKey: String)

    @Query("UPDATE transactions SET createdByName = :displayName WHERE createdBy = :userId")
    suspend fun updateTransactionsCreatedByName(userId: String, displayName: String)

    @Query("DELETE FROM workspace_members WHERE workspaceId = :workspaceId AND userId = :userId")
    suspend fun deleteMember(workspaceId: String, userId: String)

    @Query("SELECT * FROM activity_logs WHERE workspaceId = :workspaceId AND entityType = 'member' AND action = 'removed'")
    suspend fun getMemberRemovalLogsOnce(workspaceId: String): List<ActivityLogEntity>

    @Query("DELETE FROM activity_logs WHERE workspaceId = :workspaceId AND entityType = 'member' AND action = 'removed' AND entityId = :userId")
    suspend fun clearMemberRemovalLogs(workspaceId: String, userId: String)

    // Migración de userId (cuando se adopta UUID determinista del dispositivo)
    @Query("UPDATE workspaces SET createdBy = :newUserId WHERE createdBy = :oldUserId")
    suspend fun migrateWorkspaceCreatedBy(oldUserId: String, newUserId: String)

    @Query("UPDATE transactions SET createdBy = :newUserId, createdByName = :displayName WHERE createdBy = :oldUserId")
    suspend fun migrateTransactionsCreatedBy(oldUserId: String, newUserId: String, displayName: String)

    @Query("UPDATE transactions SET reviewedBy = :newUserId WHERE reviewedBy = :oldUserId")
    suspend fun migrateTransactionsReviewedBy(oldUserId: String, newUserId: String)

    @Query("UPDATE recurring_templates SET createdBy = :newUserId WHERE createdBy = :oldUserId")
    suspend fun migrateTemplatesCreatedBy(oldUserId: String, newUserId: String)

    @Query("UPDATE recurring_templates SET responsibleUserId = :newUserId WHERE responsibleUserId = :oldUserId")
    suspend fun migrateTemplatesResponsible(oldUserId: String, newUserId: String)

    @Query("UPDATE recurring_occurrences SET responsibleUserId = :newUserId WHERE responsibleUserId = :oldUserId")
    suspend fun migrateOccurrencesResponsible(oldUserId: String, newUserId: String)

    @Query("UPDATE occurrence_payments SET createdBy = :newUserId WHERE createdBy = :oldUserId")
    suspend fun migratePaymentsCreatedBy(oldUserId: String, newUserId: String)

    @Query("UPDATE activity_logs SET actorId = :newUserId, actorName = :displayName WHERE actorId = :oldUserId")
    suspend fun migrateActivityLogsActor(oldUserId: String, newUserId: String, displayName: String)

    // Workspace monthly periods
    @Query("SELECT * FROM workspace_periods WHERE workspaceId = :workspaceId ORDER BY year ASC, month ASC")
    fun observeWorkspacePeriods(workspaceId: String): Flow<List<WorkspacePeriodEntity>>

    @Query("SELECT * FROM workspace_periods WHERE workspaceId = :workspaceId ORDER BY year ASC, month ASC")
    suspend fun getWorkspacePeriodsOnce(workspaceId: String): List<WorkspacePeriodEntity>

    @Query("SELECT COUNT(*) FROM workspace_periods WHERE workspaceId = :workspaceId")
    suspend fun countWorkspacePeriods(workspaceId: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertWorkspacePeriodIgnore(period: WorkspacePeriodEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertWorkspacePeriods(periods: List<WorkspacePeriodEntity>)

    // Categories
    @Query("SELECT * FROM categories WHERE workspaceId = :workspaceId ORDER BY type ASC, isActive DESC, name ASC")
    fun observeCategories(workspaceId: String): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE id = :categoryId LIMIT 1")
    suspend fun getCategoryById(categoryId: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Query(
        """
        UPDATE categories
        SET name = :name, description = :description, iconKey = :iconKey, colorHex = :colorHex
        WHERE id = :categoryId
        """
    )
    suspend fun updateCategory(
        categoryId: String,
        name: String,
        description: String,
        iconKey: String,
        colorHex: String
    )

    @Query("UPDATE categories SET isActive = :isActive WHERE id = :categoryId")
    suspend fun setCategoryActive(categoryId: String, isActive: Boolean)

    @Query("SELECT COUNT(*) FROM transactions WHERE categoryId = :categoryId")
    suspend fun countTransactionsForCategory(categoryId: String): Int

    @Query("SELECT COUNT(*) FROM recurring_templates WHERE categoryId = :categoryId")
    suspend fun countTemplatesForCategory(categoryId: String): Int

    @Query("DELETE FROM categories WHERE id = :categoryId")
    suspend fun deleteCategory(categoryId: String)

    // Payment methods
    @Query("SELECT * FROM payment_methods WHERE workspaceId = :workspaceId ORDER BY isActive DESC, name ASC")
    fun observePaymentMethods(workspaceId: String): Flow<List<PaymentMethodEntity>>

    @Query("SELECT * FROM payment_methods WHERE id = :paymentMethodId LIMIT 1")
    suspend fun getPaymentMethodById(paymentMethodId: String): PaymentMethodEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPaymentMethod(method: PaymentMethodEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPaymentMethods(methods: List<PaymentMethodEntity>)

    @Query("UPDATE payment_methods SET name = :name, iconKey = :iconKey WHERE id = :paymentMethodId")
    suspend fun updatePaymentMethod(paymentMethodId: String, name: String, iconKey: String)

    @Query("UPDATE payment_methods SET isActive = :isActive WHERE id = :paymentMethodId")
    suspend fun setPaymentMethodActive(paymentMethodId: String, isActive: Boolean)

    @Query("SELECT COUNT(*) FROM transactions WHERE paymentMethodId = :paymentMethodId")
    suspend fun countTransactionsForPaymentMethod(paymentMethodId: String): Int

    @Query("SELECT COUNT(*) FROM occurrence_payments WHERE paymentMethodId = :paymentMethodId")
    suspend fun countPaymentsForPaymentMethod(paymentMethodId: String): Int

    @Query("DELETE FROM payment_methods WHERE id = :paymentMethodId")
    suspend fun deletePaymentMethod(paymentMethodId: String)

    // Transactions
    @Query("SELECT * FROM transactions WHERE workspaceId = :workspaceId ORDER BY occurredOnEpochDay DESC, createdAtMillis DESC")
    fun observeTransactions(workspaceId: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :transactionId LIMIT 1")
    suspend fun getTransactionById(transactionId: String): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity)

    @Query(
        """
        UPDATE transactions
        SET type = :type,
            description = :description,
            amountCents = :amountCents,
            occurredOnEpochDay = :occurredOnEpochDay,
            categoryId = :categoryId,
            paymentMethodId = :paymentMethodId,
            isBilled = :isBilled,
            notes = :notes,
            approvalStatus = :approvalStatus,
            rejectionReason = :rejectionReason,
            updatedAtMillis = :updatedAtMillis
        WHERE id = :transactionId
        """
    )
    suspend fun updateTransaction(
        transactionId: String,
        type: String,
        description: String,
        amountCents: Long,
        occurredOnEpochDay: Long,
        categoryId: String,
        paymentMethodId: String,
        isBilled: Boolean,
        notes: String,
        approvalStatus: String,
        rejectionReason: String?,
        updatedAtMillis: Long
    )

    @Query("DELETE FROM transactions WHERE id = :transactionId")
    suspend fun deleteTransaction(transactionId: String)

    @Query(
        """
        UPDATE transactions
        SET approvalStatus = :status,
            reviewedBy = :reviewerId,
            reviewedAtMillis = :reviewedAt,
            rejectionReason = :rejectionReason,
            updatedAtMillis = :reviewedAt
        WHERE id = :transactionId
        """
    )
    suspend fun updateTransactionApproval(
        transactionId: String,
        status: String,
        reviewerId: String,
        reviewedAt: Long,
        rejectionReason: String?
    )

    // Activity logs
    @Query("SELECT * FROM activity_logs WHERE workspaceId = :workspaceId ORDER BY createdAtMillis DESC LIMIT :limit")
    fun observeActivityLogs(workspaceId: String, limit: Int): Flow<List<ActivityLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivityLog(log: ActivityLogEntity)

    // Recurring templates
    @Query("SELECT * FROM recurring_templates WHERE workspaceId = :workspaceId ORDER BY isActive DESC, name ASC")
    fun observeRecurringTemplates(workspaceId: String): Flow<List<RecurringTemplateEntity>>

    @Query("SELECT * FROM recurring_templates WHERE workspaceId = :workspaceId AND isActive = 1")
    suspend fun getActiveRecurringTemplates(workspaceId: String): List<RecurringTemplateEntity>

    @Query("SELECT * FROM recurring_templates WHERE id = :templateId LIMIT 1")
    suspend fun getRecurringTemplateById(templateId: String): RecurringTemplateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurringTemplate(template: RecurringTemplateEntity)

    @Query(
        """
        UPDATE recurring_templates
        SET name = :name,
            description = :description,
            expectedAmountCents = :expectedAmountCents,
            categoryId = :categoryId,
            frequency = :frequency,
            customIntervalDays = :customIntervalDays,
            endDateEpochDay = :endDateEpochDay,
            dueDayOfMonth = :dueDayOfMonth,
            secondDueDayOfMonth = :secondDueDayOfMonth,
            lateFeeCents = :lateFeeCents,
            responsibleUserId = :responsibleUserId,
            isActive = :isActive,
            notes = :notes,
            updatedAtMillis = :updatedAtMillis
        WHERE id = :templateId
        """
    )
    suspend fun updateRecurringTemplate(
        templateId: String,
        name: String,
        description: String,
        expectedAmountCents: Long,
        categoryId: String,
        frequency: String,
        customIntervalDays: Int?,
        endDateEpochDay: Long?,
        dueDayOfMonth: Int,
        secondDueDayOfMonth: Int?,
        lateFeeCents: Long,
        responsibleUserId: String?,
        isActive: Boolean,
        notes: String,
        updatedAtMillis: Long
    )

    @Query("SELECT * FROM recurring_templates")
    suspend fun getAllRecurringTemplatesOnce(): List<RecurringTemplateEntity>

    @Query("SELECT * FROM recurring_occurrences WHERE status IN ('PENDING', 'PARTIAL')")
    suspend fun getAllOpenOccurrencesOnce(): List<RecurringOccurrenceEntity>

    @Query("UPDATE recurring_templates SET isActive = :isActive, updatedAtMillis = :updatedAtMillis WHERE id = :templateId")
    suspend fun setRecurringTemplateActive(templateId: String, isActive: Boolean, updatedAtMillis: Long)

    // Recurring occurrences
    @Query("SELECT * FROM recurring_occurrences WHERE workspaceId = :workspaceId ORDER BY dueDateEpochDay DESC, titleSnapshot ASC")
    fun observeRecurringOccurrences(workspaceId: String): Flow<List<RecurringOccurrenceEntity>>

    @Query("SELECT * FROM recurring_occurrences WHERE id = :occurrenceId LIMIT 1")
    suspend fun getRecurringOccurrenceById(occurrenceId: String): RecurringOccurrenceEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRecurringOccurrencesIgnore(occurrences: List<RecurringOccurrenceEntity>)

    @Query(
        """
        UPDATE recurring_occurrences
        SET titleSnapshot = :titleSnapshot,
            expectedAmountCents = :expectedAmountCents,
            categoryId = :categoryId,
            responsibleUserId = :responsibleUserId,
            updatedAtMillis = :updatedAtMillis
        WHERE templateId = :templateId
          AND status = 'PENDING'
          AND paidAmountCents = 0
          AND dueDateEpochDay >= :fromEpochDay
        """
    )
    suspend fun updatePendingOccurrencesFrom(
        templateId: String,
        fromEpochDay: Long,
        titleSnapshot: String,
        expectedAmountCents: Long,
        categoryId: String,
        responsibleUserId: String?,
        updatedAtMillis: Long
    )

    @Query(
        """
        UPDATE recurring_occurrences
        SET paidAmountCents = :paidAmountCents,
            status = :status,
            updatedAtMillis = :updatedAtMillis
        WHERE id = :occurrenceId
        """
    )
    suspend fun updateOccurrencePaymentTotals(
        occurrenceId: String,
        paidAmountCents: Long,
        status: String,
        updatedAtMillis: Long
    )

    // Occurrence payments
    @Query("SELECT * FROM occurrence_payments WHERE workspaceId = :workspaceId ORDER BY paidOnEpochDay DESC, createdAtMillis DESC")
    fun observeOccurrencePayments(workspaceId: String): Flow<List<OccurrencePaymentEntity>>

    @Query("SELECT * FROM occurrence_payments WHERE id = :paymentId LIMIT 1")
    suspend fun getOccurrencePaymentById(paymentId: String): OccurrencePaymentEntity?

    @Query("SELECT * FROM occurrence_payments WHERE transactionId = :transactionId LIMIT 1")
    suspend fun getOccurrencePaymentByTransactionId(transactionId: String): OccurrencePaymentEntity?

    @Query("SELECT COALESCE(SUM(amountCents), 0) FROM occurrence_payments WHERE occurrenceId = :occurrenceId AND approvalStatus = 'APPROVED'")
    suspend fun sumApprovedPaymentsForOccurrence(occurrenceId: String): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOccurrencePayment(payment: OccurrencePaymentEntity)

    @Query("UPDATE occurrence_payments SET approvalStatus = :status WHERE transactionId = :transactionId")
    suspend fun updateOccurrencePaymentApprovalByTx(transactionId: String, status: String)

    @Query("DELETE FROM occurrence_payments WHERE id = :paymentId")
    suspend fun deleteOccurrencePayment(paymentId: String)

    // Snapshot / Sync queries
    @Query("SELECT * FROM workspace_members WHERE workspaceId = :workspaceId")
    suspend fun getMembersOnce(workspaceId: String): List<WorkspaceMemberEntity>

    @Query("SELECT * FROM categories WHERE workspaceId = :workspaceId")
    suspend fun getCategoriesOnce(workspaceId: String): List<CategoryEntity>

    @Query("SELECT * FROM payment_methods WHERE workspaceId = :workspaceId")
    suspend fun getPaymentMethodsOnce(workspaceId: String): List<PaymentMethodEntity>

    @Query("SELECT * FROM transactions WHERE workspaceId = :workspaceId")
    suspend fun getTransactionsOnce(workspaceId: String): List<TransactionEntity>

    @Query("SELECT * FROM recurring_templates WHERE workspaceId = :workspaceId")
    suspend fun getRecurringTemplatesOnce(workspaceId: String): List<RecurringTemplateEntity>

    @Query("SELECT * FROM recurring_occurrences WHERE workspaceId = :workspaceId")
    suspend fun getRecurringOccurrencesOnce(workspaceId: String): List<RecurringOccurrenceEntity>

    @Query("SELECT * FROM occurrence_payments WHERE workspaceId = :workspaceId")
    suspend fun getOccurrencePaymentsOnce(workspaceId: String): List<OccurrencePaymentEntity>

    @Query("SELECT * FROM activity_logs WHERE workspaceId = :workspaceId ORDER BY createdAtMillis DESC LIMIT 100")
    suspend fun getActivityLogsOnce(workspaceId: String): List<ActivityLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMembers(members: List<WorkspaceMemberEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(transactions: List<TransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurringTemplates(templates: List<RecurringTemplateEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurringOccurrencesReplace(occurrences: List<RecurringOccurrenceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOccurrencePayments(payments: List<OccurrencePaymentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivityLogs(logs: List<ActivityLogEntity>)
}
