package com.hectorzaga.financeapp.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.hectorzaga.financeapp.data.local.entity.ActivityLogEntity
import com.hectorzaga.financeapp.data.local.entity.CategoryEntity
import com.hectorzaga.financeapp.data.local.entity.PaymentMethodEntity
import com.hectorzaga.financeapp.data.local.entity.TransactionEntity
import com.hectorzaga.financeapp.data.local.entity.WorkspaceEntity
import com.hectorzaga.financeapp.data.local.entity.WorkspaceMemberEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceDao {

    @Query("SELECT * FROM workspaces ORDER BY createdAtMillis ASC")
    fun observeWorkspaces(): Flow<List<WorkspaceEntity>>

    @Query("SELECT * FROM workspaces ORDER BY createdAtMillis ASC LIMIT 1")
    suspend fun getFirstWorkspace(): WorkspaceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkspace(workspace: WorkspaceEntity)

    @Query("UPDATE workspaces SET name = :newName, updatedAtMillis = :updatedAt WHERE id = :workspaceId")
    suspend fun updateWorkspaceName(workspaceId: String, newName: String, updatedAt: Long)

    @Query("UPDATE workspaces SET isShared = :isShared, updatedAtMillis = :updatedAt WHERE id = :workspaceId")
    suspend fun updateWorkspaceSharedFlag(workspaceId: String, isShared: Boolean, updatedAt: Long)

    @Query("SELECT * FROM workspace_members WHERE workspaceId = :workspaceId ORDER BY joinedAtMillis ASC")
    fun observeMembers(workspaceId: String): Flow<List<WorkspaceMemberEntity>>

    @Query("SELECT COUNT(*) FROM workspace_members WHERE workspaceId = :workspaceId")
    suspend fun countMembers(workspaceId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: WorkspaceMemberEntity)

    @Query("UPDATE workspace_members SET role = :newRole WHERE workspaceId = :workspaceId AND userId = :userId")
    suspend fun updateMemberRole(workspaceId: String, userId: String, newRole: String)

    @Query("DELETE FROM workspace_members WHERE workspaceId = :workspaceId AND userId = :userId")
    suspend fun deleteMember(workspaceId: String, userId: String)

    @Query("SELECT * FROM categories WHERE workspaceId = :workspaceId ORDER BY type ASC, name ASC")
    fun observeCategories(workspaceId: String): Flow<List<CategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Query("SELECT * FROM payment_methods WHERE workspaceId = :workspaceId ORDER BY name ASC")
    fun observePaymentMethods(workspaceId: String): Flow<List<PaymentMethodEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPaymentMethods(methods: List<PaymentMethodEntity>)

    @Query("SELECT * FROM transactions WHERE workspaceId = :workspaceId ORDER BY occurredOnEpochDay DESC, createdAtMillis DESC")
    fun observeTransactions(workspaceId: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :transactionId LIMIT 1")
    suspend fun getTransactionById(transactionId: String): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity)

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

    @Query("SELECT * FROM activity_logs WHERE workspaceId = :workspaceId ORDER BY createdAtMillis DESC LIMIT :limit")
    fun observeActivityLogs(workspaceId: String, limit: Int): Flow<List<ActivityLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivityLog(log: ActivityLogEntity)
}
