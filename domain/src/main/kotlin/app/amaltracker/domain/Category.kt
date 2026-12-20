package app.amaltracker.domain

/** Built-in amal categories. Each has a stable [key] used in the database. */
enum class Category(val key: String, private val en: String) {
    SALAH("salah", "Salah"),
    TILAWAT("tilawat", "Tilawat"),
    AZKAR("azkar", "Azkar"),
    SAWM("sawm", "Sawm"),
    SADAQAH("sadaqah", "Sadaqah"),
    DUA("dua", "Dua"),
    ILM("ilm", "Ilm"),
    OTHER("other", "Other");

    val displayName: String get() = Words.t(en)

    companion object {
        fun fromKey(key: String): Category = entries.firstOrNull { it.key == key } ?: OTHER
    }
}
