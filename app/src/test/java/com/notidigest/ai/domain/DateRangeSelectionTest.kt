package com.notidigest.ai.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DateRangeSelectionTest {

    @Test
    fun `normalizes reversed start and end dates automatically`() {
        val range = DateRangeSelection.of("2026-12-11", "2026-12-08")
        assertEquals("2026-12-08", range.startDateKey)
        assertEquals("2026-12-11", range.endDateKey)
        assertFalse(range.isSingleDay)
        assertEquals("2026-12-08..2026-12-11", range.storageKey)
        assertEquals("08/12 – 11/12", range.formatChipLabel())
        assertEquals("08/12 – 11/12/2026", range.formatDisplayVietnamese())
    }

    @Test
    fun `formats single day cleanly and uses single storageKey`() {
        val range = DateRangeSelection.single("2026-12-11")
        assertTrue(range.isSingleDay)
        assertEquals("2026-12-11", range.storageKey)
        assertEquals("11/12", range.formatChipLabel())
        assertEquals("11/12/2026", range.formatDisplayVietnamese())
    }

    @Test
    fun `distinguishes today, yesterday, and custom range accurately`() {
        val todayKey = "2026-12-11"
        val yesterdayKey = "2026-12-10"

        val todayRange = DateRangeSelection.single(todayKey)
        val yesterdayRange = DateRangeSelection.single(yesterdayKey)
        val customRange = DateRangeSelection.of("2026-12-05", "2026-12-11")

        assertTrue(todayRange.isToday(todayKey))
        assertFalse(todayRange.isCustom(todayKey, yesterdayKey))

        assertTrue(yesterdayRange.isYesterday(yesterdayKey))
        assertFalse(yesterdayRange.isCustom(todayKey, yesterdayKey))

        assertTrue(customRange.isCustom(todayKey, yesterdayKey))
    }
}
