package be.capicharge.update

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

class VersionsTest {
    @Test
    fun comparesNumerically() {
        assertTrue(Versions.isNewer("0.10.0", "0.9.3"))
        assertTrue(Versions.isNewer("v1.0.0", "0.9.9"))
        assertTrue(Versions.isNewer("0.1.1", "0.1"))
        assertFalse(Versions.isNewer("0.1.0", "0.1.0"))
        assertFalse(Versions.isNewer("0.1.0", "0.2.0"))
        assertFalse(Versions.isNewer("1.0.0-beta", "1.0.0"))
    }
}

/** Robolectric for `org.json`, which the plain JVM only has as stubs. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UpdateCheckerTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val store by lazy { PreferenceDataStoreFactory.create(scope = scope) { folder.newFile("update.preferences_pb") } }
    private var clock = 1_000_000L
    private var calls = 0
    private var latest: Release? = Release("0.2.0", "https://example.org/0.2.0", null)

    private fun checker(installed: String = "0.1.0") =
        UpdateChecker(store, installed, fetchLatest = { calls++; latest }, now = { clock })

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun newerReleaseIsAvailable() = runBlocking {
        val checker = checker()
        assertEquals(UpdateState.Unknown, checker.state.first())
        checker.check()
        assertEquals(UpdateState.Available(latest!!), checker.state.first())
    }

    @Test
    fun sameVersionIsUpToDate() = runBlocking {
        val checker = checker(installed = "0.2.0")
        checker.check()
        assertEquals(UpdateState.UpToDate, checker.state.first())
    }

    @Test
    fun noReleaseYetIsUpToDate() = runBlocking {
        latest = null
        val checker = checker()
        checker.check()
        assertEquals(UpdateState.UpToDate, checker.state.first())
    }

    @Test
    fun checksAtMostOnceADay() = runBlocking {
        val checker = checker()
        checker.check()
        clock += UpdateChecker.CHECK_INTERVAL_MS - 1
        checker.check()
        assertEquals(1, calls)
        clock += 1
        checker.check()
        assertEquals(2, calls)
        checker.check(force = true)
        assertEquals(3, calls)
    }

    @Test
    fun offlineIsRetriedNextTime() = runBlocking {
        val checker = UpdateChecker(store, "0.1.0", fetchLatest = { calls++; error("offline") }, now = { clock })
        checker.check()
        checker.check()
        assertEquals(2, calls)
        assertEquals(UpdateState.Unknown, checker.state.first())
    }

    @Test
    fun parsesGitHubResponse() {
        val release = UpdateChecker.parseRelease(
            """
            {"tag_name": "v0.3.1", "html_url": "https://github.com/SiebeVC/CapiCharge/releases/tag/v0.3.1",
             "assets": [
               {"browser_download_url": "https://github.com/x/capicharge-0.3.1.apk.sha256"},
               {"browser_download_url": "https://github.com/x/capicharge-installer-0.3.1.apk"},
               {"browser_download_url": "https://github.com/x/capicharge-0.3.1.apk"}
             ]}
            """.trimIndent(),
        )
        assertEquals("0.3.1", release.version)
        assertEquals("https://github.com/SiebeVC/CapiCharge/releases/tag/v0.3.1", release.pageUrl)
        assertEquals("https://github.com/x/capicharge-0.3.1.apk", release.apkUrl)
    }
}
