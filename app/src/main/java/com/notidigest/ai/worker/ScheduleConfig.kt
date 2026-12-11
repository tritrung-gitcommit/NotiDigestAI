package com.notidigest.ai.worker

import java.util.Locale

data class ScheduleConfig(
    val isEnabled: Boolean = false,
    val slot1Enabled: Boolean = true,
    val slot1Hour: Int = 12,
    val slot1Minute: Int = 0,
    val slot2Enabled: Boolean = true,
    val slot2Hour: Int = 18,
    val slot2Minute: Int = 30,
    val onlyIfNewNotifications: Boolean = true
) {
    fun slot1Formatted(): String = formatTime(slot1Hour, slot1Minute)

    fun slot2Formatted(): String = formatTime(slot2Hour, slot2Minute)

    fun activeSlots(): List<Pair<Int, Int>> {
        if (!isEnabled) return emptyList()
        val list = mutableListOf<Pair<Int, Int>>()
        if (slot1Enabled) list.add(slot1Hour to slot1Minute)
        if (slot2Enabled) list.add(slot2Hour to slot2Minute)
        return list
    }

    fun activeSlotsLabel(): String {
        val slots = activeSlots()
        if (slots.isEmpty()) return "Đang tắt"
        return slots.joinToString(" · ") { (h, m) -> formatTime(h, m) }
    }

    companion object {
        fun formatTime(hour: Int, minute: Int): String {
            return String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        }
    }
}
