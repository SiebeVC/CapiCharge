package be.capicharge.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import java.net.URLEncoder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** User settings (§8.4), stored with DataStore Preferences. */
class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    /** Search URL with `%s` where the encoded query goes. */
    val searchEngine: Flow<String> = dataStore.data.map { it[SEARCH_ENGINE] ?: DEFAULT_SEARCH_ENGINE }

    /** Page opened by the Home button, or `null` for the built-in Home screen. */
    val homePage: Flow<String?> = dataStore.data.map { it[HOME_PAGE] }

    /** Ask sites for their desktop version (X.1), e.g. for Netflix, which won't play in mobile browsers. */
    val desktopSite: Flow<Boolean> = dataStore.data.map { it[DESKTOP_SITE] ?: false }

    /** Block ads and trackers (X.2); on unless turned off on the phone. */
    val adBlocking: Flow<Boolean> = dataStore.data.map { it[AD_BLOCKING] ?: true }

    /** Sites where ads are allowed because blocking broke them (X.2), e.g. `nieuwsblad.be`. */
    val adsAllowedOn: Flow<Set<String>> = dataStore.data.map { it[ADS_ALLOWED_ON].orEmpty() }

    /** Optional driving lock (X.11, ADR-7): cover the car screen while the car moves. Off unless turned on. */
    val drivingLock: Flow<Boolean> = dataStore.data.map { it[DRIVING_LOCK] ?: false }

    /** Pause the pages' audio and video when the driving lock starts (X.11); otherwise sound keeps playing. */
    val pauseWhenLocked: Flow<Boolean> = dataStore.data.map { it[PAUSE_WHEN_LOCKED] ?: false }

    /** How long the car must stand still before the driving lock lifts (X.11), in seconds: 10 s to 2 min, 15 s by default. */
    val unlockAfterSeconds: Flow<Int> = dataStore.data.map { (it[UNLOCK_AFTER] ?: UNLOCK_AFTER_DEFAULT).coerceIn(UNLOCK_AFTER_RANGE) }

    suspend fun setUnlockAfterSeconds(seconds: Int) {
        dataStore.edit { it[UNLOCK_AFTER] = seconds.coerceIn(UNLOCK_AFTER_RANGE) }
    }

    /** Home's Photos button in the car (X.12): the phone's photos and videos. Off by default. */
    val phoneMedia: Flow<Boolean> = dataStore.data.map { it[PHONE_MEDIA] ?: false }

    suspend fun setPhoneMedia(on: Boolean) {
        dataStore.edit { it[PHONE_MEDIA] = on }
    }

    suspend fun setDrivingLock(on: Boolean) {
        dataStore.edit { it[DRIVING_LOCK] = on }
    }

    suspend fun setPauseWhenLocked(on: Boolean) {
        dataStore.edit { it[PAUSE_WHEN_LOCKED] = on }
    }

    suspend fun setSearchEngine(template: String) {
        require("%s" in template) { "Search engine template must contain %s" }
        dataStore.edit { it[SEARCH_ENGINE] = template }
    }

    suspend fun setHomePage(url: String?) {
        dataStore.edit { if (url == null) it.remove(HOME_PAGE) else it[HOME_PAGE] = url }
    }

    suspend fun setAdBlocking(on: Boolean) {
        dataStore.edit { it[AD_BLOCKING] = on }
    }

    suspend fun allowAds(site: String) {
        dataStore.edit { it[ADS_ALLOWED_ON] = it[ADS_ALLOWED_ON].orEmpty() + site }
    }

    suspend fun blockAdsAgain(site: String) {
        dataStore.edit { it[ADS_ALLOWED_ON] = it[ADS_ALLOWED_ON].orEmpty() - site }
    }

    suspend fun setDesktopSite(on: Boolean) {
        dataStore.edit { it[DESKTOP_SITE] = on }
    }

    companion object {
        const val DEFAULT_SEARCH_ENGINE = "https://www.google.com/search?q=%s"

        private val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        private val HOME_PAGE = stringPreferencesKey("home_page")
        private val DESKTOP_SITE = booleanPreferencesKey("desktop_site")
        private val AD_BLOCKING = booleanPreferencesKey("ad_blocking")
        private val ADS_ALLOWED_ON = stringSetPreferencesKey("ads_allowed_on")
        private val DRIVING_LOCK = booleanPreferencesKey("driving_lock")
        private val PAUSE_WHEN_LOCKED = booleanPreferencesKey("pause_when_locked")
        private val UNLOCK_AFTER = intPreferencesKey("unlock_after_s")
        private val PHONE_MEDIA = booleanPreferencesKey("phone_media_button")

        const val UNLOCK_AFTER_DEFAULT = 15
        val UNLOCK_AFTER_RANGE = 10..120

        /** Fills a search engine template with an URL-encoded query. */
        fun searchUrl(template: String, query: String): String =
            template.replace("%s", URLEncoder.encode(query.trim(), Charsets.UTF_8.name()))
    }
}
