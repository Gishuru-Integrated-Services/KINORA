package com.example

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
import com.example.data.repository.KinoraRepository
import com.example.monetization.AdMobConfig
import com.example.utils.ContactActionsHelper
import com.example.utils.DateFormatHelper
import com.example.utils.KinoraErrorMapper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.Calendar
import java.util.TimeZone

class ExampleUnitTest {

  @Test
  fun calculateNextReminderMillis_respectsCustomInterval() {
    val base = 1_700_000_000_000L
    val next = KinoraRepository.calculateNextReminderMillis(
      fromMillis = base,
      frequency = ReminderFrequency.CUSTOM.name,
      customIntervalDays = 4,
      preferredTimeMinutes = 18 * 60,
      preferredDaysOfWeek = "",
      includeTodayIfFuture = false
    )
    assertTrue(next > base)
  }

  @Test
  fun streak_countsConsecutiveCompletedChallengeDays() {
    val now = System.currentTimeMillis()
    val todayKey = KinoraRepository.todayDateKey(now)
    val yesterdayKey = KinoraRepository.todayDateKey(now - 24L * 60L * 60L * 1000L)
    val streak = KinoraRepository.calculateStreak(
      listOf(
        DailyChallengeCompletionEntity(todayKey, "Call someone"),
        DailyChallengeCompletionEntity(yesterdayKey, "Thank someone")
      ),
      now
    )
    assertEquals(2, streak)
  }

  @Test
  fun admobConfig_validatesFormatAndSafeTestDefaults() {
    assertTrue(AdMobConfig.appId.startsWith("ca-app-pub-"))
    assertTrue(AdMobConfig.bannerAdUnitId.startsWith("ca-app-pub-"))
    assertTrue(AdMobConfig.interstitialAdUnitId.startsWith("ca-app-pub-"))
    assertTrue(AdMobConfig.rewardedAdUnitId.startsWith("ca-app-pub-"))

    assertTrue(AdMobConfig.isValidAppId("ca-app-pub-3940256099942544~3347511713"))
    assertFalse(AdMobConfig.isValidAppId("ca-app-pub-3940256099942544/6300978111"))
    assertFalse(AdMobConfig.isValidAppId("invalid-id"))

    assertTrue(AdMobConfig.isValidAdUnitId("ca-app-pub-3940256099942544/6300978111"))
    assertFalse(AdMobConfig.isValidAdUnitId("ca-app-pub-3940256099942544~3347511713"))
  }

  @Test
  fun isValidCalendarDate_rejectsInvalidDatesAndNonLeapFeb29() {
    assertTrue(KinoraRepository.isValidCalendarDate(2, 29, 0))
    assertTrue(KinoraRepository.isValidCalendarDate(2, 29, 2024))
    assertFalse(KinoraRepository.isValidCalendarDate(2, 29, 2023))
    assertFalse(KinoraRepository.isValidCalendarDate(4, 31, 2025))
    assertFalse(KinoraRepository.isValidCalendarDate(2, 30, 0))
    assertFalse(KinoraRepository.isValidCalendarDate(13, 1, 0))
  }

  @Test
  fun daysUntilOccasion_resilientAcrossDstTransition() {
    val originalTz = TimeZone.getDefault()
    try {
      TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
      val marchBeforeDst = Calendar.getInstance().apply {
        set(2025, Calendar.MARCH, 8, 12, 0, 0)
        set(Calendar.MILLISECOND, 0)
      }.timeInMillis
      // March 9, 2025 is spring-forward (23-hour day in NY); daysUntilOccasion must still be 2 days for March 10
      val days = KinoraRepository.daysUntilOccasion(3, 10, marchBeforeDst)
      assertEquals(2, days)
    } finally {
      TimeZone.setDefault(originalTz)
    }
  }

  @Test
  fun formatMonthDay_handlesLeapDayAndRejectsOverflowDates() {
    val feb29 = DateFormatHelper.formatMonthDay(2, 29)
    assertTrue(feb29.contains("29"))
    assertFalse(feb29.contains("Mar", ignoreCase = true))
    assertEquals("Invalid date", DateFormatHelper.formatMonthDay(4, 31))
    assertEquals("Not set", DateFormatHelper.formatMonthDay(0, 15))
  }

  @Test
  fun phoneValidation_acceptsInternationalAndRejectsInvalidInput() {
    assertTrue(ContactActionsHelper.isValidPhoneNumber(""))
    assertTrue(ContactActionsHelper.isValidPhoneNumber("+234 803 123 4567"))
    assertTrue(ContactActionsHelper.isValidPhoneNumber("(555) 234-5678"))
    assertFalse(ContactActionsHelper.isValidPhoneNumber("12345"))
    assertFalse(ContactActionsHelper.isValidPhoneNumber("555-CALL-ME"))
  }

  @Test
  fun errorMapper_mapsNetworkAuthQuotaAndValidationErrorsCleanly() {
    assertTrue(KinoraErrorMapper.toUserMessage(SocketTimeoutException("read timed out"), "fallback").contains("timed out"))
    assertTrue(KinoraErrorMapper.toUserMessage(IOException("network error"), "fallback").contains("offline", ignoreCase = true))
    assertTrue(KinoraErrorMapper.toUserMessage(SecurityException("PERMISSION_DENIED: missing auth"), "fallback").contains("sign in", ignoreCase = true))
    assertTrue(KinoraErrorMapper.toUserMessage(IllegalStateException("RESOURCE_EXHAUSTED"), "fallback").contains("busy", ignoreCase = true))
    assertEquals("Invalid date", KinoraErrorMapper.toUserMessage(IllegalArgumentException("Invalid date"), "fallback"))
  }

  @Test
  fun scheduleSmartFollowUp_attachesToLatestLogWithoutResettingSchedule() = runTest {
    val contactDao = FakeContactDao()
    val logDao = FakeLogDao()
    val occasionDao = FakeOccasionDao()
    val repository = KinoraRepository(
      contactDao = contactDao,
      logDao = logDao,
      occasionDao = occasionDao,
      savedAiDao = FakeSavedAiDao(),
      customCategoryDao = FakeCustomCategoryDao(),
      dailyChallengeDao = FakeDailyChallengeDao()
    )

    val saved = repository.saveContact(
      ContactEntity(
        id = "c1",
        fullName = "Ada Okafor",
        phoneNumber = "+2348012345678",
        relationshipCategory = "Family",
        birthdayMonth = 5,
        birthdayDay = 12
      )
    )
    assertEquals(1, occasionDao.items.value.size)
    assertEquals(OccasionType.BIRTHDAY.name, occasionDao.items.value.first().occasionType)

    repository.recordCommunication(saved, CommChannel.PHONE_CALL.name, "Discussed upcoming exams")
    assertEquals(1, logDao.items.value.size)

    val followUpTarget = System.currentTimeMillis() + 3L * 24L * 60L * 60L * 1000L
    repository.scheduleSmartFollowUp(saved, followUpTarget, "Wish her luck on exams!")

    val updatedContact = contactDao.getContactById("c1")!!
    assertEquals(followUpTarget, updatedContact.nextReminderAt)
    assertEquals(1, logDao.items.value.size)
    val attachedLog = logDao.items.value.first()
    assertEquals(followUpTarget, attachedLog.followUpDate)
    assertEquals("Wish her luck on exams!", attachedLog.followUpNote)
    assertFalse(attachedLog.followUpDone)

    repository.deleteContact("c1")
    assertTrue(contactDao.items.value.isEmpty())
    assertTrue(logDao.items.value.isEmpty())
    assertTrue(occasionDao.items.value.isEmpty())
  }
}

private class FakeContactDao : ContactDao {
  val items = MutableStateFlow<List<ContactEntity>>(emptyList())
  override fun observeContacts(): Flow<List<ContactEntity>> = items
  override suspend fun getAllContactsSnapshot(): List<ContactEntity> = items.value
  override suspend fun getContactById(id: String): ContactEntity? = items.value.firstOrNull { it.id == id }
  override fun observeContactById(id: String): Flow<ContactEntity?> = items.map { l -> l.firstOrNull { it.id == id } }
  override suspend fun upsertContact(contact: ContactEntity) {
    items.value = items.value.filterNot { it.id == contact.id } + contact
  }
  override suspend fun upsertContacts(contacts: List<ContactEntity>) {
    val ids = contacts.map { it.id }.toSet()
    items.value = items.value.filterNot { it.id in ids } + contacts
  }
  override suspend fun deleteContactById(id: String) { items.value = items.value.filterNot { it.id == id } }
  override suspend fun deleteAllContacts() { items.value = emptyList() }
}

private class FakeLogDao : CommunicationLogDao {
  val items = MutableStateFlow<List<CommunicationLogEntity>>(emptyList())
  override fun observeAllLogs(): Flow<List<CommunicationLogEntity>> = items
  override fun observeLogsForContact(contactId: String): Flow<List<CommunicationLogEntity>> =
    items.map { l -> l.filter { it.contactId == contactId } }
  override suspend fun getAllLogsSnapshot(): List<CommunicationLogEntity> = items.value
  override suspend fun upsertLog(log: CommunicationLogEntity) {
    items.value = items.value.filterNot { it.id == log.id } + log
  }
  override suspend fun upsertLogs(logs: List<CommunicationLogEntity>) {
    val ids = logs.map { it.id }.toSet()
    items.value = items.value.filterNot { it.id in ids } + logs
  }
  override suspend fun getLatestLogForContact(contactId: String): CommunicationLogEntity? =
    items.value.filter { it.contactId == contactId }.maxByOrNull { it.timestamp }
  override suspend fun attachFollowUpToLog(logId: String, followUpDate: Long, followUpNote: String) {
    items.value = items.value.map {
      if (it.id == logId) it.copy(followUpDate = followUpDate, followUpNote = followUpNote, followUpDone = false)
      else it
    }
  }
  override suspend fun markFollowUpDone(logId: String) {
    items.value = items.value.map { if (it.id == logId) it.copy(followUpDone = true) else it }
  }
  override suspend fun deleteLogsForContact(contactId: String) { items.value = items.value.filterNot { it.contactId == contactId } }
  override suspend fun deleteLogById(id: String) { items.value = items.value.filterNot { it.id == id } }
  override suspend fun deleteAllLogs() { items.value = emptyList() }
}

private class FakeOccasionDao : SpecialOccasionDao {
  val items = MutableStateFlow<List<SpecialOccasionEntity>>(emptyList())
  override fun observeOccasions(): Flow<List<SpecialOccasionEntity>> = items
  override suspend fun getAllOccasionsSnapshot(): List<SpecialOccasionEntity> = items.value
  override suspend fun getOccasionForContactAndType(contactId: String, occasionType: String): SpecialOccasionEntity? =
    items.value.firstOrNull { it.contactId == contactId && it.occasionType == occasionType }
  override suspend fun upsertOccasion(occasion: SpecialOccasionEntity) {
    items.value = items.value.filterNot { it.id == occasion.id } + occasion
  }
  override suspend fun upsertOccasions(occasions: List<SpecialOccasionEntity>) {
    val ids = occasions.map { it.id }.toSet()
    items.value = items.value.filterNot { it.id in ids } + occasions
  }
  override suspend fun deleteOccasionById(id: String) { items.value = items.value.filterNot { it.id == id } }
  override suspend fun deleteOccasionsForContact(contactId: String) { items.value = items.value.filterNot { it.contactId == contactId } }
  override suspend fun deleteAllOccasions() { items.value = emptyList() }
}

private class FakeSavedAiDao : SavedAiDao {
  val items = MutableStateFlow<List<SavedAiItemEntity>>(emptyList())
  override fun observeSavedItems(): Flow<List<SavedAiItemEntity>> = items
  override suspend fun getAllSavedItemsSnapshot(): List<SavedAiItemEntity> = items.value
  override suspend fun upsertSavedItem(item: SavedAiItemEntity) {
    items.value = items.value.filterNot { it.id == item.id } + item
  }
  override suspend fun upsertSavedItems(itemsList: List<SavedAiItemEntity>) {
    val ids = itemsList.map { it.id }.toSet()
    items.value = items.value.filterNot { it.id in ids } + itemsList
  }
  override suspend fun deleteSavedItemById(id: String) { items.value = items.value.filterNot { it.id == id } }
  override suspend fun deleteAllSavedItems() { items.value = emptyList() }
}

private class FakeCustomCategoryDao : CustomCategoryDao {
  val items = MutableStateFlow<List<CustomCategoryEntity>>(emptyList())
  override fun observeCategories(): Flow<List<CustomCategoryEntity>> = items
  override suspend fun getAllCategoriesSnapshot(): List<CustomCategoryEntity> = items.value
  override suspend fun upsertCategory(category: CustomCategoryEntity) {
    items.value = items.value.filterNot { it.id == category.id } + category
  }
  override suspend fun deleteCategoryById(id: String) { items.value = items.value.filterNot { it.id == id } }
  override suspend fun deleteAllCategories() { items.value = emptyList() }
}

private class FakeDailyChallengeDao : DailyChallengeDao {
  val items = MutableStateFlow<List<DailyChallengeCompletionEntity>>(emptyList())
  override fun observeCompletions(): Flow<List<DailyChallengeCompletionEntity>> = items
  override suspend fun getAllCompletionsSnapshot(): List<DailyChallengeCompletionEntity> = items.value
  override suspend fun markCompleted(completion: DailyChallengeCompletionEntity) {
    items.value = items.value.filterNot { it.dateKey == completion.dateKey } + completion
  }
  override suspend fun deleteAllCompletions() { items.value = emptyList() }
}
