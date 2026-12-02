package be.capicharge.browser

/** Address handling for typed and stored URLs (§8.7). */
object Urls {

    /** Page shown by Home until the Home screen arrives (P3.5) or the user sets a home page. */
    const val DEFAULT_HOME = "https://www.google.com"

    private val scheme = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")

    /** Adds `https://` to a bare address such as `example.com/page`; anything with a scheme is kept. */
    fun normalize(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return trimmed
        // "localhost:8080" looks like a scheme but is host:port.
        val hasScheme = scheme.containsMatchIn(trimmed) && !Regex("^[^/]+:\\d+").containsMatchIn(trimmed)
        return if (hasScheme) trimmed else "https://$trimmed"
    }

    /** True when the page is loaded over plain `http://`, so the UI shows "Not secure". */
    fun isInsecure(url: String?): Boolean = url?.startsWith("http://", ignoreCase = true) == true
}
