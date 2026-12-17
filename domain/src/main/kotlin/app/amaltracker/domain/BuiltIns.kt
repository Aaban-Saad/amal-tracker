package app.amaltracker.domain

import java.time.LocalDate
import java.util.UUID

/** Stable ids derived from names, so the same thing gets the same id on every phone. */
object Ids {
    fun builtin(key: String): String = UUID.nameUUIDFromBytes("builtin:$key".toByteArray()).toString()

    /** One log per user, amal and period: two phones ticking offline merge into one row. */
    fun log(userId: String, amalId: String, periodKey: String): String =
        UUID.nameUUIDFromBytes("log:$userId:$amalId:$periodKey".toByteArray()).toString()

    fun random(): String = UUID.randomUUID().toString()
}

data class BuiltInAmal(
    val key: String,
    val name: String,
    val icon: String,
    val category: Category,
    val trackingType: TrackingType,
    val unit: String?,
    val target: Int,
    val weight: Int,
    val required: Boolean,
    val recurrence: Recurrence,
    val prayer: Prayer? = null,
) {
    val id: String get() = Ids.builtin(key)
}

/** The built-in amals at launch, as in the plan. */
object BuiltIns {
    /** Versions of built-ins start here; a person's own tracking starts at their profile date. */
    val EPOCH: LocalDate = LocalDate.of(2000, 1, 1)

    private val RAMADAN = Season(hijriMonth = 9)
    private fun salah(p: Prayer, icon: String) = BuiltInAmal(
        p.name.lowercase(), p.displayName, icon, Category.SALAH, TrackingType.TIERED, null, 1, 10, true, Recurrence.DAILY, p,
    )

    val ALL: List<BuiltInAmal> = listOf(
        salah(Prayer.FAJR, "🌅"),
        salah(Prayer.DHUHR, "☀️"),
        salah(Prayer.ASR, "🌤️"),
        salah(Prayer.MAGHRIB, "🌇"),
        salah(Prayer.ISHA, "🌙"),
        BuiltInAmal("witr", "Witr", "✨", Category.SALAH, TrackingType.CHECK, null, 1, 5, true, Recurrence.DAILY),
        BuiltInAmal("tahajjud", "Tahajjud", "🌌", Category.SALAH, TrackingType.CHECK, null, 1, 5, false, Recurrence.DAILY),
        BuiltInAmal("morning_azkar", "Morning azkar", "🌄", Category.AZKAR, TrackingType.CHECK, null, 1, 3, true, Recurrence.DAILY),
        BuiltInAmal("evening_azkar", "Evening azkar", "🌆", Category.AZKAR, TrackingType.CHECK, null, 1, 3, true, Recurrence.DAILY),
        BuiltInAmal("quran", "Quran reading", "📖", Category.TILAWAT, TrackingType.COUNT, "pages", 5, 5, true, Recurrence.DAILY),
        BuiltInAmal("kahf", "Surah Al-Kahf", "🕋", Category.TILAWAT, TrackingType.CHECK, null, 1, 5, true, Recurrence(Rule.Daily(setOf(5)))),
        BuiltInAmal("fast_mon_thu", "Fasting Monday and Thursday", "🌙", Category.SAWM, TrackingType.CHECK, null, 1, 5, false, Recurrence(Rule.Daily(setOf(1, 4)))),
        BuiltInAmal("ayyam_al_bid", "Ayyam al-Bid fast", "🌕", Category.SAWM, TrackingType.CHECK, null, 1, 5, false, Recurrence(Rule.MonthlyDays(setOf(13, 14, 15), CalendarKind.HIJRI))),
        BuiltInAmal("ramadan_fast", "Ramadan fast", "🌙", Category.SAWM, TrackingType.CHECK, null, 1, 10, true, Recurrence(Rule.Daily(), RAMADAN)),
        BuiltInAmal("taraweeh", "Taraweeh", "🕌", Category.SALAH, TrackingType.CHECK, null, 1, 5, false, Recurrence(Rule.Daily(), RAMADAN)),
        BuiltInAmal("arafah", "Fasting on Arafah", "⛰️", Category.SAWM, TrackingType.CHECK, null, 1, 5, false, Recurrence(Rule.Yearly(12, 9, CalendarKind.HIJRI))),
    )

    fun version(b: BuiltInAmal) = AmalVersion(BuiltIns.EPOCH, b.target, b.weight, b.required, b.recurrence)

    /** Suggested replacement amals for excused days. */
    val REPLACEMENTS: List<Triple<String, String, Category>> = listOf(
        Triple("Dhikr", "📿", Category.AZKAR),
        Triple("Dua", "🤲", Category.DUA),
        Triple("Istighfar", "💧", Category.AZKAR),
        Triple("Listening to Quran", "🎧", Category.TILAWAT),
        Triple("Sadaqah", "💝", Category.SADAQAH),
    )
}
