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

/** A newer APK on GitHub Releases. */
data class Update(val sha: String, val downloadUrl: String, val pageUrl: String)

/**
 * The APK is sideloaded, so the app asks GitHub itself. CI stamps each build
 * with its commit; the latest release names the commit it was built from.
 */
object UpdateChecker {
    private const val RELEASE = "https://api.github.com/repos/Aaban-Saad/amal-tracker/releases/tags/debug-latest"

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
            val sha = release["target_commitish"]!!.jsonPrimitive.content
            val apk = release["assets"]!!.jsonArray.map { it.jsonObject }
                .first { it["name"]!!.jsonPrimitive.content.endsWith(".apk") }
            if (sha == BuildConfig.GIT_SHA) null
            else Update(sha, apk["browser_download_url"]!!.jsonPrimitive.content, release["html_url"]!!.jsonPrimitive.content)
        }.getOrNull()
    }
}
