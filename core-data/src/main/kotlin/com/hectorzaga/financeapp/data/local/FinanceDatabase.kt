package com.hectorzaga.financeapp.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.hectorzaga.financeapp.data.local.dao.FinanceDao
import com.hectorzaga.financeapp.data.local.entity.ActivityLogEntity
import com.hectorzaga.financeapp.data.local.entity.CategoryEntity
import com.hectorzaga.financeapp.data.local.entity.OccurrencePaymentEntity
import com.hectorzaga.financeapp.data.local.entity.PaymentMethodEntity
import com.hectorzaga.financeapp.data.local.entity.RecurringOccurrenceEntity
import com.hectorzaga.financeapp.data.local.entity.RecurringTemplateEntity
import com.hectorzaga.financeapp.data.local.entity.TransactionEntity
import com.hectorzaga.financeapp.data.local.entity.WorkspaceEntity
import com.hectorzaga.financeapp.data.local.entity.WorkspaceMemberEntity

@Database(
    entities = [
        WorkspaceEntity::class,
        WorkspaceMemberEntity::class,
        CategoryEntity::class,
        PaymentMethodEntity::class,
        TransactionEntity::class,
        RecurringTemplateEntity::class,
        RecurringOccurrenceEntity::class,
        OccurrencePaymentEntity::class,
        ActivityLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class FinanceDatabase : RoomDatabase() {
    abstract fun financeDao(): FinanceDao

    companion object {
        @Volatile
        private var instance: FinanceDatabase? = null

        fun getInstance(context: Context): FinanceDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FinanceDatabase::class.java,
                    "finance_app.db"
                ).build().also { instance = it }
            }
    }
}
