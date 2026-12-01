package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CommChannel
import com.example.data.local.CommunicationLogEntity
import com.example.data.local.ContactEntity
import com.example.data.local.DefaultRelationshipCategories
import com.example.data.local.OccasionType
import com.example.data.local.SavedAiItemEntity
import com.example.data.local.SpecialOccasionEntity
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.CloudBackupRepository
import com.example.data.remote.KinoraAiService
import com.example.data.repository.KinoraRepository
import com.example.utils.KinoraErrorMapper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

enum class PeopleFilter(val label: String) {
    ALL("All Contacts"),
    FAMILY("Family"),
    FRIENDS("Friends"),
    IMPORTANT("Important People"),
    DUE("Due for Contact"),
    RECENTLY_CONTACTED("Recently Contacted"),
    UPCOMING_BIRTHDAYS("Upcoming Birthdays")
}

class KinoraViewModel(
    private val repository: KinoraRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val aiService: KinoraAiService,
    private val cloudBackupRepository: CloudBackupRepository,
    private val scheduleContactAlarm: (ContactEntity) -> Unit,
    private val cancelContactAlarm: (String) -> Unit
) : ViewModel() {

    companion object {
        private const val TAG = "KinoraViewModel"
    }

    private val _dailySuggestionState = MutableStateFlow<AiTextState>(AiTextState.Idle)
    val dailySuggestionState: StateFlow<AiTextState> = _dailySuggestionState.asStateFlow()

    private val _conversationIdeasState = MutableStateFlow<ConversationIdeasState>(ConversationIdeasState.Idle)
    val conversationIdeasState: StateFlow<ConversationIdeasState> = _conversationIdeasState.asStateFlow()

    private val _messageGenerationState = MutableStateFlow<MessageGenerationState>(MessageGenerationState.Idle)
    val messageGenerationState: StateFlow<MessageGenerationState> = _messageGenerationState.asStateFlow()

    private val _smartFollowUpState = MutableStateFlow<SmartFollowUpState>(SmartFollowUpState.Idle)
    val smartFollowUpState: StateFlow<SmartFollowUpState> = _smartFollowUpState.asStateFlow()

    private val _cloudSyncState = MutableStateFlow<CloudSyncState>(CloudSyncState.Idle)
    val cloudSyncState: StateFlow<CloudSyncState> = _cloudSyncState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _exportedJson = MutableStateFlow<String?>(null)
    val exportedJson: StateFlow<String?> = _exportedJson.asStateFlow()

    private var dailySuggestionJob: Job? = null
    private var conversationIdeasJob: Job? = null
    private var messageGenerationJob: Job? = null
    private var smartFollowUpJob: Job? = null
    private var cloudSyncJob: Job? = null

    init {
        viewModelScope.launch {
            val prefs = preferencesRepository.preferencesFlow.first { it.onboardingCompleted }
            val now = System.currentTimeMillis()
            val endOfToday = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }.timeInMillis
            val dueCount = repository.getAllContactsSnapshot().count { it.nextReminderAt <= endOfToday }
            val nextOccasion = repository.getAllOccasionsSnapshot()
                .map { it to KinoraRepository.daysUntilOccasion(it.month, it.day, now) }
                .filter { it.second in 0..30 }
                .minByOrNull { it.second }
                ?.let { (occ, days) -> "${occ.title} in $days days" }
            ensureDailySuggestion(prefs, dueCount, nextOccasion)
        }
    }

    val dashboardState: StateFlow<KinoraDashboardUiState> = combine(
        preferencesRepository.preferencesFlow,
        repository.contactsFlow,
        repository.logsFlow,
        repository.occasionsFlow,
        repository.savedAiFlow
    ) { prefs, contacts, logs, occasions, savedAi ->
        BaseCombined(prefs, contacts, logs, occasions, savedAi)
    }.combine(repository.customCategoriesFlow) { base, categories ->
        base to categories
    }.combine(repository.challengeCompletionsFlow) { (base, categories), completions ->
        val now = System.currentTimeMillis()
        val endOfToday = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis

        val dueContacts = base.contacts
            .filter { it.nextReminderAt <= endOfToday }
            .sortedBy { it.nextReminderAt }

        val callsDue = dueContacts.count {
            it.preferredChannel == CommChannel.PHONE_CALL.name ||
                it.preferredChannel == CommChannel.VIDEO_CALL.name
        }
        val messagesDue = dueContacts.count {
            it.preferredChannel == CommChannel.SMS.name ||
                it.preferredChannel == CommChannel.WHATSAPP.name
        }

        val upcomingOccasions = base.occasions
            .map { it to KinoraRepository.daysUntilOccasion(it.month, it.day, now) }
            .filter { it.second in 0..30 }
            .sortedBy { it.second }

        val birthdaysSoon = upcomingOccasions.count {
            it.first.occasionType == OccasionType.BIRTHDAY.name && it.second <= 7
        }

        val challenge = KinoraRepository.getDailyChallenge(completions, now)
        val streak = KinoraRepository.calculateStreak(completions, now)
        val analytics = KinoraRepository.computeAnalytics(
            contacts = base.contacts,
            logs = base.logs,
            occasions = base.occasions,
            completions = completions,
            nowMillis = now
        )

        KinoraDashboardUiState(
            preferences = base.prefs,
            contacts = base.contacts,
            logs = base.logs,
            occasions = base.occasions,
            savedAiItems = base.savedAi,
            customCategories = categories,
            goals = TodayConnectionGoals(
                callsDueToday = callsDue,
                messagesDueToday = messagesDue,
                birthdaysTodayOrSoon = birthdaysSoon,
                dueContacts = dueContacts,
                upcomingOccasions = upcomingOccasions
            ),
            dailyChallenge = challenge,
            challengeStreak = streak,
            analytics = analytics
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = KinoraDashboardUiState()
    )

    private data class BaseCombined(
        val prefs: UserPreferences,
        val contacts: List<ContactEntity>,
        val logs: List<CommunicationLogEntity>,
        val occasions: List<SpecialOccasionEntity>,
        val savedAi: List<SavedAiItemEntity>
    )

    fun observeContact(contactId: String) = repository.observeContact(contactId)

    fun observeLogsForContact(contactId: String) = repository.observeLogsForContact(contactId)

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun completeOnboarding(userName: String) {
        viewModelScope.launch {
            preferencesRepository.completeOnboarding(userName)
        }
    }

    fun saveContact(contact: ContactEntity) {
        viewModelScope.launch {
            try {
                val saved = repository.saveContact(contact)
                if (dashboardState.value.preferences.notificationsEnabled) {
                    scheduleContactAlarm(saved)
                }
                _snackbarMessage.value = "${saved.fullName} saved"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _snackbarMessage.value = KinoraErrorMapper.toUserMessage(e, "Could not save contact.")
            }
        }
    }

    fun importPhoneContacts(imported: List<Pair<String, String>>) {
        viewModelScope.launch {
            val existing = repository.getAllContactsSnapshot()
            val seenPhones = existing.map { it.phoneNumber.filter(Char::isDigit) }.toMutableSet()
            val defaultMinutes = dashboardState.value.preferences.defaultReminderTimeMinutes
            val notificationsAllowed = dashboardState.value.preferences.notificationsEnabled
            var addedCount = 0
            imported.forEach { (rawName, phone) ->
                val cleanName = rawName.trim().take(80)
                val digits = phone.filter(Char::isDigit)
                if (cleanName.isNotEmpty() && digits.isNotEmpty() && seenPhones.add(digits)) {
                    val saved = repository.saveContact(
                        ContactEntity(
                            fullName = cleanName,
                            phoneNumber = phone.trim().take(32),
                            relationshipCategory = DefaultRelationshipCategories.builtIn.first(),
                            preferredTimeMinutes = defaultMinutes
                        )
                    )
                    if (notificationsAllowed) {
                        scheduleContactAlarm(saved)
                    }
                    addedCount++
                }
            }
            _snackbarMessage.value = if (addedCount > 0) {
                "Imported $addedCount new contact(s)"
            } else {
                "Selected contacts are already in KINORA"
            }
        }
    }

    fun toggleFavorite(contact: ContactEntity) {
        viewModelScope.launch {
            repository.toggleFavorite(contact)
        }
    }

    fun toggleContactNotifications(contact: ContactEntity, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleContactNotifications(contact, enabled)
            val updated = contact.copy(notificationsEnabled = enabled)
            scheduleContactAlarm(updated)
        }
    }

    fun deleteContact(contactId: String) {
        viewModelScope.launch {
            cancelContactAlarm(contactId)
            repository.deleteContact(contactId)
            _snackbarMessage.value = "Contact deleted"
        }
    }

    fun recordCommunication(
        contact: ContactEntity,
        channel: String,
        notes: String,
        followUpDate: Long = 0L,
        followUpNote: String = "",
        requestSmartFollowUp: Boolean = false
    ) {
        viewModelScope.launch {
            repository.recordCommunication(contact, channel, notes, followUpDate, followUpNote)
            val refreshed = repository.getAllContactsSnapshot().firstOrNull { it.id == contact.id }
            if (refreshed != null && dashboardState.value.preferences.notificationsEnabled) {
                scheduleContactAlarm(refreshed)
            }
            _snackbarMessage.value = "Connection with ${contact.fullName} recorded"

            if (requestSmartFollowUp && notes.isNotBlank()) {
                generateSmartFollowUp(refreshed ?: contact, notes)
            }
        }
    }

    fun generateSmartFollowUp(contact: ContactEntity, noteText: String) {
        smartFollowUpJob?.cancel()
        smartFollowUpJob = viewModelScope.launch {
            _smartFollowUpState.value = SmartFollowUpState.Loading
            try {
                val lang = dashboardState.value.preferences.preferredLanguage
                val suggestion = aiService.generateFollowUpSuggestion(
                    contactFirstName = contact.fullName,
                    relationship = contact.relationshipCategory,
                    noteText = noteText,
                    preferredLanguage = lang
                )
                _smartFollowUpState.value = SmartFollowUpState.Ready(contact, suggestion)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Smart follow-up failed", e)
                _smartFollowUpState.value = SmartFollowUpState.Error(
                    KinoraErrorMapper.toUserMessage(e, "Could not generate follow-up suggestion.")
                )
            }
        }
    }

    fun acceptSmartFollowUp(
        contact: ContactEntity,
        daysFromNow: Int,
        followUpNote: String
    ) {
        viewModelScope.launch {
            val safeDays = daysFromNow.coerceIn(1, 30)
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, safeDays)
                set(Calendar.HOUR_OF_DAY, contact.preferredTimeMinutes / 60)
                set(Calendar.MINUTE, contact.preferredTimeMinutes % 60)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val targetTime = cal.timeInMillis
            val latestContact = repository.getAllContactsSnapshot().firstOrNull { it.id == contact.id } ?: contact
            repository.scheduleSmartFollowUp(latestContact, targetTime, followUpNote)
            if (dashboardState.value.preferences.notificationsEnabled) {
                scheduleContactAlarm(latestContact.copy(snoozedUntil = null, nextReminderAt = targetTime))
            }
            _smartFollowUpState.value = SmartFollowUpState.Idle
            _snackbarMessage.value = "Follow-up reminder set for $safeDays day(s) from now"
        }
    }

    fun dismissSmartFollowUp() {
        smartFollowUpJob?.cancel()
        _smartFollowUpState.value = SmartFollowUpState.Idle
    }

    fun snoozeReminder(contact: ContactEntity, hours: Int) {
        viewModelScope.launch {
            val ms = hours.coerceAtLeast(1) * 60L * 60L * 1000L
            repository.snoozeReminder(contact, ms)
            val updated = contact.copy(nextReminderAt = System.currentTimeMillis() + ms)
            if (dashboardState.value.preferences.notificationsEnabled) {
                scheduleContactAlarm(updated)
            }
            _snackbarMessage.value = "Snoozed ${contact.fullName} for ${hours}h"
        }
    }

    fun rescheduleReminder(contact: ContactEntity, newMillis: Long) {
        viewModelScope.launch {
            repository.rescheduleReminder(contact, newMillis)
            if (dashboardState.value.preferences.notificationsEnabled) {
                scheduleContactAlarm(contact.copy(nextReminderAt = newMillis))
            }
            _snackbarMessage.value = "Reminder rescheduled"
        }
    }

    fun markFollowUpDone(logId: String) {
        viewModelScope.launch {
            repository.markFollowUpDone(logId)
            _snackbarMessage.value = "Follow-up completed"
        }
    }

    fun saveOccasion(occasion: SpecialOccasionEntity) {
        viewModelScope.launch {
            try {
                repository.saveOccasion(occasion)
                _snackbarMessage.value = "Saved ${occasion.title}"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _snackbarMessage.value = KinoraErrorMapper.toUserMessage(e, "Could not save occasion.")
            }
        }
    }

    fun deleteOccasion(id: String) {
        viewModelScope.launch {
            repository.deleteOccasion(id)
            _snackbarMessage.value = "Occasion removed"
        }
    }

    fun addCustomCategory(name: String) {
        viewModelScope.launch {
            repository.addCustomCategory(name)
            _snackbarMessage.value = "Category '$name' added"
        }
    }

    fun completeDailyChallenge() {
        viewModelScope.launch {
            val challenge = dashboardState.value.dailyChallenge ?: return@launch
            repository.completeDailyChallenge(challenge.dateKey, challenge.title)
            _snackbarMessage.value = "Connection challenge completed!"
        }
    }

    private fun ensureDailySuggestion(
        prefs: UserPreferences,
        dueCount: Int,
        upcomingSummary: String?
    ) {
        val today = KinoraRepository.todayDateKey()
        if (prefs.lastDailySuggestionDate == today && prefs.cachedDailySuggestion.isNotBlank()) {
            _dailySuggestionState.value = AiTextState.Success(prefs.cachedDailySuggestion)
            return
        }
        refreshDailySuggestion(dueCount, upcomingSummary)
    }

    fun refreshDailySuggestion(
        dueCount: Int = dashboardState.value.goals.dueContacts.size,
        upcomingSummary: String? = dashboardState.value.goals.upcomingOccasions.firstOrNull()?.let { (o, d) ->
            "${o.title} in $d days"
        }
    ) {
        dailySuggestionJob?.cancel()
        dailySuggestionJob = viewModelScope.launch {
            _dailySuggestionState.value = AiTextState.Loading
            try {
                val lang = dashboardState.value.preferences.preferredLanguage
                val text = aiService.generateDailySuggestion(dueCount, upcomingSummary, lang)
                preferencesRepository.cacheDailySuggestion(KinoraRepository.todayDateKey(), text)
                _dailySuggestionState.value = AiTextState.Success(text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Daily suggestion failed", e)
                _dailySuggestionState.value = AiTextState.Error(
                    KinoraErrorMapper.toUserMessage(e, "Unable to fetch daily suggestion right now.")
                )
            }
        }
    }

    fun generateConversationStarters(
        contact: ContactEntity?,
        relationship: String,
        category: String,
        customContext: String
    ) {
        conversationIdeasJob?.cancel()
        conversationIdeasJob = viewModelScope.launch {
            _conversationIdeasState.value = ConversationIdeasState.Loading
            try {
                val prefs = dashboardState.value.preferences
                val contextToUse = buildString {
                    if (customContext.isNotBlank()) append(customContext.trim())
                    if (!prefs.aiContextMinimized && contact != null && contact.personalNotes.isNotBlank()) {
                        if (isNotEmpty()) append(". ")
                        append(contact.personalNotes)
                    }
                }
                val ideas = aiService.generateConversationStarters(
                    firstName = contact?.fullName,
                    relationship = relationship,
                    category = category,
                    optionalContext = contextToUse.takeIf { it.isNotBlank() },
                    preferredLanguage = contact?.preferredLanguage?.ifBlank { prefs.preferredLanguage }
                        ?: prefs.preferredLanguage,
                    minimizeContext = prefs.aiContextMinimized && customContext.isBlank()
                )
                _conversationIdeasState.value = ConversationIdeasState.Success(ideas)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Conversation starter generation failed", e)
                _conversationIdeasState.value = ConversationIdeasState.Error(
                    KinoraErrorMapper.toUserMessage(e, "Failed to generate conversation ideas.")
                )
            }
        }
    }

    fun generateMessage(
        contact: ContactEntity?,
        recipientName: String,
        relationship: String,
        category: String,
        tone: String,
        length: String,
        extraContext: String
    ) {
        messageGenerationJob?.cancel()
        messageGenerationJob = viewModelScope.launch {
            _messageGenerationState.value = MessageGenerationState.Loading
            try {
                val prefs = dashboardState.value.preferences
                val combinedContext = buildString {
                    if (extraContext.isNotBlank()) append(extraContext.trim())
                    if (!prefs.aiContextMinimized && contact != null && contact.personalNotes.isNotBlank()) {
                        if (isNotEmpty()) append(". ")
                        append(contact.personalNotes)
                    }
                }
                var latestText = ""
                aiService.generateMessageStream(
                    recipientName = recipientName.ifBlank { contact?.fullName.orEmpty() },
                    relationship = relationship,
                    category = category,
                    tone = tone,
                    length = length,
                    extraContext = combinedContext.takeIf { it.isNotBlank() },
                    preferredLanguage = contact?.preferredLanguage?.ifBlank { prefs.preferredLanguage }
                        ?: prefs.preferredLanguage
                ).collect { chunk ->
                    latestText = chunk
                    _messageGenerationState.value = MessageGenerationState.Streaming(chunk)
                }
                _messageGenerationState.value = MessageGenerationState.Success(latestText)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Message generation failed", e)
                _messageGenerationState.value = MessageGenerationState.Error(
                    KinoraErrorMapper.toUserMessage(e, "Failed to generate message.")
                )
            }
        }
    }

    fun updateGeneratedMessageText(edited: String) {
        _messageGenerationState.value = MessageGenerationState.Success(edited)
    }

    fun saveFavoriteAiItem(
        itemType: String,
        contact: ContactEntity?,
        category: String,
        tone: String?,
        content: String
    ) {
        viewModelScope.launch {
            repository.saveAiItem(
                SavedAiItemEntity(
                    itemType = itemType,
                    contactId = contact?.id,
                    contactName = contact?.fullName,
                    category = category,
                    tone = tone,
                    content = content
                )
            )
            _snackbarMessage.value = "Saved to favourites"
        }
    }

    fun deleteFavoriteAiItem(id: String) {
        viewModelScope.launch {
            repository.deleteAiItem(id)
            _snackbarMessage.value = "Removed from favourites"
        }
    }

    fun rewardAiBonusCredits(amount: Int = 5) {
        viewModelScope.launch {
            preferencesRepository.addAiBonusCredits(amount)
            _snackbarMessage.value = "Unlocked +$amount AI boost credits!"
        }
    }

    fun updateProfile(
        userName: String,
        preferredLanguage: String,
        defaultReminderTimeMinutes: Int,
        photoUri: String?
    ) {
        viewModelScope.launch {
            preferencesRepository.updateProfile(
                userName = userName,
                preferredLanguage = preferredLanguage,
                defaultReminderTimeMinutes = defaultReminderTimeMinutes,
                photoUri = photoUri
            )
            _snackbarMessage.value = "Profile updated"
        }
    }

    fun updateNotificationSettings(
        notificationsEnabled: Boolean,
        dailyChallengeEnabled: Boolean,
        birthdayAdvanceDays: Int
    ) {
        viewModelScope.launch {
            preferencesRepository.updateNotificationSettings(
                notificationsEnabled = notificationsEnabled,
                dailyChallengeNotificationsEnabled = dailyChallengeEnabled,
                birthdayAdvanceDays = birthdayAdvanceDays
            )
            val contacts = repository.getAllContactsSnapshot()
            if (notificationsEnabled) {
                contacts.forEach { scheduleContactAlarm(it) }
            } else {
                contacts.forEach { cancelContactAlarm(it.id) }
            }
            _snackbarMessage.value = "Notification settings saved"
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.updateThemeMode(mode)
        }
    }

    fun updateAiPrivacy(minimized: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateAiPrivacy(minimized)
        }
    }

    fun exportData() {
        viewModelScope.launch {
            _exportedJson.value = repository.exportAllDataAsJson()
        }
    }

    fun clearExportedJson() {
        _exportedJson.value = null
    }

    fun backupToCloudNow() {
        if (cloudSyncJob?.isActive == true) return
        cloudSyncJob = viewModelScope.launch {
            _cloudSyncState.value = CloudSyncState.Loading
            val prefs = preferencesRepository.preferencesFlow.first()
            val contacts = repository.getAllContactsSnapshot()
            val logs = repository.getAllLogsSnapshot()
            val occasions = repository.getAllOccasionsSnapshot()
            val aiItems = repository.getAllSavedAiSnapshot()
            val result = cloudBackupRepository.backupAllToCloud(
                preferences = prefs,
                contacts = contacts,
                logs = logs,
                occasions = occasions,
                savedAiItems = aiItems
            )
            result.onSuccess {
                val now = System.currentTimeMillis()
                preferencesRepository.setLastCloudBackupAt(now)
                _cloudSyncState.value = CloudSyncState.Success(
                    "Backed up ${contacts.size} contacts & ${logs.size} logs"
                )
            }.onFailure { err ->
                _cloudSyncState.value = CloudSyncState.Error(
                    KinoraErrorMapper.toUserMessage(err, "Cloud backup failed.")
                )
            }
        }
    }

    fun restoreFromCloudNow() {
        if (cloudSyncJob?.isActive == true) return
        cloudSyncJob = viewModelScope.launch {
            _cloudSyncState.value = CloudSyncState.Loading
            val result = cloudBackupRepository.restoreFromCloud()
            result.onSuccess { snapshot ->
                repository.restoreSnapshot(snapshot)
                val restoredPrefs = snapshot.profilePreferences
                if (restoredPrefs != null) {
                    val existing = preferencesRepository.preferencesFlow.first()
                    preferencesRepository.updateProfile(
                        userName = restoredPrefs.displayName.ifBlank { existing.userName },
                        preferredLanguage = restoredPrefs.preferredLanguage.ifBlank { existing.preferredLanguage },
                        defaultReminderTimeMinutes = restoredPrefs.defaultReminderTimeMinutes,
                        photoUri = existing.userPhotoUri
                    )
                    val parsedTheme = ThemeMode.entries.firstOrNull { it.name == restoredPrefs.themeModeName }
                    if (parsedTheme != null) {
                        preferencesRepository.updateThemeMode(parsedTheme)
                    }
                }
                val notificationsAllowed = preferencesRepository.preferencesFlow.first().notificationsEnabled
                if (notificationsAllowed) {
                    snapshot.contacts.forEach { scheduleContactAlarm(it) }
                }
                _cloudSyncState.value = CloudSyncState.Success(
                    "Restored ${snapshot.contacts.size} contacts & ${occasionsCount(snapshot.occasions.size)}"
                )
            }.onFailure { err ->
                _cloudSyncState.value = CloudSyncState.Error(
                    KinoraErrorMapper.toUserMessage(err, "Cloud restore failed.")
                )
            }
        }
    }

    private fun occasionsCount(n: Int): String = "$n occasion(s)"

    fun deleteAllUserData(deleteCloudToo: Boolean) {
        if (cloudSyncJob?.isActive == true) return
        cloudSyncJob = viewModelScope.launch {
            if (deleteCloudToo) {
                val cloudResult = cloudBackupRepository.deleteCloudBackup()
                if (cloudResult.isFailure) {
                    val err = cloudResult.exceptionOrNull()
                    _snackbarMessage.value = if (err != null) {
                        KinoraErrorMapper.toUserMessage(err, "Could not delete cloud backup.")
                    } else {
                        "Could not delete cloud backup."
                    }
                    return@launch
                }
            }
            val contacts = repository.getAllContactsSnapshot()
            contacts.forEach { cancelContactAlarm(it.id) }
            repository.clearAllLocalData()
            preferencesRepository.clearAllPreferences()
            _cloudSyncState.value = CloudSyncState.Idle
            _snackbarMessage.value = "All local data cleared"
        }
    }

    fun resetCloudSyncMessage() {
        _cloudSyncState.value = CloudSyncState.Idle
    }
}
