package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactDao {
    @Query("SELECT * FROM contacts ORDER BY isFavorite DESC, fullName ASC")
    fun observeContacts(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts")
    suspend fun getAllContactsSnapshot(): List<ContactEntity>

    @Query("SELECT * FROM contacts WHERE id = :id LIMIT 1")
    suspend fun getContactById(id: String): ContactEntity?

    @Query("SELECT * FROM contacts WHERE id = :id LIMIT 1")
    fun observeContactById(id: String): Flow<ContactEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContact(contact: ContactEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContacts(contacts: List<ContactEntity>)

    @Query("DELETE FROM contacts WHERE id = :id")
    suspend fun deleteContactById(id: String)

    @Query("DELETE FROM contacts")
    suspend fun deleteAllContacts()
}

@Dao
interface CommunicationLogDao {
    @Query("SELECT * FROM communication_logs ORDER BY timestamp DESC")
    fun observeAllLogs(): Flow<List<CommunicationLogEntity>>

    @Query("SELECT * FROM communication_logs WHERE contactId = :contactId ORDER BY timestamp DESC")
    fun observeLogsForContact(contactId: String): Flow<List<CommunicationLogEntity>>

    @Query("SELECT * FROM communication_logs")
    suspend fun getAllLogsSnapshot(): List<CommunicationLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLog(log: CommunicationLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLogs(logs: List<CommunicationLogEntity>)

    @Query("SELECT * FROM communication_logs WHERE contactId = :contactId ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestLogForContact(contactId: String): CommunicationLogEntity?

    @Query("UPDATE communication_logs SET followUpDate = :followUpDate, followUpNote = :followUpNote, followUpDone = 0 WHERE id = :logId")
    suspend fun attachFollowUpToLog(logId: String, followUpDate: Long, followUpNote: String)

    @Query("UPDATE communication_logs SET followUpDone = 1 WHERE id = :logId")
    suspend fun markFollowUpDone(logId: String)

    @Query("DELETE FROM communication_logs WHERE contactId = :contactId")
    suspend fun deleteLogsForContact(contactId: String)

    @Query("DELETE FROM communication_logs WHERE id = :id")
    suspend fun deleteLogById(id: String)

    @Query("DELETE FROM communication_logs")
    suspend fun deleteAllLogs()
}

@Dao
interface SpecialOccasionDao {
    @Query("SELECT * FROM special_occasions ORDER BY month ASC, day ASC")
    fun observeOccasions(): Flow<List<SpecialOccasionEntity>>

    @Query("SELECT * FROM special_occasions")
    suspend fun getAllOccasionsSnapshot(): List<SpecialOccasionEntity>

    @Query("SELECT * FROM special_occasions WHERE contactId = :contactId AND occasionType = :occasionType LIMIT 1")
    suspend fun getOccasionForContactAndType(contactId: String, occasionType: String): SpecialOccasionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOccasion(occasion: SpecialOccasionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOccasions(occasions: List<SpecialOccasionEntity>)

    @Query("DELETE FROM special_occasions WHERE id = :id")
    suspend fun deleteOccasionById(id: String)

    @Query("DELETE FROM special_occasions WHERE contactId = :contactId")
    suspend fun deleteOccasionsForContact(contactId: String)

    @Query("DELETE FROM special_occasions")
    suspend fun deleteAllOccasions()
}

@Dao
interface SavedAiDao {
    @Query("SELECT * FROM saved_ai_items ORDER BY createdAt DESC")
    fun observeSavedItems(): Flow<List<SavedAiItemEntity>>

    @Query("SELECT * FROM saved_ai_items")
    suspend fun getAllSavedItemsSnapshot(): List<SavedAiItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedItem(item: SavedAiItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedItems(items: List<SavedAiItemEntity>)

    @Query("DELETE FROM saved_ai_items WHERE id = :id")
    suspend fun deleteSavedItemById(id: String)

    @Query("DELETE FROM saved_ai_items")
    suspend fun deleteAllSavedItems()
}

@Dao
interface CustomCategoryDao {
    @Query("SELECT * FROM custom_categories ORDER BY name ASC")
    fun observeCategories(): Flow<List<CustomCategoryEntity>>

    @Query("SELECT * FROM custom_categories ORDER BY name ASC")
    suspend fun getAllCategoriesSnapshot(): List<CustomCategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategory(category: CustomCategoryEntity)

    @Query("DELETE FROM custom_categories WHERE id = :id")
    suspend fun deleteCategoryById(id: String)

    @Query("DELETE FROM custom_categories")
    suspend fun deleteAllCategories()
}

@Dao
interface DailyChallengeDao {
    @Query("SELECT * FROM daily_challenge_completions ORDER BY dateKey DESC")
    fun observeCompletions(): Flow<List<DailyChallengeCompletionEntity>>

    @Query("SELECT * FROM daily_challenge_completions ORDER BY dateKey DESC")
    suspend fun getAllCompletionsSnapshot(): List<DailyChallengeCompletionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun markCompleted(completion: DailyChallengeCompletionEntity)

    @Query("DELETE FROM daily_challenge_completions")
    suspend fun deleteAllCompletions()
}
