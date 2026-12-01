package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.local.CommChannel
import com.example.data.local.ContactEntity
import com.example.data.local.KinoraDatabase
import com.example.data.local.SpecialOccasionEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.repository.KinoraRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.TimeUnit

object KinoraNotificationHelper {
    const val CHANNEL_REMINDERS = "kinora_reminders"
    const val CHANNEL_OCCASIONS = "kinora_occasions"
    const val CHANNEL_CHALLENGE = "kinora_daily_challenge"

    private const val PREFS_DEDUP = "kinora_notification_dedup"
    private const val PERIODIC_WORK_NAME = "kinora_daily_reminder_check"
    private const val TAG = "KinoraNotifications"

    private fun stableId(namespace: String, rawId: String): Int =
        ("$namespace:$rawId".hashCode() and 0x7FFFFFFF)

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val reminders = NotificationChannel(
                CHANNEL_REMINDERS,
                context.getString(R.string.notification_channel_reminders_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_reminders_desc)
            }
            val occasions = NotificationChannel(
                CHANNEL_OCCASIONS,
                context.getString(R.string.notification_channel_occasions_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_occasions_desc)
            }
            val challenge = NotificationChannel(
                CHANNEL_CHALLENGE,
                context.getString(R.string.notification_channel_challenge_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notification_channel_challenge_desc)
            }
            manager.createNotificationChannel(reminders)
            manager.createNotificationChannel(occasions)
            manager.createNotificationChannel(challenge)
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

    fun scheduleContactAlarm(context: Context, contact: ContactEntity) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val requestCode = stableId("alarm", contact.id)
        val intent = Intent(context, KinoraReminderReceiver::class.java).apply {
            action = KinoraReminderReceiver.ACTION_CONTACT_REMINDER
            putExtra(KinoraReminderReceiver.EXTRA_CONTACT_ID, contact.id)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent, flags)

        if (!contact.notificationsEnabled) {
            alarmManager.cancel(pendingIntent)
            return
        }

        val triggerAt = maxOf(contact.nextReminderAt, System.currentTimeMillis() + 60_000L)
        try {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                pendingIntent
            )
        } catch (e: SecurityException) {
            Log.w(TAG, "Unable to schedule alarm", e)
        }
    }

    fun cancelContactAlarm(context: Context, contactId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val requestCode = stableId("alarm", contactId)
        val intent = Intent(context, KinoraReminderReceiver::class.java).apply {
            action = KinoraReminderReceiver.ACTION_CONTACT_REMINDER
            putExtra(KinoraReminderReceiver.EXTRA_CONTACT_ID, contactId)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent, flags)
        alarmManager.cancel(pendingIntent)
    }

    fun cancelAllContactAlarms(context: Context, contactIds: List<String>) {
        contactIds.forEach { cancelContactAlarm(context, it) }
    }

    fun schedulePeriodicReminderWork(context: Context) {
        val request = PeriodicWorkRequestBuilder<KinoraReminderWorker>(
            6, TimeUnit.HOURS
        ).build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun postContactNotificationIfAllowed(context: Context, contact: ContactEntity) {
        if (!contact.notificationsEnabled || !hasNotificationPermission(context)) return
        ensureChannels(context)
        val dateKey = KinoraRepository.todayDateKey()
        val dedupKey = "contact_${contact.id}_$dateKey"
        if (wasAlreadySent(context, dedupKey)) return

        val firstName = contact.fullName.substringBefore(" ").ifBlank { contact.fullName }
        val isCall = contact.preferredChannel == CommChannel.PHONE_CALL.name ||
            contact.preferredChannel == CommChannel.VIDEO_CALL.name
        val body = if (isCall) {
            "It's time to check on $firstName. A few minutes of your time can make their day."
        } else {
            "Say hello to $firstName today. A thoughtful message goes a long way."
        }

        val notificationId = stableId("contact_notif", contact.id)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_kinora)
            .setContentTitle("Time to connect with ${contact.fullName}")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            markSent(context, dedupKey)
        } catch (e: SecurityException) {
            Log.w(TAG, "Notification permission rejected at runtime", e)
        }
    }

    fun postOccasionNotificationIfAllowed(
        context: Context,
        occasion: SpecialOccasionEntity,
        daysRemaining: Int
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val dateKey = KinoraRepository.todayDateKey()
        val dedupKey = "occasion_${occasion.id}_$dateKey"
        if (wasAlreadySent(context, dedupKey)) return

        val whenLabel = when (daysRemaining) {
            0 -> "today"
            1 -> "tomorrow"
            else -> "in $daysRemaining days"
        }
        val body = "${occasion.title} is $whenLabel. Prepare a thoughtful message with KINORA."

        val notificationId = stableId("occasion_notif", occasion.id)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_OCCASIONS)
            .setSmallIcon(R.drawable.ic_stat_kinora)
            .setContentTitle("Special Occasion: ${occasion.contactName}")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            markSent(context, dedupKey)
        } catch (e: SecurityException) {
            Log.w(TAG, "Notification permission rejected at runtime", e)
        }
    }

    fun postDailyChallengeNotificationIfAllowed(context: Context) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val dateKey = KinoraRepository.todayDateKey()
        val dedupKey = "challenge_$dateKey"
        if (wasAlreadySent(context, dedupKey)) return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            9001,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_CHALLENGE)
            .setSmallIcon(R.drawable.ic_stat_kinora)
            .setContentTitle("Your daily connection challenge is waiting")
            .setContentText("Take a warm moment today to strengthen a relationship that matters.")
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            NotificationManagerCompat.from(context).notify(9001, notification)
            markSent(context, dedupKey)
        } catch (e: SecurityException) {
            Log.w(TAG, "Notification permission rejected at runtime", e)
        }
    }

    private fun wasAlreadySent(context: Context, key: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS_DEDUP, Context.MODE_PRIVATE)
        return prefs.getBoolean(key, false)
    }

    private fun markSent(context: Context, key: String) {
        val prefs = context.getSharedPreferences(PREFS_DEDUP, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        if (prefs.all.size > 150) {
            val todaySuffix = "_${KinoraRepository.todayDateKey()}"
            prefs.all.keys
                .filter { !it.endsWith(todaySuffix) }
                .forEach { editor.remove(it) }
        }
        editor.putBoolean(key, true).apply()
    }
}

class KinoraReminderReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_CONTACT_REMINDER = "com.example.kinora.ACTION_CONTACT_REMINDER"
        const val EXTRA_CONTACT_ID = "extra_contact_id"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_CONTACT_REMINDER) return
        val contactId = intent.getStringExtra(EXTRA_CONTACT_ID) ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = UserPreferencesRepository(context).preferencesFlow.first()
                if (!prefs.notificationsEnabled) return@launch
                val db = KinoraDatabase.getInstance(context)
                val contact = db.contactDao().getContactById(contactId) ?: return@launch
                KinoraNotificationHelper.postContactNotificationIfAllowed(context, contact)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class KinoraBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = UserPreferencesRepository(context).preferencesFlow.first()
                if (prefs.notificationsEnabled) {
                    val db = KinoraDatabase.getInstance(context)
                    val contacts = db.contactDao().getAllContactsSnapshot()
                    contacts.forEach { contact ->
                        KinoraNotificationHelper.scheduleContactAlarm(context, contact)
                    }
                }
                KinoraNotificationHelper.schedulePeriodicReminderWork(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class KinoraReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val prefs = UserPreferencesRepository(applicationContext).preferencesFlow.first()
        if (!prefs.notificationsEnabled) return Result.success()

        val db = KinoraDatabase.getInstance(applicationContext)
        val now = System.currentTimeMillis()
        val contacts = db.contactDao().getAllContactsSnapshot()
        contacts.filter { it.notificationsEnabled && it.nextReminderAt <= now }
            .take(3)
            .forEach { contact ->
                KinoraNotificationHelper.postContactNotificationIfAllowed(applicationContext, contact)
            }

        val occasions = db.specialOccasionDao().getAllOccasionsSnapshot()
        occasions.forEach { occasion ->
            val days = KinoraRepository.daysUntilOccasion(occasion.month, occasion.day, now)
            if (days <= occasion.advanceReminderDays) {
                KinoraNotificationHelper.postOccasionNotificationIfAllowed(
                    applicationContext,
                    occasion,
                    days
                )
            }
        }

        if (prefs.dailyChallengeNotificationsEnabled) {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val completions = db.dailyChallengeDao().observeCompletions().first()
            val todayDone = completions.any { it.dateKey == KinoraRepository.todayDateKey(now) }
            if (!todayDone && hour in 9..20) {
                KinoraNotificationHelper.postDailyChallengeNotificationIfAllowed(applicationContext)
            }
        }

        return Result.success()
    }
}
