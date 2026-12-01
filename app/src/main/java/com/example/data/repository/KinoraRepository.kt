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
    private val dailyChallengeDao: DailyChallengeDao,
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit = { block -> block() }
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
        val cleanName = contact.fullName.trim().take(80)
        require(cleanName.isNotEmpty()) { "Contact full name must not be blank." }

        val now = System.currentTimeMillis()
        val safeCustomDays = contact.customIntervalDays.coerceIn(1, 365)
        val safePreferredMinutes = contact.preferredTimeMinutes.coerceIn(0, 1439)
        val hasValidBirthday = isValidCalendarDate(
            month = contact.birthdayMonth,
            day = contact.birthdayDay,
            year = contact.birthdayYear
        )
        val bMonth = if (hasValidBirthday) contact.birthdayMonth else 0
        val bDay = if (hasValidBirthday) contact.birthdayDay else 0
        val bYear = if (hasValidBirthday) contact.birthdayYear.coerceIn(0, 2100) else 0

        val computedNext = if (contact.nextReminderAt <= 0L) {
            calculateNextReminderMillis(
                fromMillis = now,
                frequency = contact.frequency,
                customIntervalDays = safeCustomDays,
                preferredTimeMinutes = safePreferredMinutes,
                preferredDaysOfWeek = contact.preferredDaysOfWeek,
                includeTodayIfFuture = true
            )
        } else {
            contact.nextReminderAt
        }
        val toSave = contact.copy(
            fullName = cleanName,
            phoneNumber = contact.phoneNumber.trim().take(32),
            relationshipCategory = contact.relationshipCategory.trim().ifBlank { "Other Important People" }.take(50),
            location = contact.location.trim().take(80),
            preferredLanguage = contact.preferredLanguage.trim().ifBlank { "English" }.take(40),
            personalNotes = contact.personalNotes.trim().take(1000),
            customIntervalDays = safeCustomDays,
            preferredTimeMinutes = safePreferredMinutes,
            birthdayMonth = bMonth,
            birthdayDay = bDay,
            birthdayYear = bYear,
            nextReminderAt = computedNext,
            updatedAt = now
        )

        runInTransaction {
            contactDao.upsertContact(toSave)

            if (syncBirthdayOccasion && toSave.birthdayMonth in 1..12 && toSave.birthdayDay in 1..31) {
                val existingBirthday = occasionDao.getOccasionForContactAndType(
                    contactId = toSave.id,
                    occasionType = OccasionType.BIRTHDAY.name
                )
                val firstName = toSave.fullName.substringBefore(" ").ifBlank { toSave.fullName }
                val occasion = if (existingBirthday != null) {
                    existingBirthday.copy(
                        contactName = toSave.fullName,
                        title = "$firstName's Birthday".take(120),
                        month = toSave.birthdayMonth,
                        day = toSave.birthdayDay,
                        year = toSave.birthdayYear
                    )
                } else {
                    SpecialOccasionEntity(
                        contactId = toSave.id,
                        contactName = toSave.fullName,
                        title = "$firstName's Birthday".take(120),
                        occasionType = OccasionType.BIRTHDAY.name,
                        month = toSave.birthdayMonth,
                        day = toSave.birthdayDay,
                        year = toSave.birthdayYear,
                        advanceReminderDays = 1
                    )
                }
                occasionDao.upsertOccasion(occasion)
            }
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
        runInTransaction {
            contactDao.deleteContactById(contactId)
            logDao.deleteLogsForContact(contactId)
            occasionDao.deleteOccasionsForContact(contactId)
        }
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
            channel = channel.trim().ifBlank { CommChannel.PHONE_CALL.name }.take(30),
            notes = notes.trim().take(1000),
            followUpDate = followUpDate.coerceAtLeast(0L),
            followUpNote = followUpNote.trim().take(500),
            followUpDone = false,
            createdAt = now
        )
        val nextReminder = calculateNextReminderMillis(
            fromMillis = now,
            frequency = contact.frequency,
            customIntervalDays = contact.customIntervalDays,
            preferredTimeMinutes = contact.preferredTimeMinutes,
            preferredDaysOfWeek = contact.preferredDaysOfWeek,
            includeTodayIfFuture = false
        )
        runInTransaction {
            logDao.upsertLog(log)
            contactDao.upsertContact(
                contact.copy(
                    lastContactedAt = now,
                    nextReminderAt = nextReminder,
                    snoozedUntil = null,
                    updatedAt = now
                )
            )
        }
    }

    suspend fun scheduleSmartFollowUp(
        contact: ContactEntity,
        targetReminderAt: Long,
        followUpNote: String
    ) {
        val cleanTarget = targetReminderAt.coerceAtLeast(System.currentTimeMillis() + 60_000L)
        val cleanNote = followUpNote.trim().take(500)
        runInTransaction {
            contactDao.upsertContact(
                contact.copy(
                    snoozedUntil = null,
                    nextReminderAt = cleanTarget,
                    updatedAt = System.currentTimeMillis()
                )
            )
            val latestLog = logDao.getLatestLogForContact(contact.id)
            if (latestLog != null) {
                logDao.attachFollowUpToLog(
                    logId = latestLog.id,
                    followUpDate = cleanTarget,
                    followUpNote = cleanNote
                )
            } else {
                logDao.upsertLog(
                    CommunicationLogEntity(
                        contactId = contact.id,
                        contactName = contact.fullName,
                        timestamp = System.currentTimeMillis(),
                        channel = contact.preferredChannel,
                        notes = "Follow-up reminder scheduled",
                        followUpDate = cleanTarget,
                        followUpNote = cleanNote,
                        followUpDone = false
                    )
                )
            }
        }
    }

    suspend fun snoozeReminder(contact: ContactEntity, snoozeMillis: Long) {
        val target = System.currentTimeMillis() + snoozeMillis.coerceAtLeast(60_000L)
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
                nextReminderAt = newReminderAt.coerceAtLeast(0L),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun markFollowUpDone(logId: String) {
        logDao.markFollowUpDone(logId)
    }

    suspend fun saveOccasion(occasion: SpecialOccasionEntity) {
        val cleanName = occasion.contactName.trim().take(80)
        val cleanTitle = occasion.title.trim().take(120)
        require(cleanName.isNotEmpty() && cleanTitle.isNotEmpty()) {
            "Occasion contact name and title must not be blank."
        }
        require(isValidCalendarDate(occasion.month, occasion.day, occasion.year)) {
            "Occasion date is not a valid calendar date."
        }
        occasionDao.upsertOccasion(
            occasion.copy(
                contactName = cleanName,
                title = cleanTitle,
                year = occasion.year.coerceIn(0, 2100),
                advanceReminderDays = occasion.advanceReminderDays.coerceIn(0, 30),
                notes = occasion.notes.trim().take(500)
            )
        )
    }

    suspend fun deleteOccasion(occasionId: String) {
        occasionDao.deleteOccasionById(occasionId)
    }

    suspend fun saveAiItem(item: SavedAiItemEntity) {
        val content = item.content.trim().take(2000)
        if (content.isEmpty()) return
        savedAiDao.upsertSavedItem(
            item.copy(
                itemType = item.itemType.trim().ifBlank { "MESSAGE" }.take(40),
                contactName = item.contactName?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
                category = item.category.trim().ifBlank { "General" }.take(60),
                tone = item.tone?.trim()?.takeIf { it.isNotEmpty() }?.take(60),
                content = content
            )
        )
    }

    suspend fun deleteAiItem(id: String) {
        savedAiDao.deleteSavedItemById(id)
    }

    suspend fun addCustomCategory(name: String) {
        val trimmed = name.trim().take(50)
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
        val validContacts = snapshot.contacts.filter { it.fullName.isNotBlank() }
        val validOccasions = snapshot.occasions.filter {
            it.contactName.isNotBlank() && it.title.isNotBlank() && isValidCalendarDate(it.month, it.day, it.year)
        }
        val validAi = snapshot.savedAiItems.filter { it.content.isNotBlank() }
        runInTransaction {
            contactDao.upsertContacts(validContacts)
            logDao.upsertLogs(snapshot.logs)
            occasionDao.upsertOccasions(validOccasions)
            savedAiDao.upsertSavedItems(validAi)
        }
    }

    suspend fun clearAllLocalData() {
        runInTransaction {
            contactDao.deleteAllContacts()
            logDao.deleteAllLogs()
            occasionDao.deleteAllOccasions()
            savedAiDao.deleteAllSavedItems()
            customCategoryDao.deleteAllCategories()
            dailyChallengeDao.deleteAllCompletions()
        }
    }

    suspend fun exportAllDataAsJson(): String {
        val contacts = contactDao.getAllContactsSnapshot()
        val logs = logDao.getAllLogsSnapshot()
        val occasions = occasionDao.getAllOccasionsSnapshot()
        val aiItems = savedAiDao.getAllSavedItemsSnapshot()
        val categories = customCategoryDao.getAllCategoriesSnapshot()
        val challenges = dailyChallengeDao.getAllCompletionsSnapshot()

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
                        put("customIntervalDays", c.customIntervalDays)
                        put("preferredTimeMinutes", c.preferredTimeMinutes)
                        put("preferredDaysOfWeek", c.preferredDaysOfWeek)
                        put("birthdayMonth", c.birthdayMonth)
                        put("birthdayDay", c.birthdayDay)
                        put("birthdayYear", c.birthdayYear)
                        put("location", c.location)
                        put("preferredLanguage", c.preferredLanguage)
                        put("personalNotes", c.personalNotes)
                        put("isFavorite", c.isFavorite)
                        put("notificationsEnabled", c.notificationsEnabled)
                        put("lastContactedAt", c.lastContactedAt)
                        put("nextReminderAt", c.nextReminderAt)
                    })
                }
            })
            put("communicationLogs", JSONArray().apply {
                logs.forEach { l ->
                    put(JSONObject().apply {
                        put("id", l.id)
                        put("contactId", l.contactId)
                        put("contactName", l.contactName)
                        put("timestamp", l.timestamp)
                        put("channel", l.channel)
                        put("notes", l.notes)
                        put("followUpDate", l.followUpDate)
                        put("followUpNote", l.followUpNote)
                        put("followUpDone", l.followUpDone)
                    })
                }
            })
            put("specialOccasions", JSONArray().apply {
                occasions.forEach { o ->
                    put(JSONObject().apply {
                        put("id", o.id)
                        put("contactId", o.contactId)
                        put("contactName", o.contactName)
                        put("title", o.title)
                        put("occasionType", o.occasionType)
                        put("month", o.month)
                        put("day", o.day)
                        put("year", o.year)
                        put("advanceReminderDays", o.advanceReminderDays)
                        put("notes", o.notes)
                    })
                }
            })
            put("savedAiFavorites", JSONArray().apply {
                aiItems.forEach { a ->
                    put(JSONObject().apply {
                        put("id", a.id)
                        put("itemType", a.itemType)
                        put("contactName", a.contactName)
                        put("category", a.category)
                        put("tone", a.tone)
                        put("content", a.content)
                    })
                }
            })
            put("customCategories", JSONArray().apply {
                categories.forEach { cat ->
                    put(JSONObject().apply {
                        put("id", cat.id)
                        put("name", cat.name)
                    })
                }
            })
            put("dailyChallengeCompletions", JSONArray().apply {
                challenges.forEach { ch ->
                    put(JSONObject().apply {
                        put("dateKey", ch.dateKey)
                        put("challengeTitle", ch.challengeTitle)
                        put("completedAt", ch.completedAt)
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

        fun isValidCalendarDate(month: Int, day: Int, year: Int = 0): Boolean {
            if (month !in 1..12) return false
            val maxDay = when (month) {
                2 -> if (year > 0 && !isLeapYear(year)) 28 else 29
                4, 6, 9, 11 -> 30
                else -> 31
            }
            return day in 1..maxDay
        }

        private fun isLeapYear(year: Int): Boolean {
            return (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
        }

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
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.MONTH, month - 1)
                set(Calendar.DAY_OF_MONTH, day.coerceAtMost(getActualMaximum(Calendar.DAY_OF_MONTH)))
            }
            if (target.timeInMillis < today.timeInMillis) {
                target.add(Calendar.YEAR, 1)
                target.set(Calendar.DAY_OF_MONTH, day.coerceAtMost(target.getActualMaximum(Calendar.DAY_OF_MONTH)))
            }
            val diffMs = target.timeInMillis - today.timeInMillis
            // Add 12 hours before integer division so spring/autumn DST transitions never shift days by 1
            return ((diffMs + 12L * 60L * 60L * 1000L) / (24L * 60L * 60L * 1000L)).toInt()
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
