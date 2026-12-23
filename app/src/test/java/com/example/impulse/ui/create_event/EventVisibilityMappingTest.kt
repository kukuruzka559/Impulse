package com.example.impulse.ui.create_event

import org.junit.Assert.assertEquals
import org.junit.Test

class EventVisibilityMappingTest {
    @Test
    fun personalCalendarMapsToPrivate() {
        assertEquals("PRIVATE", eventVisibilityCode("Личный календарь"))
    }

    @Test
    fun allDropdownOptionsMapToBackendVisibilityCodes() {
        assertEquals("PRIVATE", eventVisibilityCode("Личный календарь"))
        assertEquals("PUBLIC", eventVisibilityCode("Для всех"))
        assertEquals("FOLLOWERS_AND_FRIENDS", eventVisibilityCode("Для подписчиков и друзей"))
        assertEquals("FRIENDS_ONLY", eventVisibilityCode("Только для друзей"))
    }
}
