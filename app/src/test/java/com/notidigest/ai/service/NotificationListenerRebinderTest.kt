package com.notidigest.ai.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationListenerRebinderTest {

    @Test
    fun `isXiaomiFamily detects Xiaomi Redmi and POCO devices accurately`() {
        assertTrue(NotificationListenerRebinder.isXiaomiFamily("Xiaomi", "POCO"))
        assertTrue(NotificationListenerRebinder.isXiaomiFamily("Xiaomi", "Redmi"))
        assertTrue(NotificationListenerRebinder.isXiaomiFamily("XIAOMI", "xiaomi"))
        assertTrue(NotificationListenerRebinder.isXiaomiFamily("Other", "poco"))

        assertFalse(NotificationListenerRebinder.isXiaomiFamily("samsung", "samsung"))
        assertFalse(NotificationListenerRebinder.isXiaomiFamily("Google", "google"))
        assertFalse(NotificationListenerRebinder.isXiaomiFamily("OPPO", "OPPO"))
    }

    @Test
    fun `shouldAllowAutoToggle respects cooldown window to prevent toggle loops`() {
        val cooldown = NotificationListenerRebinder.AUTO_TOGGLE_COOLDOWN_MS

        assertTrue(NotificationListenerRebinder.shouldAllowAutoToggle(lastToggleMs = 0L, nowMs = 1_000L))
        assertFalse(
            NotificationListenerRebinder.shouldAllowAutoToggle(
                lastToggleMs = 10_000L,
                nowMs = 10_000L + cooldown - 1L
            )
        )
        assertTrue(
            NotificationListenerRebinder.shouldAllowAutoToggle(
                lastToggleMs = 10_000L,
                nowMs = 10_000L + cooldown
            )
        )
    }
}
