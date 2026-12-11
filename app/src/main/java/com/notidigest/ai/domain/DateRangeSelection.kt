package com.notidigest.ai.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

data class DateRangeSelection(
    val startDateKey: String,
    val endDateKey: String
) {
    val isSingleDay: Boolean
        get() = startDateKey == endDateKey

    val storageKey: String
        get() = if (isSingleDay) startDateKey else "$startDateKey..$endDateKey"

    fun isToday(todayKey: String): Boolean = isSingleDay && startDateKey == todayKey

    fun isYesterday(yesterdayKey: String): Boolean = isSingleDay && startDateKey == yesterdayKey

    fun isCustom(todayKey: String, yesterdayKey: String): Boolean {
        return !isToday(todayKey) && !isYesterday(yesterdayKey)
    }

    fun formatDisplayVietnamese(): String {
        val start = parseLocalDate(startDateKey)
        val end = parseLocalDate(endDateKey)
        if (start == null || end == null) {
            return if (isSingleDay) startDateKey else "$startDateKey – $endDateKey"
        }
        return when {
            isSingleDay -> start.format(fullViFormatter)
            start.year == end.year -> "${start.format(shortViFormatter)} – ${end.format(fullViFormatter)}"
            else -> "${start.format(fullViFormatter)} – ${end.format(fullViFormatter)}"
        }
    }

    fun formatChipLabel(): String {
        val start = parseLocalDate(startDateKey)
        val end = parseLocalDate(endDateKey)
        if (start == null || end == null) {
            return if (isSingleDay) startDateKey else "$startDateKey–$endDateKey"
        }
        return if (isSingleDay) {
            start.format(shortViFormatter)
        } else {
            "${start.format(shortViFormatter)} – ${end.format(shortViFormatter)}"
        }
    }

    fun toUtcRangeMillis(): Pair<Long?, Long?> {
        val startMs = parseLocalDate(startDateKey)
            ?.atStartOfDay(ZoneOffset.UTC)
            ?.toInstant()
            ?.toEpochMilli()
        val endMs = parseLocalDate(endDateKey)
            ?.atStartOfDay(ZoneOffset.UTC)
            ?.toInstant()
            ?.toEpochMilli()
        return startMs to endMs
    }

    companion object {
        private val isoFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
        private val shortViFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM")
        private val fullViFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

        fun of(startDateKey: String, endDateKey: String): DateRangeSelection {
            return if (startDateKey <= endDateKey) {
                DateRangeSelection(startDateKey, endDateKey)
            } else {
                DateRangeSelection(endDateKey, startDateKey)
            }
        }

        fun single(dateKey: String): DateRangeSelection = DateRangeSelection(dateKey, dateKey)

        fun today(zoneId: ZoneId = ZoneId.systemDefault()): DateRangeSelection {
            val key = LocalDate.now(zoneId).format(isoFormatter)
            return DateRangeSelection(key, key)
        }

        fun yesterday(zoneId: ZoneId = ZoneId.systemDefault()): DateRangeSelection {
            val key = LocalDate.now(zoneId).minusDays(1).format(isoFormatter)
            return DateRangeSelection(key, key)
        }

        fun lastNDays(days: Int, zoneId: ZoneId = ZoneId.systemDefault()): DateRangeSelection {
            val safeDays = days.coerceAtLeast(1)
            val end = LocalDate.now(zoneId)
            val start = end.minusDays((safeDays - 1).toLong())
            return DateRangeSelection(start.format(isoFormatter), end.format(isoFormatter))
        }

        fun fromUtcPickerMillis(startUtcMillis: Long, endUtcMillis: Long?): DateRangeSelection {
            val startKey = Instant.ofEpochMilli(startUtcMillis)
                .atZone(ZoneOffset.UTC)
                .toLocalDate()
                .format(isoFormatter)
            val endKey = if (endUtcMillis != null) {
                Instant.ofEpochMilli(endUtcMillis)
                    .atZone(ZoneOffset.UTC)
                    .toLocalDate()
                    .format(isoFormatter)
            } else {
                startKey
            }
            return of(startKey, endKey)
        }

        private fun parseLocalDate(key: String): LocalDate? {
            return runCatching { LocalDate.parse(key, isoFormatter) }.getOrNull()
        }
    }
}
