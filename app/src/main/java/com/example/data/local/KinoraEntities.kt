package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

enum class CommChannel(val label: String) {
    PHONE_CALL("Phone Call"),
    SMS("SMS"),
    WHATSAPP("WhatsApp"),
    VIDEO_CALL("Video Call")
}

enum class ReminderFrequency(val label: String, val defaultDays: Int) {
    EVERY_DAY("Every day", 1),
    EVERY_2_DAYS("Every 2 days", 2),
    TWICE_A_WEEK("Twice a week", 3),
    ONCE_A_WEEK("Once a week", 7),
    EVERY_2_WEEKS("Every 2 weeks", 14),
    ONCE_A_MONTH("Once a month", 30),
    EVERY_3_MONTHS("Every 3 months", 90),
    CUSTOM("Custom schedule", 5)
}

enum class OccasionType(val label: String) {
    BIRTHDAY("Birthday"),
    ANNIVERSARY("Wedding Anniversary"),
    WEDDING("Wedding Date"),
    GRADUATION("Graduation"),
    FAMILY_EVENT("Family Event"),
    OTHER("Memorable Occasion")
}

enum class ThemeMode(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light Mode"),
    DARK("Dark Mode")
}

object DefaultRelationshipCategories {
    val builtIn = listOf(
        "Parents",
        "Husband/Wife",
        "Children",
        "Brothers and Sisters",
        "Other Family Members",
        "Relatives",
        "Close Friends",
        "Best Friends",
        "Mentors",
        "Colleagues",
        "Other Important People"
    )

    val familySet = setOf(
        "Parents",
        "Husband/Wife",
        "Children",
        "Brothers and Sisters",
        "Other Family Members",
        "Relatives"
    )

    val friendsSet = setOf(
        "Close Friends",
        "Best Friends"
    )
}

@Entity(tableName = "contacts")
data class ContactEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val fullName: String,
    val phoneNumber: String,
    val relationshipCategory: String,
    val photoUri: String? = null,
    val birthdayMonth: Int = 0, // 1..12, 0 if unset
    val birthdayDay: Int = 0,   // 1..31, 0 if unset
    val birthdayYear: Int = 0,  // 0 if unknown/unset
    val location: String = "",
    val preferredChannel: String = CommChannel.PHONE_CALL.name,
    val preferredTimeMinutes: Int = 19 * 60, // 7:00 PM
    val frequency: String = ReminderFrequency.ONCE_A_WEEK.name,
    val customIntervalDays: Int = 7,
    val preferredDaysOfWeek: String = "", // Comma-separated DayOfWeek ints 1..7
    val personalNotes: String = "",
    val preferredLanguage: String = "English",
    val isFavorite: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val callReminderEnabled: Boolean = true,
    val messageReminderEnabled: Boolean = true,
    val lastContactedAt: Long = 0L,
    val nextReminderAt: Long = System.currentTimeMillis(),
    val snoozedUntil: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "communication_logs",
    indices = [Index(value = ["contactId"])]
)
data class CommunicationLogEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val contactId: String,
    val contactName: String,
    val timestamp: Long = System.currentTimeMillis(),
    val channel: String,
    val notes: String = "",
    val followUpDate: Long = 0L,
    val followUpNote: String = "",
    val followUpDone: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "special_occasions",
    indices = [Index(value = ["contactId"])]
)
data class SpecialOccasionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val contactId: String? = null,
    val contactName: String,
    val title: String,
    val occasionType: String = OccasionType.BIRTHDAY.name,
    val month: Int, // 1..12
    val day: Int,   // 1..31
    val year: Int = 0,
    val advanceReminderDays: Int = 1,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "saved_ai_items",
    indices = [Index(value = ["contactId"])]
)
data class SavedAiItemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val itemType: String, // "CONVERSATION_IDEA" or "MESSAGE"
    val contactId: String? = null,
    val contactName: String? = null,
    val category: String,
    val tone: String? = null,
    val content: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_categories")
data class CustomCategoryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "daily_challenge_completions")
data class DailyChallengeCompletionEntity(
    @PrimaryKey val dateKey: String, // YYYY-MM-DD
    val challengeTitle: String,
    val completedAt: Long = System.currentTimeMillis()
)
