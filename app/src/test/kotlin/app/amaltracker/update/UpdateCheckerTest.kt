package app.amaltracker.update

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UpdateCheckerTest {
    private fun release(tag: String, body: String, prerelease: Boolean = false): JsonObject = Json.parseToJsonElement(
        """{"tag_name":"$tag","prerelease":$prerelease,"draft":false,"body":"$body",
           "html_url":"https://github.com/r/$tag",
           "assets":[{"name":"amal-tracker-$tag.apk","browser_download_url":"https://dl/$tag.apk"}]}""",
    ).jsonObject

    @Test
    fun debugBuildIsOfferedANewerRelease() {
        val u = UpdateChecker.newer(release("v1.3.5", "Build 60."), versionCode = 58, versionName = "1.0.0-dev", debug = true)
        assertEquals("v1.3.5", u?.version)
        assertEquals("https://dl/v1.3.5.apk", u?.downloadUrl)
    }

    @Test
    fun debugBuildNewerThanTheReleaseSeesNothing() {
        assertNull(UpdateChecker.newer(release("v1.3.5", "Build 60."), versionCode = 61, versionName = "1.0.0-dev", debug = true))
    }

    @Test
    fun theInstalledReleaseIsNotOfferedAgain() {
        assertNull(UpdateChecker.newer(release("v1.3.5", "Build 60."), versionCode = 60, versionName = "1.3.5", debug = false))
    }

    @Test
    fun releaseBuildIsOfferedTheNextRelease() {
        assertEquals("v1.3.6", UpdateChecker.newer(release("v1.3.6", "Build 64."), versionCode = 60, versionName = "1.3.5", debug = false)?.version)
    }

    @Test
    fun aReleaseWithoutABuildNumberIsNeverOfferedToADebugBuild() {
        assertNull(UpdateChecker.newer(release("v1.3.4", "Download it"), versionCode = 50, versionName = "1.0.0-dev", debug = true))
        assertEquals("v1.3.4", UpdateChecker.newer(release("v1.3.4", "Download it"), versionCode = 50, versionName = "1.3.3", debug = false)?.version)
    }

    @Test
    fun preReleasesAreIgnored() {
        assertNull(UpdateChecker.newer(release("debug-latest", "Build 99.", prerelease = true), versionCode = 50, versionName = "1.0.0-dev", debug = true))
    }
}
