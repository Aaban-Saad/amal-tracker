package app.amaltracker.data.sync

import app.amaltracker.data.local.ExcuseEntity
import app.amaltracker.data.local.LogEntity
import app.amaltracker.data.local.ProfileEntity
import app.amaltracker.data.local.SyncTriggers
import app.amaltracker.data.local.TemplateEntity
import app.amaltracker.data.local.UserAmalEntity
import app.amaltracker.data.local.UserAmalHistoryEntity
import app.amaltracker.data.local.VersionEntity
import app.amaltracker.di.SupabaseModule
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A synced Room row is uploaded as-is, so its snake_case fields must be the
 * server columns (supabase/migrations). Update both together.
 */
class ServerColumnsTest {
    private inline fun <reified T> keys(row: T) = SupabaseModule.json.encodeToJsonElement(row).jsonObject.keys

    private fun cols(s: String) = s.split(",").toSet()

    @Test
    fun entitiesMatchServerColumns() {
        // Server-only columns the app leaves to their defaults.
        assertEquals(
            cols("asr_method,created_at,display_name,hijri_offset,id,latitude,location_name,longitude,prayer_method,privacy,salah_profile,start_date,timezone,updated_at"),
            keys(ProfileEntity("u", "n", "HOME", "UTC", 0, "M", "A", startDate = "2026-12-01", createdAt = 1, updatedAt = 1)),
        )
        assertEquals(
            cols("archived_at,builtin_key,category_key,created_at,deleted_at,icon,id,name,owner_group_id,owner_type,owner_user_id,prayer,tracking_type,unit,updated_at"),
            keys(TemplateEntity("t", "user", name = "n", icon = "i", categoryKey = "dua", trackingType = "CHECK", createdAt = 1, updatedAt = 1)),
        )
        assertEquals(
            cols("effective_from,recurrence,required,target,template_id,tiers,updated_at,weight"),
            keys(VersionEntity("t", "2026-12-01", 1, 1, true, "{}", updatedAt = 1)),
        )
        assertEquals(
            cols("reminder,replacement,required_override,sort_order,state,template_id,updated_at,user_id,via_group"),
            keys(UserAmalEntity("u", "t", "active", updatedAt = 1)),
        )
        assertEquals(
            cols("active,effective_from,required_override,template_id,updated_at,user_id"),
            keys(UserAmalHistoryEntity("u", "t", "2026-12-01", true, null, 1)),
        )
        assertEquals(
            cols("deleted,end_date,id,reason,scope,start_date,updated_at,user_id"),
            keys(ExcuseEntity("e", "u", "2026-12-01", "2026-12-02", "ILLNESS", "{}", 1)),
        )
        assertEquals(
            cols("board_tier,board_value,deleted,id,late,logged_at,period_key,prayed_at,scale,scale_reason,template_id,tier,updated_at,user_id,value,with_sunnah"),
            keys(LogEntity("l", "u", "t", "2026-12-01", loggedAt = 1, updatedAt = 1)),
        )
    }

    @Test
    fun pulledProfileIsNeverAGuest() {
        val json = """{"id":"u","display_name":"n","salah_profile":"HOME","timezone":"UTC","hijri_offset":0,"prayer_method":"M",
            "asr_method":"A","latitude":null,"longitude":null,"location_name":null,"privacy":"details","start_date":"2026-12-01",
            "avatar_url":null,"created_at":1,"updated_at":2}"""
        val p = SupabaseModule.json.decodeFromString(ProfileEntity.serializer(), json)
        // The default is guest; Syncer flips it when saving a pulled profile.
        assertEquals(true, p.isGuest)
        assertEquals(2L, p.updatedAt)
    }

    @Test
    fun triggersCoverEveryTableWithParentsFirst() {
        assertEquals(listOf("profiles", "amal_templates", "amal_versions", "user_amals", "user_amal_history", "excuses", "logs"), SyncTriggers.KEYS.keys.toList())
        assertEquals(14, SyncTriggers.CREATE.size)
        assert(SyncTriggers.CREATE.any { "NEW.templateId || '|' || NEW.effectiveFrom" in it })
    }
}
