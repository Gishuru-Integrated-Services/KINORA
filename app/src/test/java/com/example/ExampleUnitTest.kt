package com.example

import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun calculateNextReminderMillis_respectsCustomInterval() {
    val base = 1_700_000_000_000L
    val next = com.example.data.repository.KinoraRepository.calculateNextReminderMillis(
      fromMillis = base,
      frequency = com.example.data.local.ReminderFrequency.CUSTOM.name,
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
    val todayKey = com.example.data.repository.KinoraRepository.todayDateKey(now)
    val yesterdayKey = com.example.data.repository.KinoraRepository.todayDateKey(now - 24L * 60L * 60L * 1000L)
    val streak = com.example.data.repository.KinoraRepository.calculateStreak(
      listOf(
        com.example.data.local.DailyChallengeCompletionEntity(todayKey, "Call someone"),
        com.example.data.local.DailyChallengeCompletionEntity(yesterdayKey, "Thank someone")
      ),
      now
    )
    assertEquals(2, streak)
  }
}
