package be.capicharge.installer

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** A CapiCharge release on GitHub with the app's APK. */
data class AppRelease(
    /** Without the `v`, e.g. `1.1.0`. */
    val version: String,
    /** `2026-12-04`, from `published_at`. */
    val date: String,
    val apkUrl: String,
    val apkSize: Long,
    val prerelease: Boolean,
)

/** Version numbers like `1.1.0` or tags like `v1.1.0`. */
object Versions {
    /** The numeric parts; anything after a `-` (e.g. `-beta`) is ignored. */
    fun parse(version: String): List<Int> =
        version.trim().removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }

    /** Negative when [a] is older than [b], 0 when equal, positive when newer. */
    fun compare(a: String, b: String): Int {
        val x = parse(a)
        val y = parse(b)
        for (i in 0 until maxOf(x.size, y.size)) {
            val diff = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }
            if (diff != 0) return diff
        }
        return 0
    }
}

/** The CapiCharge releases on GitHub (public repository, so no token). */
object Releases {
    const val PAGE = "https://github.com/SiebeVC/CapiCharge/releases"
    private const val API = "https://api.github.com/repos/SiebeVC/CapiCharge/releases?per_page=50"

    /** The app's APK in a release; the installer's own APK sits next to it. */
    fun appApkName(version: String) = "capicharge-$version.apk"

    /**
     * Reads GitHub's release list, newest first. Drafts and releases without the app's APK
     * (`capicharge-<version>.apk`) are left out.
     */
    fun parse(json: String): List<AppRelease> {
        val list = JSONArray(json)
        return (0 until list.length()).map(list::getJSONObject).mapNotNull(::toRelease)
            .sortedWith { a, b -> Versions.compare(b.version, a.version) }
    }

    private fun toRelease(release: JSONObject): AppRelease? {
        if (release.optBoolean("draft")) return null
        val version = release.optString("tag_name").removePrefix("v").ifEmpty { return null }
        val assets = release.optJSONArray("assets") ?: return null
        val apk = (0 until assets.length()).map(assets::getJSONObject)
            .firstOrNull { it.optString("name") == appApkName(version) } ?: return null
        return AppRelease(
            version = version,
            date = release.optString("published_at").take(10),
            apkUrl = apk.getString("browser_download_url"),
            apkSize = apk.optLong("size"),
            prerelease = release.optBoolean("prerelease"),
        )
    }

    /** GET the release list. Throws when offline or when GitHub answers with an error. */
    suspend fun fetch(): List<AppRelease> = withContext(Dispatchers.IO) {
        val connection = URL(API).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            // GitHub requires a User-Agent; a generic one, nothing about the user.
            connection.setRequestProperty("User-Agent", "CapiCharge-installer")
            val code = connection.responseCode
            if (code != 200) error("GitHub answered $code")
            parse(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }
}
