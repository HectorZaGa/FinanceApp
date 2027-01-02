// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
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
import com.hectorzaga.financeapp.data.preferences.LocalPreferencesStore
import com.hectorzaga.financeapp.domain.model.CurrencyCode
import com.hectorzaga.financeapp.domain.model.TransactionType
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.TimeUnit

class RecurringReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!hasNotificationPermission(applicationContext)) {
            return Result.success()
        }
        val notifPrefs = LocalPreferencesStore.readNotificationPreferences(applicationContext)
        if (!notifPrefs.enabled) {
            return Result.success()
        }

        ensureChannels(applicationContext)

        val db = FinanceDatabase.getInstance(applicationContext)
        val dao = db.financeDao()

        val workspacesById = dao.getAllWorkspacesOnce().associateBy { it.id }
        val templatesById = dao.getAllRecurringTemplatesOnce().associateBy { it.id }
        val openOccurrences = dao.getAllOpenOccurrencesOnce()

        val today = LocalDate.now()
        val nowTime = LocalTime.now()
        val todayEpoch = today.toEpochDay()
        val dedupPrefs = applicationContext.getSharedPreferences(DEDUP_PREFS, Context.MODE_PRIVATE)
        val todayTag = today.toString()

        for (occ in openOccurrences) {
            val remainingCents = (occ.expectedAmountCents - occ.paidAmountCents).coerceAtLeast(0L)
            if (remainingCents <= 0L) continue

            val workspace = workspacesById[occ.workspaceId]
            val currency = runCatching {
                CurrencyCode.valueOf(workspace?.currencyCode ?: CurrencyCode.PEN.name)
            }.getOrDefault(CurrencyCode.PEN)

            val template = templatesById[occ.templateId]
            val isIncome = template?.type == TransactionType.INCOME.name
            val lateFeeCents = if (!isIncome) (template?.lateFeeCents ?: 0L) else 0L
            val amountLabel = currency.formatCents(remainingCents)
            val wsPrefix = workspace?.name?.let { "[$it] " } ?: ""

            val daysUntilDue = occ.dueDateEpochDay - todayEpoch
            if (daysUntilDue < 0L) {
                val notifyOverdue = if (isIncome) notifPrefs.notifyOverdueIncomes else notifPrefs.notifyOverdueExpenses
                if (!notifyOverdue) continue

                val dedupKey = "${occ.id}_${todayTag}_overdue"
                if (dedupPrefs.getBoolean(dedupKey, false)) continue

                val overdueDays = -daysUntilDue
                val (title, body) = if (isIncome) {
                    "${wsPrefix}Ingreso pendiente: ${occ.titleSnapshot}" to
                        "Esperado hace $overdueDays día(s) · $amountLabel. Toca para confirmar cuando lo recibas."
                } else {
                    val lateFeeHint = if (lateFeeCents > 0L) {
                        " · Mora estimada: ${currency.formatCents(lateFeeCents)}"
                    } else ""
                    "${wsPrefix}Gasto vencido: ${occ.titleSnapshot}" to
                        "${occ.titleSnapshot} venció hace $overdueDays día(s) ($amountLabel)$lateFeeHint. Toca para registrar el gasto."
                }

                postNotification(
                    context = applicationContext,
                    notificationId = "${occ.id}_overdue".hashCode(),
                    title = title,
                    body = body
                )
                dedupPrefs.edit().putBoolean(dedupKey, true).apply()
            } else {
                val rules = (if (isIncome) notifPrefs.incomeReminders else notifPrefs.expenseReminders)
                    .filter { it.enabled && it.daysBefore.toLong() == daysUntilDue }

                for (rule in rules) {
                    val triggerTime = LocalTime.of(rule.hour.coerceIn(0, 23), rule.minute.coerceIn(0, 59))
                    if (nowTime.isBefore(triggerTime)) continue

                    val dedupKey = "${occ.id}_${todayTag}_${rule.id}"
                    if (dedupPrefs.getBoolean(dedupKey, false)) continue

                    val whenText = formatDaysUntil(daysUntilDue, isIncome)
                    val (title, body) = if (isIncome) {
                        "${wsPrefix}Ingreso esperado $whenText: ${occ.titleSnapshot}" to
                            "Monto esperado: $amountLabel. Toca para confirmar cuando lo recibas."
                    } else {
                        "${wsPrefix}Recordatorio de pago: ${occ.titleSnapshot}" to
                            "${occ.titleSnapshot} $whenText ($amountLabel). Toca para registrar el gasto."
                    }

                    postNotification(
                        context = applicationContext,
                        notificationId = "${occ.id}_${rule.id}".hashCode(),
                        title = title,
                        body = body,
                        ringAlarm = rule.ringAlarm
                    )
                    dedupPrefs.edit().putBoolean(dedupKey, true).apply()
                }
            }
        }

        return Result.success()
    }

    private fun formatDaysUntil(daysUntilDue: Long, isIncome: Boolean): String {
        val verb = if (isIncome) "" else "vence "
        return when (daysUntilDue) {
            0L -> "${verb}hoy"
            1L -> "${verb}mañana"
            7L -> "${verb}en 1 semana"
            15L -> "${verb}en medio mes (15 días)"
            30L -> "${verb}en 1 mes (30 días)"
            else -> "${verb}en $daysUntilDue días"
        }
    }

    private fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val defaultChannel = NotificationChannel(
                CHANNEL_ID,
                "Recordatorios financieros",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Avisos personalizables de gastos fijos e ingresos esperados."
            }
            manager.createNotificationChannel(defaultChannel)

            val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val alarmAudioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val alarmChannel = NotificationChannel(
                ALARM_CHANNEL_ID,
                "Alarmas de recordatorios",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alarmas con sonido y vibración para recordatorios financieros prioritarios."
                setSound(alarmSound, alarmAudioAttrs)
                enableVibration(true)
                vibrationPattern = ALARM_VIBRATION_PATTERN
                setBypassDnd(true)
            }
            manager.createNotificationChannel(alarmChannel)
        }
    }

    private fun postNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        ringAlarm: Boolean = false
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

        val channelId = if (ringAlarm) ALARM_CHANNEL_ID else CHANNEL_ID
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(if (ringAlarm) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (ringAlarm) {
            val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            builder
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setSound(alarmSound)
                .setVibrate(ALARM_VIBRATION_PATTERN)
        }

        val notification = builder.build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    companion object {
        private const val CHANNEL_ID = "finance_recurring_reminders"
        private const val ALARM_CHANNEL_ID = "finance_recurring_alarms"
        private val ALARM_VIBRATION_PATTERN = longArrayOf(0L, 500L, 250L, 500L, 250L, 700L)
        private const val DEDUP_PREFS = "finance_reminder_dedup"
    }
}

object RecurringReminderScheduler {

    private const val PERIODIC_WORK_NAME = "finance_daily_recurring_reminders"
    private const val IMMEDIATE_WORK_NAME = "finance_immediate_recurring_reminders"

    fun scheduleDaily(context: Context) {
        val request = PeriodicWorkRequestBuilder<RecurringReminderWorker>(
            repeatInterval = 15,
            repeatIntervalTimeUnit = TimeUnit.MINUTES
        ).build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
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
