package be.capicharge.installer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Robolectric for `org.json`, which the plain JVM only has as stubs. */
@RunWith(RobolectricTestRunner::class)
class InstallerLogicTest {
    private fun release(tag: String, vararg assets: String, draft: Boolean = false, prerelease: Boolean = false) = """
        {"tag_name": "$tag", "draft": $draft, "prerelease": $prerelease, "published_at": "2026-12-04T10:00:00Z",
         "assets": [${assets.joinToString(",") { """{"name": "$it", "size": 1234, "browser_download_url": "https://example.test/$it"}""" }}]}
    """

    @Test
    fun `parses releases newest first and picks the app's APK, not the installer's`() {
        val json = "[" + listOf(
            release("v1.1.0", "capicharge-1.1.0.apk", "capicharge-1.1.0.apk.sha256"),
            release("v1.10.0", "capicharge-installer-1.10.0.apk", "capicharge-1.10.0.apk"),
            release("v1.2.0", "capicharge-1.2.0.apk", prerelease = true),
        ).joinToString(",") + "]"

        val releases = Releases.parse(json)

        assertEquals(listOf("1.10.0", "1.2.0", "1.1.0"), releases.map { it.version })
        assertEquals("https://example.test/capicharge-1.10.0.apk", releases[0].apkUrl)
        assertEquals("2026-12-04", releases[0].date)
        assertEquals(1234L, releases[0].apkSize)
        assertTrue(releases[1].prerelease)
    }

    @Test
    fun `leaves out drafts and releases without the app's APK`() {
        val json = "[" + listOf(
            release("v2.0.0", "capicharge-2.0.0.apk", draft = true),
            release("v1.9.0", "capicharge-installer-1.9.0.apk"),
            release("v1.8.0"),
        ).joinToString(",") + "]"

        assertTrue(Releases.parse(json).isEmpty())
    }

    @Test
    fun `compares versions by number`() {
        assertTrue(Versions.compare("1.10.0", "1.9.0") > 0)
        assertTrue(Versions.compare("v1.0", "1.0.1") < 0)
        assertEquals(0, Versions.compare("1.1.0", "v1.1.0-beta"))
    }

    @Test
    fun `Android Auto shows only installs recorded as Play Store and not started by adb`() {
        val playStore = InstallRecord.PLAY_STORE
        assertTrue(InstallRecord("com.google.android.packageinstaller", playStore).visibleInCar)
        assertFalse(InstallRecord(InstallRecord.ADB_SHELL, playStore).visibleInCar)
        assertFalse(InstallRecord("com.google.android.packageinstaller", "com.android.chrome").visibleInCar)
        assertTrue(InstallRecord(null, playStore).visibleInCar)
    }

    private val releaseApk = ApkInfo("be.capicharge", "1.2.0", setOf(ApkCheck.RELEASE_CERTIFICATE))
    private fun installed(version: String) =
        InstalledApp(TargetApp.RELEASE, version, InstallRecord(InstallRecord.ADB_SHELL, InstallRecord.PLAY_STORE))

    @Test
    fun `accepts a release APK as first install, update and reinstall`() {
        assertNull(ApkCheck.problem(releaseApk, null, null))
        assertNull(ApkCheck.problem(releaseApk, installed("1.1.0"), setOf(ApkCheck.RELEASE_CERTIFICATE)))
        assertNull(ApkCheck.problem(releaseApk, installed("1.2.0"), setOf(ApkCheck.RELEASE_CERTIFICATE)))
    }

    @Test
    fun `refuses other apps, foreign keys, older versions and key changes`() {
        assertNotNull(ApkCheck.problem(releaseApk.copy(packageName = "com.example"), null, null))
        assertNotNull(ApkCheck.problem(releaseApk.copy(certificates = setOf("abc")), null, null))
        assertNotNull(ApkCheck.problem(releaseApk, installed("1.3.0"), setOf(ApkCheck.RELEASE_CERTIFICATE)))
        val dev = ApkInfo("be.capicharge.debug", "1.2.0", setOf("new-debug-key"))
        val devInstalled = InstalledApp(TargetApp.DEV, "1.2.0", InstallRecord(null, null))
        assertNotNull(ApkCheck.problem(dev, devInstalled, setOf("old-debug-key")))
        assertNull(ApkCheck.problem(dev, devInstalled, setOf("new-debug-key")))
    }

    @Test
    fun `button says what installing does and is missing for older versions`() {
        val r = AppRelease("1.2.0", "2026-12-04", "", 0, false)
        assertEquals("Install 1.2.0", installLabel(r, null))
        assertEquals("Update to 1.2.0", installLabel(r, installed("1.1.0")))
        assertEquals("Reinstall 1.2.0", installLabel(r, installed("1.2.0")))
        assertNull(installLabel(r, installed("1.3.0")))
    }
}
