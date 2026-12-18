package app.amaltracker.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NumberEntryTest {
    @Test
    fun parsesPlainNumbers() {
        assertEquals(1000, NumberEntry.parse("1000", 0, NumberEntry.MAX_COUNT))
        assertEquals(1000, NumberEntry.parse("1,000", 0, NumberEntry.MAX_COUNT))
        assertEquals(33, NumberEntry.parse(" 033 ", 0, 100))
    }

    @Test
    fun zeroIsANumber() {
        assertEquals(0, NumberEntry.parse("0", 0, 10))
        assertEquals(1, NumberEntry.parse("00", 1, 10))
    }

    @Test
    fun emptyOrNoDigitsIsNull() {
        assertNull(NumberEntry.parse("", 0, 10))
        assertNull(NumberEntry.parse("abc", 0, 10))
    }

    @Test
    fun keepsWithinLimits() {
        assertEquals(20, NumberEntry.parse("500", 1, 20))
        assertEquals(1, NumberEntry.parse("0", 1, 20))
        assertEquals(NumberEntry.MAX_COUNT, NumberEntry.parse("12345678901234", 0, NumberEntry.MAX_COUNT))
    }

    @Test
    fun holdingSpeedsUp() {
        assertTrue(NumberEntry.repeatDelayMs(0) > NumberEntry.repeatDelayMs(10))
        assertTrue(NumberEntry.repeatDelayMs(10) > NumberEntry.repeatDelayMs(30))
        assertEquals(1, NumberEntry.repeatMultiplier(30, bigRange = false))
        assertEquals(1, NumberEntry.repeatMultiplier(3, bigRange = true))
        assertEquals(10, NumberEntry.repeatMultiplier(30, bigRange = true))
    }

    @Test
    fun bigRanges() {
        assertTrue(NumberEntry.isBigRange(0, NumberEntry.MAX_COUNT, 1))
        assertFalse(NumberEntry.isBigRange(1, 20, 1))
        assertFalse(NumberEntry.isBigRange(0, 180, 5))
        assertFalse(NumberEntry.isBigRange(0, 100, 5))
    }
}
