package com.notidigest.ai.worker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    fun `formats ScheduleConfig activeSlotsLabel accurately for 0, 1, 2, and 3+ slots`() {
        val disabled = ScheduleConfig(isEnabled = false)
        assertEquals("Đang tắt", disabled.activeSlotsLabel())

        val oneSlot = ScheduleConfig(
            isEnabled = true,
            slots = listOf(
                ScheduleSlot("s1", 12, 0, enabled = true),
                ScheduleSlot("s2", 18, 30, enabled = false)
            )
        )
        assertEquals("12:00", oneSlot.activeSlotsLabel())

        val twoSlots = ScheduleConfig(
            isEnabled = true,
            slots = listOf(
                ScheduleSlot("s1", 9, 15, enabled = true),
                ScheduleSlot("s2", 18, 30, enabled = true)
            )
        )
        assertEquals("09:15 · 18:30", twoSlots.activeSlotsLabel())

        val fourSlots = twoSlots.addSlot(21, 0).addSlot(7, 30)
        assertEquals("07:30 · 09:15 (+2)", fourSlots.activeSlotsLabel())
        assertEquals("07:30 · 09:15 · 18:30 · 21:00", fourSlots.fullActiveSlotsLabel())
    }

    @Test
    fun `ScheduleConfig addSlot, updateSlotTime, removeSlot, and JSON round-trip stay sorted and deduplicated`() {
        val base = ScheduleConfig(isEnabled = true) // 12:00, 18:30
        val added = base.addSlot(8, 15).addSlot(12, 0) // 12:00 đã có → không nhân đôi
        assertEquals(3, added.slots.size)
        assertEquals(listOf("08:15", "12:00", "18:30"), added.slots.map { it.formattedTime() })

        val encoded = ScheduleConfig.encodeSlots(added.slots)
        val decoded = ScheduleConfig.decodeSlots(encoded)
        assertTrue(decoded != null && decoded.size == 3)
        assertEquals(listOf("08:15", "12:00", "18:30"), decoded!!.map { it.formattedTime() })

        val removed = added.removeSlot(added.slots.first().id)
        assertEquals(2, removed.slots.size)
    }
}
