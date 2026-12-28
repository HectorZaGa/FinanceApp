package com.hectorzaga.financeapp.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.hectorzaga.financeapp.MainActivity
import com.hectorzaga.financeapp.R
import com.hectorzaga.financeapp.data.local.FinanceDatabase
import com.hectorzaga.financeapp.domain.model.CurrencyCode
import com.hectorzaga.financeapp.domain.model.TransactionType
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class RecurringReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!hasNotificationPermission(applicationContext)) {
            return Result.success()
        }
        ensureChannel(applicationContext)

        val db = FinanceDatabase.getInstance(applicationContext)
        val dao = db.financeDao()

        val workspacesById = dao.getAllWorkspacesOnce().associateBy { it.id }
        val templatesById = dao.getAllRecurringTemplatesOnce().associateBy { it.id }
        val openOccurrences = dao.getAllOpenOccurrencesOnce()

        val today = LocalDate.now()
        val todayEpoch = today.toEpochDay()
        val dedupPrefs = applicationContext.getSharedPreferences(DEDUP_PREFS, Context.MODE_PRIVATE)
        val todayTag = today.toString()

        val reminderOffsets = setOf(7L, 2L, 1L, 0L)

        for (occ in openOccurrences) {
            val remainingCents = (occ.expectedAmountCents - occ.paidAmountCents).coerceAtLeast(0L)
            if (remainingCents <= 0L) continue

            val daysUntilDue = occ.dueDateEpochDay - todayEpoch
            val isOverdue = daysUntilDue < 0L
            if (!isOverdue && daysUntilDue !in reminderOffsets) continue

            val dedupKey = "${occ.id}_${todayTag}_$daysUntilDue"
            if (dedupPrefs.getBoolean(dedupKey, false)) continue

            val workspace = workspacesById[occ.workspaceId]
            val currency = runCatching {
                CurrencyCode.valueOf(workspace?.currencyCode ?: CurrencyCode.PEN.name)
            }.getOrDefault(CurrencyCode.PEN)

            val template = templatesById[occ.templateId]
            val isIncome = template?.type == TransactionType.INCOME.name
            val lateFeeCents = if (!isIncome) (template?.lateFeeCents ?: 0L) else 0L

            val amountLabel = currency.formatCents(remainingCents)
            val wsPrefix = workspace?.name?.let { "[$it] " } ?: ""

            val (title, body) = if (isIncome) {
                val whenText = when (daysUntilDue) {
                    7L -> "en 1 semana"
                    2L -> "en 2 días"
                    1L -> "mañana"
                    0L -> "hoy"
                    else -> "hace ${-daysUntilDue} día(s)"
                }
                val t = if (isOverdue) {
                    "${wsPrefix}Ingreso pendiente: ${occ.titleSnapshot}"
                } else {
                    "${wsPrefix}Ingreso esperado $whenText: ${occ.titleSnapshot}"
                }
                val b = "Monto esperado: $amountLabel. Toca para confirmar cuando lo recibas."
                t to b
            } else {
                val whenText = when (daysUntilDue) {
                    7L -> "vence en 1 semana"
                    2L -> "vence en 2 días"
                    1L -> "vence mañana"
                    0L -> "vence hoy"
                    else -> "venció hace ${-daysUntilDue} día(s)"
                }
                val t = if (isOverdue) {
                    "${wsPrefix}Gasto vencido: ${occ.titleSnapshot}"
                } else {
                    "${wsPrefix}Recordatorio de pago: ${occ.titleSnapshot}"
                }
                val lateFeeHint = if (isOverdue && lateFeeCents > 0L) {
                    " · Mora estimada: ${currency.formatCents(lateFeeCents)}"
                } else ""
                val b = "${occ.titleSnapshot} $whenText ($amountLabel)$lateFeeHint. Toca para registrar el gasto."
                t to b
            }

            postNotification(
                context = applicationContext,
                notificationId = occ.id.hashCode(),
                title = title,
                body = body
            )
            dedupPrefs.edit().putBoolean(dedupKey, true).apply()
        }

        return Result.success()
    }

    private fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Recordatorios financieros",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Avisos de vencimientos de gastos fijos e ingresos esperados (7 días, 2 días, 1 día y mismo día)."
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun postNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    companion object {
        private const val CHANNEL_ID = "finance_recurring_reminders"
        private const val DEDUP_PREFS = "finance_reminder_dedup"
    }
}

object RecurringReminderScheduler {

    private const val PERIODIC_WORK_NAME = "finance_daily_recurring_reminders"
    private const val IMMEDIATE_WORK_NAME = "finance_immediate_recurring_reminders"

    fun scheduleDaily(context: Context) {
        val request = PeriodicWorkRequestBuilder<RecurringReminderWorker>(
            repeatInterval = 12,
            repeatIntervalTimeUnit = TimeUnit.HOURS
        ).build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun triggerImmediateCheck(context: Context) {
        val request = OneTimeWorkRequestBuilder<RecurringReminderWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }
}
