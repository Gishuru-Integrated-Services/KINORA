package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Database(
    entities = [
        ContactEntity::class,
        CommunicationLogEntity::class,
        SpecialOccasionEntity::class,
        SavedAiItemEntity::class,
        CustomCategoryEntity::class,
        DailyChallengeCompletionEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class KinoraDatabase : RoomDatabase() {
    abstract fun contactDao(): ContactDao
    abstract fun communicationLogDao(): CommunicationLogDao
    abstract fun specialOccasionDao(): SpecialOccasionDao
    abstract fun savedAiDao(): SavedAiDao
    abstract fun customCategoryDao(): CustomCategoryDao
    abstract fun dailyChallengeDao(): DailyChallengeDao

    companion object {
        @Volatile
        private var INSTANCE: KinoraDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_communication_logs_contactId` ON `communication_logs` (`contactId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_special_occasions_contactId` ON `special_occasions` (`contactId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_saved_ai_items_contactId` ON `saved_ai_items` (`contactId`)"
                )
            }
        }

        fun getInstance(context: Context): KinoraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KinoraDatabase::class.java,
                    "kinora_database"
                ).addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

private val Context.kinoraDataStore: DataStore<Preferences> by preferencesDataStore(name = "kinora_prefs")

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val userName: String = "",
    val userPhotoUri: String? = null,
    val preferredLanguage: String = "English",
    val defaultReminderTimeMinutes: Int = 19 * 60,
    val notificationsEnabled: Boolean = true,
    val dailyChallengeNotificationsEnabled: Boolean = true,
    val birthdayAdvanceDays: Int = 1,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val aiContextMinimized: Boolean = true,
    val lastDailySuggestionDate: String = "",
    val cachedDailySuggestion: String = "",
    val aiBonusCredits: Int = 0,
    val lastCloudBackupAt: Long = 0L
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_PHOTO_URI = stringPreferencesKey("user_photo_uri")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val DEFAULT_REMINDER_MINUTES = intPreferencesKey("default_reminder_minutes")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val DAILY_CHALLENGE_NOTIFS = booleanPreferencesKey("daily_challenge_notifs")
        val BIRTHDAY_ADVANCE_DAYS = intPreferencesKey("birthday_advance_days")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AI_CONTEXT_MINIMIZED = booleanPreferencesKey("ai_context_minimized")
        val LAST_DAILY_SUGGESTION_DATE = stringPreferencesKey("last_daily_suggestion_date")
        val CACHED_DAILY_SUGGESTION = stringPreferencesKey("cached_daily_suggestion")
        val AI_BONUS_CREDITS = intPreferencesKey("ai_bonus_credits")
        val LAST_CLOUD_BACKUP_AT = longPreferencesKey("last_cloud_backup_at")
    }

    val preferencesFlow: Flow<UserPreferences> = context.kinoraDataStore.data.map { prefs ->
        UserPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            userName = prefs[Keys.USER_NAME] ?: "",
            userPhotoUri = prefs[Keys.USER_PHOTO_URI]?.takeIf { it.isNotBlank() },
            preferredLanguage = prefs[Keys.PREFERRED_LANGUAGE] ?: "English",
            defaultReminderTimeMinutes = prefs[Keys.DEFAULT_REMINDER_MINUTES] ?: (19 * 60),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            dailyChallengeNotificationsEnabled = prefs[Keys.DAILY_CHALLENGE_NOTIFS] ?: true,
            birthdayAdvanceDays = prefs[Keys.BIRTHDAY_ADVANCE_DAYS] ?: 1,
            themeMode = prefs[Keys.THEME_MODE]?.let { raw ->
                ThemeMode.entries.firstOrNull { it.name == raw }
            } ?: ThemeMode.SYSTEM,
            aiContextMinimized = prefs[Keys.AI_CONTEXT_MINIMIZED] ?: true,
            lastDailySuggestionDate = prefs[Keys.LAST_DAILY_SUGGESTION_DATE] ?: "",
            cachedDailySuggestion = prefs[Keys.CACHED_DAILY_SUGGESTION] ?: "",
            aiBonusCredits = prefs[Keys.AI_BONUS_CREDITS] ?: 0,
            lastCloudBackupAt = prefs[Keys.LAST_CLOUD_BACKUP_AT] ?: 0L
        )
    }

    suspend fun completeOnboarding(userName: String) {
        context.kinoraDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = true
            if (userName.isNotBlank()) {
                prefs[Keys.USER_NAME] = userName.trim()
            }
        }
    }

    suspend fun updateProfile(
        userName: String,
        preferredLanguage: String,
        defaultReminderTimeMinutes: Int,
        photoUri: String?
    ) {
        context.kinoraDataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = userName.trim()
            prefs[Keys.PREFERRED_LANGUAGE] = preferredLanguage.ifBlank { "English" }
            prefs[Keys.DEFAULT_REMINDER_MINUTES] = defaultReminderTimeMinutes.coerceIn(0, 1439)
            if (photoUri.isNullOrBlank()) {
                prefs.remove(Keys.USER_PHOTO_URI)
            } else {
                prefs[Keys.USER_PHOTO_URI] = photoUri
            }
        }
    }

    suspend fun updateNotificationSettings(
        notificationsEnabled: Boolean,
        dailyChallengeNotificationsEnabled: Boolean,
        birthdayAdvanceDays: Int
    ) {
        context.kinoraDataStore.edit { prefs ->
            prefs[Keys.NOTIFICATIONS_ENABLED] = notificationsEnabled
            prefs[Keys.DAILY_CHALLENGE_NOTIFS] = dailyChallengeNotificationsEnabled
            prefs[Keys.BIRTHDAY_ADVANCE_DAYS] = birthdayAdvanceDays.coerceIn(0, 14)
        }
    }

    suspend fun updateThemeMode(themeMode: ThemeMode) {
        context.kinoraDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = themeMode.name
        }
    }

    suspend fun updateAiPrivacy(minimized: Boolean) {
        context.kinoraDataStore.edit { prefs ->
            prefs[Keys.AI_CONTEXT_MINIMIZED] = minimized
        }
    }

    suspend fun cacheDailySuggestion(dateKey: String, suggestion: String) {
        context.kinoraDataStore.edit { prefs ->
            prefs[Keys.LAST_DAILY_SUGGESTION_DATE] = dateKey
            prefs[Keys.CACHED_DAILY_SUGGESTION] = suggestion
        }
    }

    suspend fun addAiBonusCredits(delta: Int) {
        context.kinoraDataStore.edit { prefs ->
            val current = prefs[Keys.AI_BONUS_CREDITS] ?: 0
            prefs[Keys.AI_BONUS_CREDITS] = (current + delta).coerceAtLeast(0)
        }
    }

    suspend fun setLastCloudBackupAt(epochMs: Long) {
        context.kinoraDataStore.edit { prefs ->
            prefs[Keys.LAST_CLOUD_BACKUP_AT] = epochMs
        }
    }

    suspend fun clearAllPreferences() {
        context.kinoraDataStore.edit { it.clear() }
    }
}
