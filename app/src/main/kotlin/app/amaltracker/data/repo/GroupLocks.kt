package app.amaltracker.data.repo

import app.amaltracker.i18n.tr
import app.amaltracker.data.local.GroupAmalEntity

/**
 * The rules for amals a group puts on a member's list.
 *
 * A group can make an amal required for its members: then the member can't
 * turn it optional on their own list. A group can't make one optional for
 * them, though: if no group requires it, the member chooses.
 */
object GroupLocks {
    /**
     * The amals that a group in [current] requires, each with the name of the
     * first group that does. [current] holds the set entries of the groups the
     * user is in now (archived entries left out). [ownRequired] gives an amal's
     * own required flag, or null if its rules haven't arrived yet.
     */
    fun requiredByGroups(
        current: List<GroupAmalEntity>,
        groupName: (String) -> String?,
        ownRequired: (String) -> Boolean?,
    ): Map<String, String> = buildMap {
        for (e in current.sortedBy { it.addedAt }) {
            if (e.removedAt != null || e.templateId in this) continue
            if (e.required ?: ownRequired(e.templateId) ?: continue) put(e.templateId, groupName(e.groupId) ?: tr("Your group"))
        }
    }

    /**
     * The member's override that keeps an amal required when a group requires
     * it. Returns [current] unchanged when nothing needs to change.
     */
    fun lockedOverride(current: Boolean?, ownRequired: Boolean, groupRequires: Boolean): Boolean? = when {
        !groupRequires || (current ?: ownRequired) -> current
        ownRequired -> null
        else -> true
    }

    /**
     * Whether an amal on the list should leave it, given it's no longer in
     * any current group set. Amals a group added leave, and so do amals the
     * member could only have through a group (a group's own or a co-member's),
     * even if the member's settings for them changed since.
     */
    fun leavesList(viaGroup: String?, onlyThroughGroups: Boolean): Boolean = viaGroup != null || onlyThroughGroups
}
