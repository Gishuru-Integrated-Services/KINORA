package com.example.data.repository

import com.example.data.local.CommChannel
import com.example.data.local.CommunicationLogDao
import com.example.data.local.CommunicationLogEntity
import com.example.data.local.ContactDao
import com.example.data.local.ContactEntity
import com.example.data.local.CustomCategoryDao
import com.example.data.local.CustomCategoryEntity
import com.example.data.local.DailyChallengeCompletionEntity
import com.example.data.local.DailyChallengeDao
import com.example.data.local.OccasionType
import com.example.data.local.ReminderFrequency
import com.example.data.local.SavedAiDao
import com.example.data.local.SavedAiItemEntity
import com.example.data.local.SpecialOccasionDao
import com.example.data.local.SpecialOccasionEntity
import com.example.data.remote.CloudBackupSnapshot
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID
import kotlin.math.abs

data class DailyChallenge(
    val dateKey: String,
    val title: String,
    val subtitle: String,
    val isCompleted: Boolean
)

data class KinoraAnalytics(
    val totalContacts: Int,
    val totalCallsRecorded: Int,
    val totalMessagesRecorded: Int,
    val peopleContactedThisWeek: Int,
    val peopleContactedThisMonth: Int,
    val upcomingBirthdaysCount: Int,
    val completedChallengesCount: Int,
    val currentChallengeStreak: Int,
    val consistencyPercent: Int,
    val weeklyActivityCounts: List<Pair<String, Int>>
)

class KinoraRepository(
    private val contactDao: ContactDao,
    private val logDao: CommunicationLogDao,
    private val occasionDao: SpecialOccasionDao,
    private val savedAiDao: SavedAiDao,
    private val customCategoryDao: CustomCategoryDao,
    private val dailyChallengeDao: DailyChallengeDao
) {
    val contactsFlow: Flow<List<ContactEntity>> = contactDao.observeContacts()
    val logsFlow: Flow<List<CommunicationLogEntity>> = logDao.observeAllLogs()
    val occasionsFlow: Flow<List<SpecialOccasionEntity>> = occasionDao.observeOccasions()
    val savedAiFlow: Flow<List<SavedAiItemEntity>> = savedAiDao.observeSavedItems()
    val customCategoriesFlow: Flow<List<CustomCategoryEntity>> = customCategoryDao.observeCategories()
    val challengeCompletionsFlow: Flow<List<DailyChallengeCompletionEntity>> = dailyChallengeDao.observeCompletions()

    fun observeContact(contactId: String): Flow<ContactEntity?> = contactDao.observeContactById(contactId)

    fun observeLogsForContact(contactId: String): Flow<List<CommunicationLogEntity>> =
        logDao.observeLogsForContact(contactId)

    suspend fun getAllContactsSnapshot(): List<ContactEntity> = contactDao.getAllContactsSnapshot()
    suspend fun getAllLogsSnapshot(): List<CommunicationLogEntity> = logDao.getAllLogsSnapshot()
    suspend fun getAllOccasionsSnapshot(): List<SpecialOccasionEntity> = occasionDao.getAllOccasionsSnapshot()
    suspend fun getAllSavedAiSnapshot(): List<SavedAiItemEntity> = savedAiDao.getAllSavedItemsSnapshot()

    suspend fun saveContact(contact: ContactEntity, syncBirthdayOccasion: Boolean = true): ContactEntity {
        val now = System.currentTimeMillis()
        val computedNext = if (contact.nextReminderAt <= 0L) {
            calculateNextReminderMillis(
                fromMillis = now,
                frequency = contact.frequency,
                customIntervalDays = contact.customIntervalDays,
                preferredTimeMinutes = contact.preferredTimeMinutes,
                preferredDaysOfWeek = contact.preferredDaysOfWeek,
                includeTodayIfFuture = true
            )
        } else {
            contact.nextReminderAt
        }
        val toSave = contact.copy(
            fullName = contact.fullName.trim(),
            phoneNumber = contact.phoneNumber.trim(),
            nextReminderAt = computedNext,
            updatedAt = now
        )
        contactDao.upsertContact(toSave)

        if (syncBirthdayOccasion && toSave.birthdayMonth in 1..12 && toSave.birthdayDay in 1..31) {
            val existingBirthdays = occasionDao.getAllOccasionsSnapshot()
                .filter { it.contactId == toSave.id && it.occasionType == OccasionType.BIRTHDAY.name }
            val firstName = toSave.fullName.substringBefore(" ").ifBlank { toSave.fullName }
            val occasion = if (existingBirthdays.isNotEmpty()) {
                existingBirthdays.first().copy(
                    contactName = toSave.fullName,
                    title = "$firstName's Birthday",
                    month = toSave.birthdayMonth,
                    day = toSave.birthdayDay,
                    year = toSave.birthdayYear
                )
            } else {
                SpecialOccasionEntity(
                    contactId = toSave.id,
                    contactName = toSave.fullName,
                    title = "$firstName's Birthday",
                    occasionType = OccasionType.BIRTHDAY.name,
                    month = toSave.birthdayMonth,
                    day = toSave.birthdayDay,
                    year = toSave.birthdayYear,
                    advanceReminderDays = 1
                )
            }
            occasionDao.upsertOccasion(occasion)
        }
        return toSave
    }

    suspend fun toggleFavorite(contact: ContactEntity) {
        contactDao.upsertContact(
            contact.copy(
                isFavorite = !contact.isFavorite,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun toggleContactNotifications(contact: ContactEntity, enabled: Boolean) {
        contactDao.upsertContact(
            contact.copy(
                notificationsEnabled = enabled,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteContact(contactId: String) {
        contactDao.deleteContactById(contactId)
        logDao.deleteLogsForContact(contactId)
        occasionDao.deleteOccasionsForContact(contactId)
    }

    suspend fun recordCommunication(
        contact: ContactEntity,
        channel: String,
        notes: String,
        followUpDate: Long = 0L,
        followUpNote: String = ""
    ) {
        val now = System.currentTimeMillis()
        val log = CommunicationLogEntity(
            contactId = contact.id,
            contactName = contact.fullName,
            timestamp = now,
            channel = channel,
            notes = notes.trim(),
            followUpDate = followUpDate,
            followUpNote = followUpNote.trim(),
            followUpDone = false,
            createdAt = now
        )
        logDao.upsertLog(log)

        val nextReminder = calculateNextReminderMillis(
            fromMillis = now,
            frequency = contact.frequency,
            customIntervalDays = contact.customIntervalDays,
            preferredTimeMinutes = contact.preferredTimeMinutes,
            preferredDaysOfWeek = contact.preferredDaysOfWeek,
            includeTodayIfFuture = false
        )
        contactDao.upsertContact(
            contact.copy(
                lastContactedAt = now,
                nextReminderAt = nextReminder,
                snoozedUntil = null,
                updatedAt = now
            )
        )
    }

    suspend fun snoozeReminder(contact: ContactEntity, snoozeMillis: Long) {
        val target = System.currentTimeMillis() + snoozeMillis
        contactDao.upsertContact(
            contact.copy(
                snoozedUntil = target,
                nextReminderAt = target,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun rescheduleReminder(contact: ContactEntity, newReminderAt: Long) {
        contactDao.upsertContact(
            contact.copy(
                snoozedUntil = null,
                nextReminderAt = newReminderAt,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun markFollowUpDone(logId: String) {
        logDao.markFollowUpDone(logId)
    }

    suspend fun saveOccasion(occasion: SpecialOccasionEntity) {
        occasionDao.upsertOccasion(occasion)
    }

    suspend fun deleteOccasion(occasionId: String) {
        occasionDao.deleteOccasionById(occasionId)
    }

    suspend fun saveAiItem(item: SavedAiItemEntity) {
        savedAiDao.upsertSavedItem(item)
    }

    suspend fun deleteAiItem(id: String) {
        savedAiDao.deleteSavedItemById(id)
    }

    suspend fun addCustomCategory(name: String) {
        val trimmed = name.trim()
        if (trimmed.isNotEmpty()) {
            customCategoryDao.upsertCategory(CustomCategoryEntity(name = trimmed))
        }
    }

    suspend fun deleteCustomCategory(id: String) {
        customCategoryDao.deleteCategoryById(id)
    }

    suspend fun completeDailyChallenge(dateKey: String, title: String) {
        dailyChallengeDao.markCompleted(
            DailyChallengeCompletionEntity(
                dateKey = dateKey,
                challengeTitle = title,
                completedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun restoreSnapshot(snapshot: CloudBackupSnapshot) {
        contactDao.upsertContacts(snapshot.contacts)
        logDao.upsertLogs(snapshot.logs)
        occasionDao.upsertOccasions(snapshot.occasions)
        savedAiDao.upsertSavedItems(snapshot.savedAiItems)
    }

    suspend fun clearAllLocalData() {
        contactDao.deleteAllContacts()
        logDao.deleteAllLogs()
        occasionDao.deleteAllOccasions()
        savedAiDao.deleteAllSavedItems()
        customCategoryDao.deleteAllCategories()
        dailyChallengeDao.deleteAllCompletions()
    }

    suspend fun exportAllDataAsJson(): String {
        val contacts = contactDao.getAllContactsSnapshot()
        val logs = logDao.getAllLogsSnapshot()
        val occasions = occasionDao.getAllOccasionsSnapshot()
        val aiItems = savedAiDao.getAllSavedItemsSnapshot()

        val root = JSONObject().apply {
            put("app", "KINORA")
            put("exportedAtEpochMs", System.currentTimeMillis())
            put("contacts", JSONArray().apply {
                contacts.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("fullName", c.fullName)
                        put("phoneNumber", c.phoneNumber)
                        put("relationshipCategory", c.relationshipCategory)
                        put("preferredChannel", c.preferredChannel)
                        put("frequency", c.frequency)
                        put("location", c.location)
                        put("personalNotes", c.personalNotes)
                        put("isFavorite", c.isFavorite)
                    })
                }
            })
            put("communicationLogs", JSONArray().apply {
                logs.forEach { l ->
                    put(JSONObject().apply {
                        put("id", l.id)
                        put("contactName", l.contactName)
                        put("timestamp", l.timestamp)
                        put("channel", l.channel)
                        put("notes", l.notes)
                        put("followUpNote", l.followUpNote)
                    })
                }
            })
            put("specialOccasions", JSONArray().apply {
                occasions.forEach { o ->
                    put(JSONObject().apply {
                        put("id", o.id)
                        put("contactName", o.contactName)
                        put("title", o.title)
                        put("occasionType", o.occasionType)
                        put("month", o.month)
                        put("day", o.day)
                        put("year", o.year)
                    })
                }
            })
            put("savedAiFavorites", JSONArray().apply {
                aiItems.forEach { a ->
                    put(JSONObject().apply {
                        put("id", a.id)
                        put("itemType", a.itemType)
                        put("category", a.category)
                        put("content", a.content)
                    })
                }
            })
        }
        return root.toString(2)
    }

    companion object {
        private val DAILY_CHALLENGES = listOf(
            "Call someone you haven't spoken to this week." to "Even a 3-minute voice check-in warms the heart.",
            "Send your parents or elders a thoughtful message." to "Let them know something small that reminded you of them.",
            "Appreciate someone who has helped you recently." to "Gratitude turns ordinary days into lasting bonds.",
            "Check on an old friend you miss." to "No long preamble needed — just say you were thinking of them.",
            "Call someone just to hear their voice." to "A spontaneous hello means more than a planned agenda.",
            "Send a message of encouragement to someone." to "Lift up a friend or relative walking through a busy season.",
            "Thank someone who made a difference in your life." to "Share one specific memory you still cherish."
        )

        fun todayDateKey(nowMillis: Long = System.currentTimeMillis()): String {
            val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val y = cal.get(Calendar.YEAR)
            val m = cal.get(Calendar.MONTH) + 1
            val d = cal.get(Calendar.DAY_OF_MONTH)
            return "%04d-%02d-%02d".format(y, m, d)
        }

        fun getDailyChallenge(
            completions: List<DailyChallengeCompletionEntity>,
            nowMillis: Long = System.currentTimeMillis()
        ): DailyChallenge {
            val key = todayDateKey(nowMillis)
            val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
            val (title, subtitle) = DAILY_CHALLENGES[abs(dayOfYear) % DAILY_CHALLENGES.size]
            val done = completions.any { it.dateKey == key }
            return DailyChallenge(
                dateKey = key,
                title = title,
                subtitle = subtitle,
                isCompleted = done
            )
        }

        fun calculateStreak(
            completions: List<DailyChallengeCompletionEntity>,
            nowMillis: Long = System.currentTimeMillis()
        ): Int {
            if (completions.isEmpty()) return 0
            val completedSet = completions.map { it.dateKey }.toSet()
            val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            var streak = 0
            // Start from today if completed, otherwise check yesterday so missing today doesn't punish prematurely
            if (!completedSet.contains(todayDateKey(cal.timeInMillis))) {
                cal.add(Calendar.DAY_OF_YEAR, -1)
            }
            while (completedSet.contains(todayDateKey(cal.timeInMillis))) {
                streak++
                cal.add(Calendar.DAY_OF_YEAR, -1)
            }
            return streak
        }

        fun calculateNextReminderMillis(
            fromMillis: Long,
            frequency: String,
            customIntervalDays: Int,
            preferredTimeMinutes: Int,
            preferredDaysOfWeek: String,
            includeTodayIfFuture: Boolean
        ): Long {
            val freq = ReminderFrequency.entries.firstOrNull { it.name == frequency }
                ?: ReminderFrequency.ONCE_A_WEEK
            val intervalDays = when (freq) {
                ReminderFrequency.CUSTOM -> customIntervalDays.coerceIn(1, 365)
                else -> freq.defaultDays
            }

            val hour = (preferredTimeMinutes / 60).coerceIn(0, 23)
            val minute = (preferredTimeMinutes % 60).coerceIn(0, 59)

            val candidate = Calendar.getInstance().apply {
                timeInMillis = fromMillis
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            if (includeTodayIfFuture && candidate.timeInMillis > fromMillis + 60_000L) {
                return alignToPreferredDays(candidate, preferredDaysOfWeek)
            }

            candidate.add(Calendar.DAY_OF_YEAR, intervalDays)
            return alignToPreferredDays(candidate, preferredDaysOfWeek)
        }

        private fun alignToPreferredDays(cal: Calendar, preferredDaysOfWeek: String): Long {
            val preferred = preferredDaysOfWeek.split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .filter { it in 1..7 }
                .toSet()
            if (preferred.isEmpty()) return cal.timeInMillis

            // Calendar.DAY_OF_WEEK: Sun=1..Sat=7 -> ISO Mon=1..Sun=7
            for (offset in 0..7) {
                val isoDay = when (cal.get(Calendar.DAY_OF_WEEK)) {
                    Calendar.MONDAY -> 1
                    Calendar.TUESDAY -> 2
                    Calendar.WEDNESDAY -> 3
                    Calendar.THURSDAY -> 4
                    Calendar.FRIDAY -> 5
                    Calendar.SATURDAY -> 6
                    else -> 7
                }
                if (preferred.contains(isoDay)) {
                    return cal.timeInMillis
                }
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
            return cal.timeInMillis
        }

        fun daysUntilOccasion(month: Int, day: Int, nowMillis: Long = System.currentTimeMillis()): Int {
            if (month !in 1..12 || day !in 1..31) return Int.MAX_VALUE
            val today = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val target = Calendar.getInstance().apply {
                timeInMillis = today.timeInMillis
                set(Calendar.MONTH, month - 1)
                set(Calendar.DAY_OF_MONTH, day.coerceAtMost(getActualMaximum(Calendar.DAY_OF_MONTH)))
            }
            if (target.timeInMillis < today.timeInMillis) {
                target.add(Calendar.YEAR, 1)
                target.set(Calendar.DAY_OF_MONTH, day.coerceAtMost(target.getActualMaximum(Calendar.DAY_OF_MONTH)))
            }
            val diffMs = target.timeInMillis - today.timeInMillis
            return (diffMs / (24L * 60L * 60L * 1000L)).toInt()
        }

        fun computeAnalytics(
            contacts: List<ContactEntity>,
            logs: List<CommunicationLogEntity>,
            occasions: List<SpecialOccasionEntity>,
            completions: List<DailyChallengeCompletionEntity>,
            nowMillis: Long = System.currentTimeMillis()
        ): KinoraAnalytics {
            val oneWeekAgo = nowMillis - 7L * 24L * 60L * 60L * 1000L
            val oneMonthAgo = nowMillis - 30L * 24L * 60L * 60L * 1000L

            val callsCount = logs.count {
                it.channel == CommChannel.PHONE_CALL.name || it.channel == CommChannel.VIDEO_CALL.name
            }
            val messagesCount = logs.count {
                it.channel == CommChannel.SMS.name || it.channel == CommChannel.WHATSAPP.name
            }
            val weekContacts = logs.filter { it.timestamp >= oneWeekAgo }.map { it.contactId }.distinct().size
            val monthContacts = logs.filter { it.timestamp >= oneMonthAgo }.map { it.contactId }.distinct().size
            val upcomingBirthdays = occasions.count {
                it.occasionType == OccasionType.BIRTHDAY.name && daysUntilOccasion(it.month, it.day, nowMillis) in 0..30
            }

            val consistency = if (contacts.isEmpty()) {
                0
            } else {
                val onTrack = contacts.count { it.nextReminderAt >= nowMillis - 24L * 60L * 60L * 1000L }
                ((onTrack.toFloat() / contacts.size) * 100f).toInt().coerceIn(0, 100)
            }

            // 7-day bar counts (oldest -> today)
            val dayLabels = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
            val weeklyBars = (6 downTo 0).map { daysAgo ->
                val dayCal = Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    add(Calendar.DAY_OF_YEAR, -daysAgo)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val start = dayCal.timeInMillis
                val end = start + 24L * 60L * 60L * 1000L
                val label = dayLabels[(dayCal.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)]
                val count = logs.count { it.timestamp in start until end }
                label to count
            }

            return KinoraAnalytics(
                totalContacts = contacts.size,
                totalCallsRecorded = callsCount,
                totalMessagesRecorded = messagesCount,
                peopleContactedThisWeek = weekContacts,
                peopleContactedThisMonth = monthContacts,
                upcomingBirthdaysCount = upcomingBirthdays,
                completedChallengesCount = completions.size,
                currentChallengeStreak = calculateStreak(completions, nowMillis),
                consistencyPercent = consistency,
                weeklyActivityCounts = weeklyBars
            )
        }
    }
}
