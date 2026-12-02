package be.capicharge.browser

import be.capicharge.session.SettingsRepository

/** Decides whether typed text is an address or a search (P4.2). */
object AddressInput {

    private val webScheme = Regex("^(https?://|about:)", RegexOption.IGNORE_CASE)
    private val localhost = Regex("^localhost(:\\d+)?([/?#].*)?$", RegexOption.IGNORE_CASE)
    private val ipv4 = Regex("^\\d{1,3}(\\.\\d{1,3}){3}(:\\d+)?([/?#].*)?$")
    private val hostWithTld = Regex("^([a-z0-9-]+\\.)+[a-z]{2,}(:\\d+)?$", RegexOption.IGNORE_CASE)

    /**
     * The URL to open for [input]: an address is opened directly (with `https://` added),
     * anything else goes to the search engine [searchTemplate]. Returns null for blank input.
     */
    fun resolve(input: String, searchTemplate: String): String? {
        val text = input.trim()
        if (text.isEmpty()) return null
        return if (looksLikeAddress(text)) Urls.normalize(text) else SettingsRepository.searchUrl(searchTemplate, text)
    }

    fun looksLikeAddress(text: String): Boolean {
        if (text.any { it.isWhitespace() }) return false
        if (webScheme.containsMatchIn(text)) return true
        if (localhost.matches(text) || ipv4.matches(text)) return true
        val host = text.substringBefore('/').substringBefore('?').substringBefore('#')
        return hostWithTld.matches(host)
    }
}
