package app.amaltracker.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class CategoryTest {
    @Test
    fun keysRoundTrip() {
        Category.entries.forEach { assertEquals(it, Category.fromKey(it.key)) }
    }

    @Test
    fun unknownKeyFallsBackToOther() {
        assertEquals(Category.OTHER, Category.fromKey("nope"))
    }
}
