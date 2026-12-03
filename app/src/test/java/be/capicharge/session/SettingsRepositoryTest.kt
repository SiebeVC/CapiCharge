package be.capicharge.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * In-memory DataStore, so the repository logic is tested without file I/O. (DataStore's file
 * storage can't overwrite its file on Windows, so file-backed JVM tests fail locally.)
 */
private class InMemoryDataStore : DataStore<Preferences> {
    private val state = MutableStateFlow(emptyPreferences())
    private val mutex = Mutex()
    override val data: Flow<Preferences> = state

    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
        mutex.withLock { transform(state.value).also { state.value = it } }
}

class SettingsRepositoryTest {

    private val repo = SettingsRepository(InMemoryDataStore())

    @Test
    fun defaults() = runBlocking {
        assertEquals(SettingsRepository.DEFAULT_SEARCH_ENGINE, repo.searchEngine.first())
        assertNull(repo.homePage.first())
        assertEquals(false, repo.desktopSite.first())
    }

    @Test
    fun storesAdBlocking() = runBlocking {
        assertEquals(true, repo.adBlocking.first())
        assertEquals(emptySet<String>(), repo.adsAllowedOn.first())
        repo.setAdBlocking(false)
        repo.allowAds("nieuwsblad.be")
        repo.allowAds("vrt.be")
        repo.blockAdsAgain("vrt.be")
        assertEquals(false, repo.adBlocking.first())
        assertEquals(setOf("nieuwsblad.be"), repo.adsAllowedOn.first())
    }

    @Test
    fun storesDesktopSite() = runBlocking {
        repo.setDesktopSite(true)
        assertEquals(true, repo.desktopSite.first())
        repo.setDesktopSite(false)
        assertEquals(false, repo.desktopSite.first())
    }

    @Test
    fun storesSearchEngineAndHomePage() = runBlocking {
        repo.setSearchEngine("https://duckduckgo.com/?q=%s")
        repo.setHomePage("https://example.com")
        assertEquals("https://duckduckgo.com/?q=%s", repo.searchEngine.first())
        assertEquals("https://example.com", repo.homePage.first())

        repo.setHomePage(null)
        assertNull(repo.homePage.first())
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsTemplateWithoutPlaceholder() = runBlocking {
        repo.setSearchEngine("https://example.com/search")
    }

    @Test
    fun searchUrlEncodesQuery() {
        assertEquals(
            "https://www.google.com/search?q=weather+gent+%26+brugge",
            SettingsRepository.searchUrl(SettingsRepository.DEFAULT_SEARCH_ENGINE, "  weather gent & brugge "),
        )
    }
}
