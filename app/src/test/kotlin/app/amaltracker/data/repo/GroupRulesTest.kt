package app.amaltracker.data.repo

import app.amaltracker.data.local.LogEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GroupRulesTest {
    @Test
    fun inviteCodeComesOutOfCodesAndLinks() {
        assertEquals("AB12CD34", GroupRepository.parseCode(" ab12cd34 "))
        assertEquals("AB12CD34", GroupRepository.parseCode(GroupRepository.LINK + "AB12CD34"))
        assertEquals("AB12CD34", GroupRepository.parseCode("amaltracker://join/AB12CD34"))
        assertEquals("AB12CD34", GroupRepository.parseCode("Join my group on Amal Tracker: ${GroupRepository.LINK}AB12CD34"))
        assertNull(GroupRepository.parseCode("abc"))
    }

    @Test
    fun boardsUseTheFrozenValue() {
        val l = LogEntity("l", "u", "t", "2026-12-01", value = 5, loggedAt = 1, updatedAt = 1)
        assertEquals(5, l.toBoardEntry()!!.value)
        assertEquals(2, l.copy(boardValue = 2).toBoardEntry()!!.value)
        assertNull(l.copy(deleted = true).toBoardEntry())
        // Deleted after the window: the board keeps what it had.
        assertEquals(2, l.copy(deleted = true, boardValue = 2).toBoardEntry()!!.value)
    }
}
