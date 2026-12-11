package com.notidigest.ai.worker

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class DigestSchedulerTest {

    private val vnZone: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")

    @Test
    fun `computes same-day delay when target time is still ahead`() {
        val now = ZonedDateTime.of(2026, 12, 11, 10, 0, 0, 0, vnZone)
        val delayMs = DigestScheduler.computeInitialDelayMillis(12, 0, now)
        assertEquals(TimeUnit.HOURS.toMillis(2), delayMs)
    }

    @Test
    fun `rolls delay to tomorrow when target time already passed today`() {
        val now = ZonedDateTime.of(2026, 12, 11, 19, 0, 0, 0, vnZone)
        val delayMs = DigestScheduler.computeInitialDelayMillis(12, 0, now)
        assertEquals(TimeUnit.HOURS.toMillis(17), delayMs)
    }

    @Test
    fun `rolls delay to 24 hours later when current time equals target minute`() {
        val now = ZonedDateTime.of(2026, 12, 11, 12, 0, 0, 0, vnZone)
        val delayMs = DigestScheduler.computeInitialDelayMillis(12, 0, now)
        assertEquals(TimeUnit.HOURS.toMillis(24), delayMs)
    }

    @Test
    fun `formats ScheduleConfig activeSlotsLabel accurately for 0, 1, and 2 slots`() {
        val disabled = ScheduleConfig(isEnabled = false)
        assertEquals("Đang tắt", disabled.activeSlotsLabel())

        val oneSlot = ScheduleConfig(
            isEnabled = true,
            slot1Enabled = true,
            slot1Hour = 12,
            slot1Minute = 0,
            slot2Enabled = false
        )
        assertEquals("12:00", oneSlot.activeSlotsLabel())

        val twoSlots = ScheduleConfig(
            isEnabled = true,
            slot1Enabled = true,
            slot1Hour = 9,
            slot1Minute = 15,
            slot2Enabled = true,
            slot2Hour = 18,
            slot2Minute = 30
        )
        assertEquals("09:15 · 18:30", twoSlots.activeSlotsLabel())
    }
}
