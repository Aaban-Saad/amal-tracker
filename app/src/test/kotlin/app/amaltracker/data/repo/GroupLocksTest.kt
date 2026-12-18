package app.amaltracker.data.repo

import app.amaltracker.data.local.GroupAmalEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GroupLocksTest {
    private fun entry(group: String, tid: String, required: Boolean? = null, removed: Long? = null, added: Long = 1) =
        GroupAmalEntity(group, tid, required = required, addedAt = added, removedAt = removed, updatedAt = 1)

    private val names = mapOf("g1" to "Family", "g2" to "Friends")
    private val own = mapOf("fajr" to true, "kahf" to false, "quran" to true)

    @Test
    fun groupRequiresByItsOwnFlagOrTheAmals() {
        val locked = GroupLocks.requiredByGroups(
            listOf(entry("g1", "fajr"), entry("g1", "kahf"), entry("g1", "quran", required = false), entry("g2", "kahf", required = true, added = 2)),
            names::get, own::get,
        )
        // fajr: the amal's own flag; kahf: optional in Family but Friends requires it; quran: Family made it optional.
        assertEquals(mapOf("fajr" to "Family", "kahf" to "Friends"), locked)
    }

    @Test
    fun archivedEntriesAndUnknownAmalsDontLock() {
        val locked = GroupLocks.requiredByGroups(
            listOf(entry("g1", "fajr", required = true, removed = 5), entry("g1", "new")),
            names::get, own::get,
        )
        assertTrue(locked.isEmpty())
    }

    @Test
    fun aRequiredGroupAmalCantStayOptional() {
        // Member made a required amal optional: back to the amal's own flag.
        assertNull(GroupLocks.lockedOverride(false, ownRequired = true, groupRequires = true))
        // The group requires an amal that is optional on its own.
        assertEquals(true, GroupLocks.lockedOverride(null, ownRequired = false, groupRequires = true))
        // Already required: unchanged.
        assertNull(GroupLocks.lockedOverride(null, ownRequired = true, groupRequires = true))
        assertEquals(true, GroupLocks.lockedOverride(true, ownRequired = false, groupRequires = true))
        // No group requires it: the member's choice stands.
        assertEquals(false, GroupLocks.lockedOverride(false, ownRequired = true, groupRequires = false))
    }

    @Test
    fun groupOnlyAmalsLeaveEvenAfterTheMemberChangedThem() {
        assertTrue(GroupLocks.leavesList(viaGroup = "g1", onlyThroughGroups = false))
        // The ghost: a group's own amal whose link to the group was lost.
        assertTrue(GroupLocks.leavesList(viaGroup = null, onlyThroughGroups = true))
        // A built-in or the member's own amal they chose themselves stays.
        assertFalse(GroupLocks.leavesList(viaGroup = null, onlyThroughGroups = false))
    }
}
