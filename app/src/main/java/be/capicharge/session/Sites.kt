package be.capicharge.session

import java.net.URI
import kotlin.math.absoluteValue

/** A pinned site as the UI sees it. */
data class PinnedSite(
    val id: Long,
    val label: String,
    val url: String,
    val faviconPath: String?,
) {
    val host: String get() = Sites.displayHost(url)
    val monogram: Char get() = Sites.monogram(label, url)
    val tileIndex: Int get() = Sites.tileIndex(url)
}

/** URL helpers for pinned sites and site icons. Pure Kotlin, so they're unit tested. */
object Sites {

    /** Lower-case host without `www.`, e.g. `vrt.be`; empty when the URL has none. */
    fun host(url: String): String =
        runCatching { URI(url.trim()).host }.getOrNull().orEmpty().lowercase().removePrefix("www.")

    /** The site behind a host, for icons and monograms: `m.youtube.com` is `youtube.com`. */
    fun siteHost(url: String): String = host(url).let { if (it.startsWith("m.") && it.count { c -> c == '.' } >= 2) it.removePrefix("m.") else it }

    /** Host shown under a pin's name, e.g. `youtube.com`. */
    fun displayHost(url: String): String = host(url).ifEmpty { url }

    /**
     * Whether two URLs are the same page for the pin toggle: scheme, `www.`, letter case of the
     * host and a trailing slash don't matter; path and query do.
     */
    fun samePage(a: String, b: String): Boolean = pageKey(a) == pageKey(b)

    private fun pageKey(url: String): String {
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return url.trim()
        val path = (uri.rawPath ?: "").trimEnd('/')
        val query = uri.rawQuery?.let { "?$it" }.orEmpty()
        return host(url) + path + query
    }

    /** First letter or digit of the label (or host), upper-case; the design's monogram. */
    fun monogram(label: String, url: String): Char =
        (label.firstOrNull { it.isLetterOrDigit() } ?: host(url).firstOrNull { it.isLetterOrDigit() } ?: '?')
            .uppercaseChar()

    /** Which of the 8 pastel tiles a site gets; stable per host. */
    fun tileIndex(url: String, tiles: Int = 8): Int = (host(url).hashCode() % tiles).absoluteValue

    /** Favicon file name for a host. */
    fun faviconFileName(url: String): String = host(url).replace(Regex("[^a-z0-9.-]"), "_") + ".png"
}
