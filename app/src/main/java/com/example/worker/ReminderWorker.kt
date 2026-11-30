package com.example.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.PartStatus
import com.example.domain.TruckCalculators
import com.example.util.JalaliCalendar
import com.example.util.toPersianDigits
import java.util.Calendar
import java.util.concurrent.TimeUnit

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = AppDatabase.getInstance(applicationContext)
        val dao = db.truckDao()
        val prefsRepo = UserPreferencesRepository(applicationContext)
        val prefs = prefsRepo.getPreferencesOnce()

        val profile = dao.getTruckProfileOnce() ?: return Result.success()
        val services = dao.getServicePartsOnce()
        val documents = dao.getDocumentsOnce()
        val history = dao.getOdometerHistoryOnce()
        val now = System.currentTimeMillis()
        val avgDailyKm = TruckCalculators.computeAverageDailyKm(history)

        val summaries = services.map { TruckCalculators.evaluateService(it, profile.currentOdometerKm, avgDailyKm, now) }
        val urgentServices = summaries.filter { it.status == PartStatus.OVERDUE || it.status == PartStatus.DUE }

        val expiringDocs = documents.mapNotNull { doc ->
            val (_, daysLeft) = TruckCalculators.evaluateDocumentStatus(doc, now)
            if (daysLeft in 0..30 || daysLeft < 0) doc to daysLeft else null
        }

        val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val daysSinceOdometer = JalaliCalendar.daysBetween(profile.lastOdometerUpdateMillis, now)
        val shouldNotify7Day = prefs.odometerReminderEnabled &&
            daysSinceOdometer >= 7 &&
            currentHour >= prefs.reminderHour &&
            JalaliCalendar.daysBetween(prefs.lastSevenDayReminderNotifiedMillis, now) >= 1

        createNotificationChannel(applicationContext, prefs.reminderSoundEnabled, prefs.reminderVibrationEnabled)

        if (urgentServices.isNotEmpty()) {
            val first = urgentServices.first()
            val title = if (urgentServices.size == 1) {
                "یادآوری سرویس: ${first.part.name}"
            } else {
                "${urgentServices.size.toString().toPersianDigits()} سرویس نیازمند رسیدگی"
            }
            sendNotification(
                context = applicationContext,
                notificationId = 1001,
                title = title,
                body = "${first.part.name} — ${first.statusDescription}",
                soundEnabled = prefs.reminderSoundEnabled,
                vibrationEnabled = prefs.reminderVibrationEnabled
            )
        }

        if (expiringDocs.isNotEmpty()) {
            val urgentDoc = expiringDocs.firstOrNull { it.second <= 7 } ?: expiringDocs.first()
            val days = urgentDoc.second
            val docBody = when {
                days < 0 -> "${urgentDoc.first.title} منقضی شده است!"
                days == 0 -> "${urgentDoc.first.title} امروز منقضی می‌شود."
                days <= 7 -> "فقط ${days.toString().toPersianDigits()} روز تا انقضای ${urgentDoc.first.title} باقی مانده."
                else -> "${days.toString().toPersianDigits()} روز تا انقضای ${urgentDoc.first.title} باقی مانده."
            }
            sendNotification(
                context = applicationContext,
                notificationId = 1002,
                title = "هشدار مدارک کامیون",
                body = docBody,
                soundEnabled = prefs.reminderSoundEnabled,
                vibrationEnabled = prefs.reminderVibrationEnabled
            )
        }

        if (shouldNotify7Day) {
            sendNotification(
                context = applicationContext,
                notificationId = 1003,
                title = "ثبت کیلومتر هفتگی",
                body = "${daysSinceOdometer.toString().toPersianDigits()} روز است کیلومتر جدید ثبت نکرده‌اید. برای دقت یادآوری‌ها کیلومتر فعلی را وارد کنید.",
                soundEnabled = prefs.reminderSoundEnabled,
                vibrationEnabled = prefs.reminderVibrationEnabled
            )
            prefsRepo.markSevenDayReminderNotified(now)
        }

        return Result.success()
    }

    companion object {
        private const val CHANNEL_ID_SOUND = "my_truck_reminders_sound"
        private const val CHANNEL_ID_SILENT = "my_truck_reminders_silent"
        private const val WORK_NAME = "my_truck_periodic_reminders"

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(12, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun runImmediateCheck(context: Context) {
            val request = OneTimeWorkRequestBuilder<ReminderWorker>().build()
            WorkManager.getInstance(context).enqueue(request)
        }

        fun sendTestNotification(context: Context, soundEnabled: Boolean, vibrationEnabled: Boolean) {
            createNotificationChannel(context, soundEnabled, vibrationEnabled)
            sendNotification(
                context = context,
                notificationId = 1099,
                title = "تست یادآوری کامیون من",
                body = "سیستم هشدار پس‌زمینه فعال است و سر ساعت مقرر اطلاع می‌دهد.",
                soundEnabled = soundEnabled,
                vibrationEnabled = vibrationEnabled
            )
        }

        private fun createNotificationChannel(
            context: Context,
            soundEnabled: Boolean,
            vibrationEnabled: Boolean
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val channelId = if (soundEnabled) CHANNEL_ID_SOUND else CHANNEL_ID_SILENT
                val existing = manager.getNotificationChannel(channelId)
                if (existing == null) {
                    val channel = NotificationChannel(
                        channelId,
                        if (soundEnabled) "یادآوری‌های با صدا" else "یادآوری‌های بی‌صدا",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "یادآوری سرویس‌ها، مدارک و ثبت هفتگی کیلومتر کامیون"
                        enableVibration(vibrationEnabled)
                        if (!soundEnabled) {
                            setSound(null, null)
                        }
                    }
                    manager.createNotificationChannel(channel)
                }
            }
        }

        private fun sendNotification(
            context: Context,
            notificationId: Int,
            title: String,
            body: String,
            soundEnabled: Boolean,
            vibrationEnabled: Boolean
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val channelId = if (soundEnabled) CHANNEL_ID_SOUND else CHANNEL_ID_SILENT
            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)

            if (soundEnabled) {
                builder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
            } else {
                builder.setSilent(true)
            }
            if (!vibrationEnabled) {
                builder.setVibrate(longArrayOf(0L))
            }

            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }
}
