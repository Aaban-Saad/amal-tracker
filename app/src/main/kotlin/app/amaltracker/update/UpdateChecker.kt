package app.amaltracker.update

import app.amaltracker.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL

/**
 * A newer APK on GitHub Releases. [version] names it: the release tag, or for
 * a debug build the commit debug-latest was built from.
 */
data class Update(val version: String, val downloadUrl: String, val pageUrl: String)

/**
 * The APK is sideloaded, so the app asks GitHub itself. A release build
 * compares its version with the latest release's tag. A debug build compares
 * the commit CI stamped on it with the one the debug-latest release was built from.
 */
object UpdateChecker {
    private const val REPO = "https://api.github.com/repos/Aaban-Saad/amal-tracker/releases"
    private val RELEASE = if (BuildConfig.DEBUG) "$REPO/tags/debug-latest" else "$REPO/latest"

    /** False for local builds, which have no commit stamp to compare. */
    val enabled: Boolean get() = BuildConfig.GIT_SHA.isNotBlank()

    /** Null when up to date, offline, or a local build. */
    suspend fun check(): Update? = if (!enabled) null else withContext(Dispatchers.IO) {
        runCatching {
            val conn = URL(RELEASE).openConnection() as HttpURLConnection
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val release = Json.parseToJsonElement(body).jsonObject
            val version = release[if (BuildConfig.DEBUG) "target_commitish" else "tag_name"]!!.jsonPrimitive.content
            val current = version == if (BuildConfig.DEBUG) BuildConfig.GIT_SHA else "v${BuildConfig.VERSION_NAME}"
            val apk = release["assets"]!!.jsonArray.map { it.jsonObject }
                .first { it["name"]!!.jsonPrimitive.content.endsWith(".apk") }
            if (current) null
            else Update(version, apk["browser_download_url"]!!.jsonPrimitive.content, release["html_url"]!!.jsonPrimitive.content)
        }.getOrNull()
    }
}
