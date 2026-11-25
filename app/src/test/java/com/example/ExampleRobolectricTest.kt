package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("KINORA", appName)
  }

  @Test
  fun `calculateNextReminderMillis respects custom interval`() {
    val base = 1_700_000_000_000L
    val next = com.example.data.repository.KinoraRepository.calculateNextReminderMillis(
      fromMillis = base,
      frequency = com.example.data.local.ReminderFrequency.CUSTOM.name,
      customIntervalDays = 4,
      preferredTimeMinutes = 18 * 60,
      preferredDaysOfWeek = "",
      includeTodayIfFuture = false
    )
    assert(next > base)
  }

  @Test
  fun `streak counts consecutive completed challenge days`() {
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
