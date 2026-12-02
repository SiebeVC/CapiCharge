package be.capicharge.session

/** A search engine the phone settings offer (P4.6). [template] has `%s` where the query goes. */
data class SearchEngine(val name: String, val template: String)

object SearchEngines {
    val all = listOf(
        SearchEngine("Google", SettingsRepository.DEFAULT_SEARCH_ENGINE),
        SearchEngine("DuckDuckGo", "https://duckduckgo.com/?q=%s"),
        SearchEngine("Bing", "https://www.bing.com/search?q=%s"),
        SearchEngine("Ecosia", "https://www.ecosia.org/search?q=%s"),
    )
}
