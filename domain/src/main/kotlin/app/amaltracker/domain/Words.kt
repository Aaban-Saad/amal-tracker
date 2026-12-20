package app.amaltracker.domain

/**
 * Display words of the domain (categories, prayers, tiers…) in the app's
 * language. The app sets [translate]; English stays the key and the default.
 */
object Words {
    @Volatile var translate: (String) -> String = { it }

    fun t(en: String): String = translate(en)

    /** [en] with {0}, {1}… filled from [args]. */
    fun t(en: String, vararg args: Any?): String {
        var s = translate(en)
        args.forEachIndexed { i, a -> s = s.replace("{$i}", a.toString()) }
        return s
    }
}
