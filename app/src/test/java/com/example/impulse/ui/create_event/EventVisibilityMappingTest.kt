package com.example.impulse.ui.create_event

import org.junit.Assert.assertEquals
import org.junit.Test

class EventVisibilityMappingTest {
    @Test
    fun personalCalendarMapsToPrivate() {
        assertEquals("PRIVATE", eventVisibilityCode("Личный календарь"))
    }

    @Test
    fun otherVisibilityOptionsMapToPublic() {
        listOf(
            "Для всех",
            "Для подписчиков и друзей",
            "Только для друзей"
        ).forEach { option ->
            assertEquals("PUBLIC", eventVisibilityCode(option))
        }
    }
}
