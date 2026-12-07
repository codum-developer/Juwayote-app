package com.example.workers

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
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.local.JuwayoteDatabase
import com.example.data.preferences.SettingsDataStore
import com.example.data.repository.JuwayoteRepository
import kotlinx.coroutines.flow.first
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

object JuwayoteNotificationChannels {
    const val CHANNEL_REPORTS = "juwayote_reports_channel"
    const val CHANNEL_MORNING_7AM = "juwayote_morning_7am_channel"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_REPORTS,
                    "Rappels de rapports Juwayote",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Rappel journalier pour vérifier vos rapports de sorties."
                }
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_MORNING_7AM,
                    "Bilan matinal de 07h00",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Annonce chaque matin à 07h00 qui a le plus dépensé la veille."
                }
            )
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}

/**
 * Notification journalière rappelant à l'utilisateur de vérifier ses rapports.
 */
class DailyReportReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val settings = SettingsDataStore(applicationContext).settingsFlow.first()
        if (!settings.dailyReportReminderEnabled) return Result.success()

        if (JuwayoteNotificationChannels.hasNotificationPermission(applicationContext)) {
            val intent = Intent(applicationContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pi = PendingIntent.getActivity(
                applicationContext,
                101,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(applicationContext, JuwayoteNotificationChannels.CHANNEL_REPORTS)
                .setSmallIcon(R.drawable.ic_stat_juwayote)
                .setContentTitle("Juwayote • Vérifie tes rapports")
                .setContentText("Habari ! Prends un instant pour consulter tes sorties d'argent et le classement du mois.")
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()

            try {
                NotificationManagerCompat.from(applicationContext).notify(1001, notification)
            } catch (_: SecurityException) {
                // Permission refusée : fallback silencieux sans crash
            }
        }

        NotificationScheduler.scheduleDailyReportReminder(applicationContext)
        return Result.success()
    }
}

/**
 * Notification quotidienne à 07h00 (heure locale) identifiant directement
 * qui (l'entité) a le plus dépensé la veille avant de commencer la journée.
 */
class Morning7amTopSpenderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val settings = SettingsDataStore(applicationContext).settingsFlow.first()
        if (!settings.morning7amTopSpenderEnabled) return Result.success()

        if (JuwayoteNotificationChannels.hasNotificationPermission(applicationContext)) {
            val db = JuwayoteDatabase.getInstance(applicationContext)
            val repo = JuwayoteRepository(db)

            val calStart = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val calEnd = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -1)
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }

            val report = repo.buildPeriodReport(
                startMillis = calStart.timeInMillis,
                endMillis = calEnd.timeInMillis,
                usdToCdfRate = settings.usdToCdfRate
            )

            val topSpender = report.entityRankings.firstOrNull()
            val nf = NumberFormat.getNumberInstance(Locale.FRANCE)
            val message = if (topSpender == null) {
                "Aucune sortie enregistrée hier. Sawa, bonne journée avec Juwayote !"
            } else {
                val breakdown = buildList {
                    if (topSpender.totalCdf > 0) add("${nf.format(topSpender.totalCdf)} FC")
                    if (topSpender.totalUsd > 0) add("${nf.format(topSpender.totalUsd)} USD")
                }.joinToString(" + ")
                "Hier, ${topSpender.name} a le plus dépensé : $breakdown (soit ${nf.format(topSpender.consolidatedInCdf)} FC au total)."
            }

            val intent = Intent(applicationContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pi = PendingIntent.getActivity(
                applicationContext,
                102,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(applicationContext, JuwayoteNotificationChannels.CHANNEL_MORNING_7AM)
                .setSmallIcon(R.drawable.ic_stat_juwayote)
                .setContentTitle("Juwayote • Bilan d'hier (07h00)")
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()

            try {
                NotificationManagerCompat.from(applicationContext).notify(1002, notification)
            } catch (_: SecurityException) {
                // Permission refusée : fallback silencieux sans crash
            }
        }

        NotificationScheduler.scheduleMorning7am(applicationContext)
        return Result.success()
    }
}

object NotificationScheduler {
    private const val WORK_DAILY_REMINDER = "juwayote_daily_reminder"
    private const val WORK_MORNING_7AM = "juwayote_morning_7am"

    fun scheduleAll(context: Context, dailyEnabled: Boolean, morning7amEnabled: Boolean) {
        if (dailyEnabled) scheduleDailyReportReminder(context) else cancelDailyReportReminder(context)
        if (morning7amEnabled) scheduleMorning7am(context) else cancelMorning7am(context)
    }

    fun scheduleDailyReportReminder(context: Context) {
        val delay = computeDelayUntilHour(hour = 19, minute = 30)
        val req = OneTimeWorkRequestBuilder<DailyReportReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_DAILY_REMINDER,
            ExistingWorkPolicy.REPLACE,
            req
        )
    }

    fun cancelDailyReportReminder(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_DAILY_REMINDER)
    }

    fun scheduleMorning7am(context: Context) {
        val delay = computeDelayUntilHour(hour = 7, minute = 0)
        val req = OneTimeWorkRequestBuilder<Morning7amTopSpenderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_MORNING_7AM,
            ExistingWorkPolicy.REPLACE,
            req
        )
    }

    fun cancelMorning7am(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_MORNING_7AM)
    }

    private fun computeDelayUntilHour(hour: Int, minute: Int): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(now)) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return (target.timeInMillis - now.timeInMillis).coerceAtLeast(1_000L)
    }
}
