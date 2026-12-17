package com.picxy.dialer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DialerLogicTest {

    @Test
    fun initials_takeFirstVisibleCharacter() {
        assertEquals("A", DialerLogic.initials("alice"))
        assertEquals("B", DialerLogic.initials("  bob smith "))
        assertEquals("?", DialerLogic.initials(""))
        assertEquals("?", DialerLogic.initials("   "))
    }

    @Test
    fun formatCallDuration_formatsMinutesAndSeconds() {
        assertEquals("", DialerLogic.formatCallDuration(0))
        assertEquals("", DialerLogic.formatCallDuration(-3))
        assertEquals("1m 5s", DialerLogic.formatCallDuration(65))
        assertEquals("60m 0s", DialerLogic.formatCallDuration(3600))
    }

    @Test
    fun matchesQuery_blankMatchesEverythingElseBothFields() {
        assertTrue(DialerLogic.matchesQuery("", "Alice", "123"))
        assertTrue(DialerLogic.matchesQuery("  ", "Alice", "123"))
        assertTrue(DialerLogic.matchesQuery("ali", "Alice", "123"))
        assertTrue(DialerLogic.matchesQuery("23", "Alice", "+1 (23)"))
        assertTrue(DialerLogic.matchesQuery("123", "Alice", "12345"))
        assertFalse(DialerLogic.matchesQuery("bob", "Alice", "123"))
    }
}
