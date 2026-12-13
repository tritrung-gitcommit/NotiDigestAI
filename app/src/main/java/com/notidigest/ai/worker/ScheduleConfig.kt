package com.notidigest.ai.worker

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale

@Serializable
data class ScheduleSlot(
    val id: String,
    val hour: Int,
    val minute: Int,
    val enabled: Boolean = true
) {
    fun formattedTime(): String = ScheduleConfig.formatTime(hour, minute)

    fun minuteOfDay(): Int = hour.coerceIn(0, 23) * 60 + minute.coerceIn(0, 59)

    fun periodLabel(): String = when (hour.coerceIn(0, 23)) {
        in 5..10 -> "Buổi sáng"
        in 11..13 -> "Buổi trưa"
        in 14..17 -> "Buổi chiều"
        in 18..21 -> "Buổi tối"
        else -> "Đêm / Khuya"
    }
}

data class ScheduleConfig(
    val isEnabled: Boolean = false,
    val slots: List<ScheduleSlot> = DEFAULT_SLOTS,
    val onlyIfNewNotifications: Boolean = true
) {
    fun activeSlots(): List<ScheduleSlot> {
        if (!isEnabled) return emptyList()
        return slots
            .filter { it.enabled }
            .sortedBy { it.minuteOfDay() }
    }

    fun activeSlotsLabel(): String {
        val active = activeSlots()
        if (active.isEmpty()) return "Đang tắt"
        return if (active.size <= 2) {
            active.joinToString(" · ") { it.formattedTime() }
        } else {
            val firstTwo = active.take(2).joinToString(" · ") { it.formattedTime() }
            "$firstTwo (+${active.size - 2})"
        }
    }

    fun fullActiveSlotsLabel(): String {
        val active = activeSlots()
        if (active.isEmpty()) return "Đang tắt"
        return active.joinToString(" · ") { it.formattedTime() }
    }

    fun canAddMoreSlots(): Boolean = slots.size < MAX_SLOTS

    fun addSlot(hour: Int, minute: Int): ScheduleConfig {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        val existingIdx = slots.indexOfFirst { it.hour == h && it.minute == m }
        if (existingIdx >= 0) {
            val updated = slots.toMutableList()
            updated[existingIdx] = updated[existingIdx].copy(enabled = true)
            return copy(slots = updated.sortedBy { it.minuteOfDay() })
        }
        if (slots.size >= MAX_SLOTS) return this

        val newId = "slot_${String.format(Locale.US, "%02d%02d", h, m)}_${System.currentTimeMillis() % 10_000}"
        val updated = (slots + ScheduleSlot(id = newId, hour = h, minute = m, enabled = true))
            .sortedBy { it.minuteOfDay() }
        return copy(slots = updated)
    }

    fun updateSlotTime(slotId: String, hour: Int, minute: Int): ScheduleConfig {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        val duplicateOther = slots.firstOrNull { it.id != slotId && it.hour == h && it.minute == m }
        val updated = if (duplicateOther != null) {
            // Tránh trùng giờ với mốc khác → giữ mốc kia ở trạng thái bật
            slots.filterNot { it.id == slotId }.map {
                if (it.id == duplicateOther.id) it.copy(enabled = true) else it
            }
        } else {
            slots.map { slot ->
                if (slot.id == slotId) slot.copy(hour = h, minute = m, enabled = true) else slot
            }
        }
        return copy(slots = updated.sortedBy { it.minuteOfDay() })
    }

    fun toggleSlot(slotId: String, enabled: Boolean): ScheduleConfig {
        val updated = slots.map { slot ->
            if (slot.id == slotId) slot.copy(enabled = enabled) else slot
        }
        return copy(slots = updated)
    }

    fun removeSlot(slotId: String): ScheduleConfig {
        if (slots.size <= 1) return this
        return copy(slots = slots.filterNot { it.id == slotId })
    }

    companion object {
        const val MAX_SLOTS = 8
        private val json = Json { ignoreUnknownKeys = true }

        val DEFAULT_SLOTS: List<ScheduleSlot> = listOf(
            ScheduleSlot(id = "slot_1", hour = 12, minute = 0, enabled = true),
            ScheduleSlot(id = "slot_2", hour = 18, minute = 30, enabled = true)
        )

        fun formatTime(hour: Int, minute: Int): String {
            return String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        }

        fun encodeSlots(slots: List<ScheduleSlot>): String {
            val cleaned = slots
                .map { it.copy(hour = it.hour.coerceIn(0, 23), minute = it.minute.coerceIn(0, 59)) }
                .distinctBy { it.hour to it.minute }
                .sortedBy { it.minuteOfDay() }
                .take(MAX_SLOTS)
            return json.encodeToString(cleaned)
        }

        fun decodeSlots(rawJson: String?): List<ScheduleSlot>? {
            if (rawJson.isNullOrBlank()) return null
            return runCatching {
                json.decodeFromString<List<ScheduleSlot>>(rawJson)
                    .map { it.copy(hour = it.hour.coerceIn(0, 23), minute = it.minute.coerceIn(0, 59)) }
                    .distinctBy { it.hour to it.minute }
                    .sortedBy { it.minuteOfDay() }
                    .take(MAX_SLOTS)
                    .takeIf { it.isNotEmpty() }
            }.getOrNull()
        }
    }
}
