package app.amaltracker.update

import app.amaltracker.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL

/** A newer APK on GitHub Releases. [version] is the release tag, such as v1.3.5. */
data class Update(val version: String, val downloadUrl: String, val pageUrl: String)

/**
 * The APK is sideloaded, so the app asks GitHub itself. Only tagged releases
 * are offered, never the debug-latest build that every push to main replaces,
 * so a debug build moves to the next real version and then stays on releases.
 */
object UpdateChecker {
    private const val LATEST = "https://api.github.com/repos/Aaban-Saad/amal-tracker/releases/latest"

    /** CI writes "Build N" (its run number, the APK's versionCode) into each release's notes. */
    private val BUILD = Regex("""\bBuild (\d+)\b""")

    /** False for local builds, which have no CI build number to compare. */
    val enabled: Boolean get() = BuildConfig.GIT_SHA.isNotBlank()

    /** Null when up to date, offline, or a local build. */
    suspend fun check(): Update? = if (!enabled) null else withContext(Dispatchers.IO) {
        runCatching {
            val conn = URL(LATEST).openConnection() as HttpURLConnection
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            newer(Json.parseToJsonElement(body).jsonObject, BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME, BuildConfig.DEBUG)
        }.getOrNull()
    }

    /**
     * The update [release] offers this install, or null. A release that names
     * its build is newer when that build number is higher than [versionCode].
     * An older release that doesn't is only offered to a release build of
     * another version, so a debug build is never told to go back to it.
     */
    fun newer(release: JsonObject, versionCode: Int, versionName: String, debug: Boolean): Update? {
        if (release["prerelease"]?.jsonPrimitive?.content == "true" || release["draft"]?.jsonPrimitive?.content == "true") return null
        val tag = release["tag_name"]!!.jsonPrimitive.content
        val build = release["body"]?.jsonPrimitive?.content?.let { BUILD.find(it) }?.groupValues?.get(1)?.toIntOrNull()
        val isNewer = if (build != null) build > versionCode else !debug && tag != "v$versionName"
        if (!isNewer) return null
        val apk = release["assets"]!!.jsonArray.map { it.jsonObject }
            .firstOrNull { it["name"]!!.jsonPrimitive.content.endsWith(".apk") } ?: return null
        return Update(tag, apk["browser_download_url"]!!.jsonPrimitive.content, release["html_url"]!!.jsonPrimitive.content)
    }
}
