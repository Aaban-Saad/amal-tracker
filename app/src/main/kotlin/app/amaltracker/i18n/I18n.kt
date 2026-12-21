package app.amaltracker.i18n

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.amaltracker.domain.Words
import java.util.Locale

/** The app's languages. English text is the key; Bangla comes from [BN]. */
enum class Lang(val code: String, val label: String) {
    EN("en", "English"),
    BN("bn", "বাংলা"),
}

/**
 * The language chosen on this phone. It is Compose state, so every screen that
 * called [tr] redraws in the new language as soon as it changes.
 */
object I18n {
    private const val PREFS = "settings"
    private const val KEY = "language"

    var lang by mutableStateOf(Lang.EN)
        private set

    /** True once a language has been picked on this phone (first run asks). */
    var chosen by mutableStateOf(false)
        private set

    fun load(context: Context) {
        Words.translate = { trRaw(it) }
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val code = p.getString(KEY, null)
        chosen = code != null
        lang = Lang.entries.firstOrNull { it.code == code } ?: Lang.EN
    }

    fun set(context: Context, l: Lang) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, l.code).apply()
        lang = l
        chosen = true
    }

    /** For dates: Bangla month and day names when Bangla is on. */
    val locale: Locale get() = if (lang == Lang.BN) Locale.forLanguageTag("bn-BD") else Locale.getDefault()
}

/** [en] in the chosen language, digits untouched; English when there is no translation. */
fun trRaw(en: String): String = if (I18n.lang == Lang.BN) BN[en] ?: en else en

/** [en] with {0}, {1}… filled from [args], digits untouched: for text that leaves the app, like an invite. */
fun trRaw(en: String, vararg args: Any?): String {
    var s = trRaw(en)
    args.forEachIndexed { i, a -> s = s.replace("{$i}", a.toString()) }
    return s
}

/** [en] in the chosen language, with its numbers in that language too. */
fun tr(en: String): String = digits(trRaw(en))

/** [en] with {0}, {1}… filled from [args], in the chosen language. */
fun tr(en: String, vararg args: Any?): String = digits(trRaw(en, *args))

/** Numbers in the chosen language's digits: 0-9 become ০-৯ in Bangla. */
fun digits(s: String): String =
    if (I18n.lang != Lang.BN || s.none { it in '0'..'9' }) s
    else buildString(s.length) { s.forEach { append(if (it in '0'..'9') '০' + (it - '0') else it) } }
