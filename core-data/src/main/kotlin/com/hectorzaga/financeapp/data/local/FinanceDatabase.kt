// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
import com.hectorzaga.financeapp.data.local.entity.WorkspacePeriodEntity

@Database(
    entities = [
        WorkspaceEntity::class,
        WorkspaceMemberEntity::class,
        WorkspacePeriodEntity::class,
        CategoryEntity::class,
        PaymentMethodEntity::class,
        TransactionEntity::class,
        RecurringTemplateEntity::class,
        RecurringOccurrenceEntity::class,
        OccurrencePaymentEntity::class,
        ActivityLogEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class FinanceDatabase : RoomDatabase() {
    abstract fun financeDao(): FinanceDao

    companion object {
        @Volatile
        private var instance: FinanceDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `workspace_periods` (
                        `workspaceId` TEXT NOT NULL,
                        `year` INTEGER NOT NULL,
                        `month` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`workspaceId`, `year`, `month`),
                        FOREIGN KEY(`workspaceId`) REFERENCES `workspaces`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_workspace_periods_workspaceId` ON `workspace_periods` (`workspaceId`)"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `recurring_templates` ADD COLUMN `secondDueDayOfMonth` INTEGER")
                db.execSQL("ALTER TABLE `recurring_templates` ADD COLUMN `lateFeeCents` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `occurrence_payments` ADD COLUMN `lateFeeCents` INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `isBilled` INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `workspace_members` ADD COLUMN `avatarIconKey` TEXT NOT NULL DEFAULT 'person'")
            }
        }

        fun getInstance(context: Context): FinanceDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FinanceDatabase::class.java,
                    "finance_app.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { instance = it }
            }
    }
}
