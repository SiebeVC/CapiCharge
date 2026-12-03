package be.capicharge.adblock

/** Host names as ad blocking sees them (X.2). */
object Domains {
    /** Second-level labels that sit under a country code, as in `bbc.co.uk` or `abc.net.au`. */
    private val COUNTRY_SECOND_LEVEL = setOf("co", "com", "net", "org", "gov", "ac", "edu", "or", "ne", "go", "gv", "ltd", "plc")

    /**
     * The site a host belongs to: its registrable domain, e.g. `nieuwsblad.be` for
     * `m.nieuwsblad.be`. A heuristic without the public-suffix list: two labels, or three under a
     * country code with a second level such as `co.uk`. IP addresses stay as they are.
     */
    fun siteOf(host: String): String {
        val h = host.lowercase().trimEnd('.')
        if (h.isEmpty() || ':' in h || h.all { it.isDigit() || it == '.' }) return h
        val labels = h.split('.')
        if (labels.size <= 2) return h
        val tld = labels[labels.size - 1]
        val second = labels[labels.size - 2]
        val keep = if (tld.length == 2 && second in COUNTRY_SECOND_LEVEL) 3 else 2
        return labels.takeLast(keep).joinToString(".")
    }

    /** The host of a URL, lower case, or "" when it has none. */
    fun hostOf(url: String): String {
        val scheme = url.indexOf("://")
        if (scheme < 0) return ""
        var start = scheme + 3
        val end = hostEnd(url, start)
        val at = url.lastIndexOf('@', end - 1)
        if (at >= start) start = at + 1
        return url.substring(start, end).lowercase()
    }

    /** The site of a URL's host, or null for URLs without one. */
    fun siteOfUrl(url: String): String? = hostOf(url).takeIf { it.isNotEmpty() }?.let(::siteOf)

    internal fun hostEnd(url: String, start: Int): Int {
        var i = start
        while (i < url.length) {
            when (url[i]) {
                '/', '?', '#', ':' -> return i
            }
            i++
        }
        return i
    }

    /** True when [host] is [domain] or one of its subdomains. */
    fun isOnDomain(host: String, domain: String): Boolean =
        host == domain || (host.length > domain.length && host.endsWith(domain) && host[host.length - domain.length - 1] == '.')

    /** `a.b.example.com` → `a.b.example.com`, `b.example.com`, `example.com`, `com`. */
    fun suffixes(host: String): Sequence<String> =
        generateSequence(host) { h -> h.indexOf('.').takeIf { it >= 0 }?.let { h.substring(it + 1) } }
}
