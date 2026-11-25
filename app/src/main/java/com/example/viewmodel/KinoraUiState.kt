package com.example.viewmodel

import com.example.data.local.CommunicationLogEntity
import com.example.data.local.ContactEntity
import com.example.data.local.CustomCategoryEntity
import com.example.data.local.SavedAiItemEntity
import com.example.data.local.SpecialOccasionEntity
import com.example.data.local.UserPreferences
import com.example.data.remote.ConversationIdea
import com.example.data.remote.SmartFollowUpSuggestion
import com.example.data.repository.DailyChallenge
import com.example.data.repository.KinoraAnalytics

sealed interface AiTextState {
    data object Idle : AiTextState
    data object Loading : AiTextState
    data class Success(val text: String) : AiTextState
    data class Error(val message: String) : AiTextState
}

sealed interface ConversationIdeasState {
    data object Idle : ConversationIdeasState
    data object Loading : ConversationIdeasState
    data class Success(val ideas: List<ConversationIdea>) : ConversationIdeasState
    data class Error(val message: String) : ConversationIdeasState
}

sealed interface MessageGenerationState {
    data object Idle : MessageGenerationState
    data object Loading : MessageGenerationState
    data class Streaming(val text: String) : MessageGenerationState
    data class Success(val text: String) : MessageGenerationState
    data class Error(val message: String) : MessageGenerationState
}

sealed interface SmartFollowUpState {
    data object Idle : SmartFollowUpState
    data object Loading : SmartFollowUpState
    data class Ready(
        val contact: ContactEntity,
        val suggestion: SmartFollowUpSuggestion
    ) : SmartFollowUpState
    data class Error(val message: String) : SmartFollowUpState
}

sealed interface CloudSyncState {
    data object Idle : CloudSyncState
    data object Loading : CloudSyncState
    data class Success(val message: String) : CloudSyncState
    data class Error(val message: String) : CloudSyncState
}

data class TodayConnectionGoals(
    val callsDueToday: Int = 0,
    val messagesDueToday: Int = 0,
    val birthdaysTodayOrSoon: Int = 0,
    val dueContacts: List<ContactEntity> = emptyList(),
    val upcomingOccasions: List<Pair<SpecialOccasionEntity, Int>> = emptyList()
)

data class KinoraDashboardUiState(
    val preferences: UserPreferences = UserPreferences(),
    val contacts: List<ContactEntity> = emptyList(),
    val logs: List<CommunicationLogEntity> = emptyList(),
    val occasions: List<SpecialOccasionEntity> = emptyList(),
    val savedAiItems: List<SavedAiItemEntity> = emptyList(),
    val customCategories: List<CustomCategoryEntity> = emptyList(),
    val goals: TodayConnectionGoals = TodayConnectionGoals(),
    val dailyChallenge: DailyChallenge? = null,
    val challengeStreak: Int = 0,
    val analytics: KinoraAnalytics? = null
)
