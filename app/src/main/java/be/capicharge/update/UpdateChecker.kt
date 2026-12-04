package be.capicharge.update

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** The newest release on GitHub. */
data class Release(val version: String, val pageUrl: String, val apkUrl: String?)

/** What the phone screen shows about updates. */
sealed interface UpdateState {
    /** No check has finished yet. */
    data object Unknown : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: Release) : UpdateState
}

/** Version numbers like `0.1.0` or tag names like `v0.1.0`. */
object Versions {
    /** The numeric parts of a version; anything after a `-` (e.g. `-beta`) is ignored. */
    fun parse(version: String): List<Int> =
        version.trim().removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }

    /** True when [latest] is a higher version than [installed]. */
    fun isNewer(latest: String, installed: String): Boolean {
        val a = parse(latest)
        val b = parse(installed)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}

/**
 * Update check (P6.5, §7.3): asks GitHub for the latest release at most once a day, while the
 * phone screen is open. Nothing is downloaded or installed here: the phone screen sends the user
 * to CapiCharge Installer (P6.9). The last answer is kept, so the screen shows it without a new request.
 */
class UpdateChecker(
    private val dataStore: DataStore<Preferences>,
    private val installedVersion: String,
    private val fetchLatest: suspend () -> Release? = ::fetchLatestRelease,
    private val now: () -> Long = System::currentTimeMillis,
) {
    val state: Flow<UpdateState> = dataStore.data.map { prefs ->
        val version = prefs[LATEST_VERSION]
        when {
            prefs[LAST_CHECK] == null -> UpdateState.Unknown
            version != null && Versions.isNewer(version, installedVersion) ->
                UpdateState.Available(Release(version, prefs[LATEST_PAGE].orEmpty(), prefs[LATEST_APK]))
            else -> UpdateState.UpToDate
        }
    }

    /** Checks GitHub unless that happened less than a day ago; [force] checks anyway ("Check now"). */
    suspend fun check(force: Boolean = false) {
        val last = dataStore.data.first()[LAST_CHECK]
        if (!force && last != null && now() - last < CHECK_INTERVAL_MS) return
        // A failed request (offline) is tried again next time; null means there's no release yet.
        val release = runCatching { fetchLatest() }.getOrElse { return }
        dataStore.edit { prefs ->
            prefs[LAST_CHECK] = now()
            if (release == null) {
                prefs.remove(LATEST_VERSION)
            } else {
                prefs[LATEST_VERSION] = release.version
                prefs[LATEST_PAGE] = release.pageUrl
                if (release.apkUrl == null) prefs.remove(LATEST_APK) else prefs[LATEST_APK] = release.apkUrl
            }
        }
    }

    companion object {
        const val CHECK_INTERVAL_MS = 24 * 60 * 60 * 1000L
        const val RELEASES_PAGE = "https://github.com/SiebeVC/CapiCharge/releases"
        private const val LATEST_RELEASE_API = "https://api.github.com/repos/SiebeVC/CapiCharge/releases/latest"

        private val LAST_CHECK = longPreferencesKey("update_last_check")
        private val LATEST_VERSION = stringPreferencesKey("update_latest_version")
        private val LATEST_PAGE = stringPreferencesKey("update_latest_page")
        private val LATEST_APK = stringPreferencesKey("update_latest_apk")

        /**
         * Reads a GitHub "latest release" response; [Release.apkUrl] is the app's own APK,
         * `capicharge-<version>.apk`, not CapiCharge Installer's next to it (P6.9).
         */
        fun parseRelease(json: String): Release {
            val release = JSONObject(json)
            val version = release.getString("tag_name").removePrefix("v")
            val assets = release.optJSONArray("assets")
            val apk = (0 until (assets?.length() ?: 0))
                .map { assets!!.getJSONObject(it).optString("browser_download_url") }
                .firstOrNull { it.substringAfterLast('/') == "capicharge-$version.apk" }
            return Release(
                version = version,
                pageUrl = release.optString("html_url", RELEASES_PAGE),
                apkUrl = apk,
            )
        }

        /** GET the latest release; `null` when there's none yet (404). Throws when offline. */
        private suspend fun fetchLatestRelease(): Release? = withContext(Dispatchers.IO) {
            val connection = URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 10_000
                connection.readTimeout = 10_000
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                // GitHub requires a User-Agent; a generic one, nothing about the user.
                connection.setRequestProperty("User-Agent", "CapiCharge-update-check")
                when (connection.responseCode) {
                    200 -> parseRelease(connection.inputStream.bufferedReader().use { it.readText() })
                    404 -> null
                    else -> error("GitHub answered ${connection.responseCode}")
                }
            } finally {
                connection.disconnect()
            }
        }
    }
}
