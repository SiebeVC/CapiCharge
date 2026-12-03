package be.capicharge.adblock

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** A request as the filters see it: lower-case URL, where the host is, and the page it's for. */
internal class FilterRequest(val url: String, pageHost: String, val type: ResourceType?) {
    val lowerUrl = url.lowercase()
    val hostStart: Int
    val hostEnd: Int
    val host: String
    val pageHost: String
    val thirdParty: Boolean

    init {
        val scheme = lowerUrl.indexOf("://")
        var start = if (scheme < 0) 0 else scheme + 3
        val end = Domains.hostEnd(lowerUrl, start)
        val at = lowerUrl.lastIndexOf('@', end - 1)
        if (at >= start) start = at + 1
        hostStart = start
        hostEnd = end
        host = lowerUrl.substring(start, end)
        this.pageHost = pageHost.ifEmpty { host }
        thirdParty = Domains.siteOf(host) != Domains.siteOf(this.pageHost)
    }
}

/**
 * One network filter from an Adblock Plus list, such as `||doubleclick.net^$third-party`.
 * [pattern] has its anchors (`||`, `|`) taken off; `*` matches anything and `^` a separator.
 */
internal class NetworkRule(
    val pattern: String,
    private val regex: Regex?,
    private val hostAnchor: Boolean,
    private val startAnchor: Boolean,
    private val endAnchor: Boolean,
    private val matchCase: Boolean,
    /** Bit mask of [ResourceType] ordinals; 0 means every type. */
    private val types: Int,
    /** 1: only third-party requests, -1: only first-party, 0: both. */
    private val thirdParty: Int,
    private val include: Array<String>?,
    private val exclude: Array<String>?,
) {
    /** The token the rule is indexed under: a word every matching URL must contain ("" if none). */
    val token: String = if (regex != null) "" else bestToken()

    fun matches(r: FilterRequest): Boolean {
        if (types != 0 && !typeMatches(r.type)) return false
        if (thirdParty == 1 && !r.thirdParty) return false
        if (thirdParty == -1 && r.thirdParty) return false
        if (include != null && include.none { Domains.isOnDomain(r.pageHost, it) }) return false
        if (exclude != null && exclude.any { Domains.isOnDomain(r.pageHost, it) }) return false
        return patternMatches(r)
    }

    private fun typeMatches(type: ResourceType?): Boolean =
        if (type != null) types and (1 shl type.ordinal) != 0 else types and UNKNOWN_TYPES != 0

    private fun patternMatches(r: FilterRequest): Boolean {
        regex?.let { return it.containsMatchIn(r.url) }
        val url = if (matchCase) r.url else r.lowerUrl
        return when {
            hostAnchor -> {
                var s = r.hostStart
                while (s < r.hostEnd) {
                    if (s == r.hostStart || url[s - 1] == '.') {
                        if (glob(url, s, 0)) return true
                    }
                    s++
                }
                false
            }
            startAnchor -> glob(url, 0, 0)
            pattern.isEmpty() -> true
            else -> {
                val first = pattern[0]
                if (first == '^' || first == '*') return (0..url.length).any { glob(url, it, 0) }
                var s = url.indexOf(first)
                while (s >= 0) {
                    if (glob(url, s, 0)) return true
                    s = url.indexOf(first, s + 1)
                }
                false
            }
        }
    }

    /** Matches [pattern] from index [p] against [url] from index [u]. */
    private fun glob(url: String, u0: Int, p0: Int): Boolean {
        var u = u0
        var p = p0
        while (p < pattern.length) {
            when (val c = pattern[p]) {
                '*' -> {
                    while (p < pattern.length && pattern[p] == '*') p++
                    if (p == pattern.length) return true
                    val next = pattern[p]
                    var k = u
                    while (k <= url.length) {
                        if ((next == '^' || (k < url.length && url[k] == next)) && glob(url, k, p)) return true
                        k++
                    }
                    return false
                }
                '^' -> {
                    if (u == url.length) {
                        p++
                        continue
                    }
                    if (!isSeparator(url[u])) return false
                    u++
                    p++
                }
                else -> {
                    if (u >= url.length || url[u] != c) return false
                    u++
                    p++
                }
            }
        }
        return !endAnchor || u == url.length
    }

    private fun bestToken(): String {
        var best = ""
        var bestScore = 0
        var i = 0
        val p = pattern.lowercase()
        while (i < p.length) {
            if (!isTokenChar(p[i])) {
                i++
                continue
            }
            var j = i
            while (j < p.length && isTokenChar(p[j])) j++
            val startsWord = if (i == 0) hostAnchor || startAnchor else p[i - 1] != '*'
            val endsWord = if (j == p.length) endAnchor else p[j] != '*'
            if (startsWord && endsWord) {
                val word = p.substring(i, j)
                val score = if (word in COMMON_TOKENS) 1 else word.length + 1
                if (score > bestScore) {
                    best = word
                    bestScore = score
                }
            }
            i = j
        }
        return best
    }

    companion object {
        /** A request whose type is unknown may be any of these. */
        private val UNKNOWN_TYPES = (1 shl ResourceType.SCRIPT.ordinal) or (1 shl ResourceType.XHR.ordinal)
        private val COMMON_TOKENS = setOf("http", "https", "www", "com", "net", "org", "js", "html", "php", "cdn")
    }
}

internal fun isTokenChar(c: Char) = c in 'a'..'z' || c in '0'..'9' || c == '%'

/** Adblock Plus's separator `^`: anything but a letter, digit, `_`, `-`, `.` or `%`. */
private fun isSeparator(c: Char) =
    !(c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c == '_' || c == '-' || c == '.' || c == '%')

/** An element-hiding filter (`example.com##.ad`), with the sites it's for and not for. */
internal class CosmeticRule(val selector: String, val include: List<String>, val exclude: List<String>)

/** Network rules indexed by token, so a request is only tested against rules it can match. */
internal class RuleIndex {
    private val byToken = HashMap<String, MutableList<NetworkRule>>()
    var size = 0; private set

    fun add(rule: NetworkRule) {
        byToken.getOrPut(rule.token) { ArrayList(1) }.add(rule)
        size++
    }

    fun find(r: FilterRequest): NetworkRule? {
        if (byToken.isEmpty()) return null
        byToken[""]?.firstOrNull { it.matches(r) }?.let { return it }
        val url = r.lowerUrl
        val seen = HashSet<String>()
        var i = 0
        while (i < url.length) {
            if (!isTokenChar(url[i])) {
                i++
                continue
            }
            var j = i
            while (j < url.length && isTokenChar(url[j])) j++
            val word = url.substring(i, j)
            if (seen.add(word)) byToken[word]?.firstOrNull { it.matches(r) }?.let { return it }
            i = j
        }
        return null
    }
}

/**
 * EasyList and EasyPrivacy, parsed (X.2). Network filters block requests before they load;
 * element-hiding filters become CSS that hides the boxes ads leave behind. Unsupported syntax
 * (scriptlets, extended CSS, `$redirect`, `$csp`, popup filters…) is skipped. Thread-safe once built.
 */
class FilterSet private constructor(
    private val blocking: RuleIndex,
    private val important: RuleIndex,
    private val exceptions: RuleIndex,
    private val pageExceptions: RuleIndex,
    private val elemHideExceptions: RuleIndex,
    private val genericHideExceptions: RuleIndex,
    private val genericSelectors: Set<String>,
    private val genericWithExclusions: List<CosmeticRule>,
    private val siteSelectors: Map<String, List<CosmeticRule>>,
    private val siteUnhide: Map<String, Set<String>>,
    /** The oldest "Last modified" of the lists, in ms since 1970, or null if none said. */
    val lastModified: Long?,
) {
    val networkRuleCount get() = blocking.size + important.size + exceptions.size
    val cosmeticRuleCount get() = genericSelectors.size + genericWithExclusions.size + siteSelectors.values.sumOf { it.size }

    /** True when a filter blocks [url], loaded by a page on [pageHost]. */
    fun shouldBlock(url: String, pageHost: String, type: ResourceType?): Boolean {
        val r = FilterRequest(url, pageHost, type)
        if (important.find(r) != null) return true
        if (blocking.find(r) == null) return false
        return exceptions.find(r) == null
    }

    /** The filter that blocks [url], or null: for debugging why something is blocked. */
    fun blockingFilter(url: String, pageHost: String, type: ResourceType?): String? {
        val r = FilterRequest(url, pageHost, type)
        important.find(r)?.let { return it.pattern }
        val rule = blocking.find(r) ?: return null
        return if (exceptions.find(r) == null) rule.pattern else null
    }

    /** True when the lists leave the whole page alone (`@@||site^$document`). */
    fun pageAllowed(pageHost: String): Boolean = pageExceptions.find(pageRequest(pageHost)) != null

    private val genericCss: String by lazy { css(genericSelectors) }

    /** The CSS that hides ad boxes on a page or frame from [host]; "" when there's nothing to hide. */
    fun cosmeticCss(host: String): String {
        val page = pageRequest(host)
        if (elemHideExceptions.find(page) != null) return ""
        val unhide = HashSet<String>()
        val selectors = LinkedHashSet<String>()
        for (suffix in Domains.suffixes(host)) {
            siteUnhide[suffix]?.let(unhide::addAll)
            siteSelectors[suffix]?.forEach { rule ->
                if (rule.exclude.none { Domains.isOnDomain(host, it) }) selectors += rule.selector
            }
        }
        for (rule in genericWithExclusions) {
            if (rule.exclude.none { Domains.isOnDomain(host, it) }) selectors += rule.selector
        }
        selectors.removeAll(unhide)
        val generic = when {
            genericHideExceptions.find(page) != null -> ""
            unhide.any { it in genericSelectors } -> css(genericSelectors - unhide)
            else -> genericCss
        }
        return generic + css(selectors - genericSelectors)
    }

    private fun pageRequest(host: String) = FilterRequest("https://$host/", host, null)

    class Builder {
        private val blocking = RuleIndex()
        private val important = RuleIndex()
        private val exceptions = RuleIndex()
        private val pageExceptions = RuleIndex()
        private val elemHideExceptions = RuleIndex()
        private val genericHideExceptions = RuleIndex()
        private val generic = LinkedHashSet<String>()
        private val genericUnhide = HashSet<String>()
        private val genericWithExclusions = ArrayList<CosmeticRule>()
        private val siteSelectors = HashMap<String, MutableList<CosmeticRule>>()
        private val siteUnhide = HashMap<String, MutableSet<String>>()
        private var lastModified: Long? = null

        /** Adds one list in Adblock Plus syntax. */
        fun add(list: String): Builder {
            list.lineSequence().forEach { raw ->
                val line = raw.trim()
                when {
                    line.isEmpty() -> Unit
                    line.startsWith("!") -> modified(line)?.let { t -> lastModified = minOf(lastModified ?: t, t) }
                    line.startsWith("[") -> Unit
                    else -> COSMETIC.matchEntire(line)?.let { addCosmetic(it) } ?: addNetwork(line)
                }
            }
            return this
        }

        fun build() = FilterSet(
            blocking, important, exceptions, pageExceptions, elemHideExceptions, genericHideExceptions,
            generic - genericUnhide, genericWithExclusions, siteSelectors, siteUnhide, lastModified,
        )

        private fun addCosmetic(m: MatchResult) {
            val (domainList, at, kind, selector) = m.destructured
            if (kind.isNotEmpty() || !supportedSelector(selector)) return
            val include = ArrayList<String>()
            val exclude = ArrayList<String>()
            var entities = false
            for (d in domainList.split(',')) {
                if (d.isEmpty()) continue
                if ('*' in d) {
                    entities = true
                    continue
                }
                if (d.startsWith('~')) exclude += d.substring(1).lowercase() else include += d.lowercase()
            }
            // Only "example.*" entries: we can't tell which sites those are.
            if (include.isEmpty() && entities) return
            if (at.isNotEmpty()) {
                if (include.isEmpty()) genericUnhide += selector
                else include.forEach { siteUnhide.getOrPut(it) { HashSet() } += selector }
                return
            }
            when {
                include.isNotEmpty() -> {
                    val rule = CosmeticRule(selector, include, exclude)
                    include.forEach { siteSelectors.getOrPut(it) { ArrayList(1) } += rule }
                }
                exclude.isNotEmpty() -> genericWithExclusions += CosmeticRule(selector, emptyList(), exclude)
                else -> generic += selector
            }
        }

        private fun addNetwork(line: String) {
            var s = line
            val exception = s.startsWith("@@")
            if (exception) s = s.substring(2)
            val isRegex = s.length > 2 && s.startsWith('/') && s.endsWith('/')
            var options = ""
            if (!isRegex) {
                val dollar = s.lastIndexOf('$')
                if (dollar >= 0) {
                    options = s.substring(dollar + 1)
                    s = s.substring(0, dollar)
                }
            }
            var types = 0
            var notTypes = 0
            var thirdParty = 0
            var matchCase = false
            var isImportant = false
            var document = false
            var elemHide = false
            var genericHide = false
            var include: Array<String>? = null
            var exclude: Array<String>? = null
            if (options.isNotEmpty()) for (option in options.split(',')) {
                val negated = option.startsWith('~')
                val name = option.removePrefix("~").substringBefore('=').lowercase()
                val type = TYPE_OPTIONS[name]
                when {
                    type != null -> if (negated) notTypes = notTypes or type else types = types or type
                    name == "third-party" || name == "3p" -> thirdParty = if (negated) -1 else 1
                    name == "first-party" || name == "1p" -> thirdParty = if (negated) 1 else -1
                    name == "domain" || name == "from" -> {
                        val domains = option.substringAfter('=').lowercase().split('|').filter { it.isNotEmpty() && '*' !in it }
                        include = domains.filter { !it.startsWith('~') }.toTypedArray().takeIf { it.isNotEmpty() }
                        exclude = domains.filter { it.startsWith('~') }.map { it.substring(1) }.toTypedArray().takeIf { it.isNotEmpty() }
                        if (include == null && domains.none { it.startsWith('~') }) return
                    }
                    name == "match-case" -> matchCase = true
                    name == "important" -> isImportant = true
                    name == "document" || name == "doc" -> if (!negated) document = true
                    name == "elemhide" || name == "ehide" -> elemHide = true
                    name == "generichide" || name == "ghide" -> genericHide = true
                    name == "all" -> Unit
                    else -> return // popup, csp, redirect, removeparam… aren't supported: skip the filter.
                }
            }
            if ((document || elemHide || genericHide) && !exception) return
            if (notTypes != 0) {
                types = (if (types == 0) ALL_TYPES else types) and notTypes.inv()
                if (types == 0) return // excludes every type
            }

            val rule = networkRule(s, isRegex, matchCase, types, thirdParty, include, exclude) ?: return
            when {
                exception && document -> pageExceptions.add(rule)
                exception && elemHide -> elemHideExceptions.add(rule)
                exception && genericHide -> genericHideExceptions.add(rule)
                document || elemHide || genericHide -> Unit
                exception -> exceptions.add(rule)
                isImportant -> important.add(rule)
                else -> blocking.add(rule)
            }
        }

        private fun networkRule(
            source: String, isRegex: Boolean, matchCase: Boolean, types: Int, thirdParty: Int,
            include: Array<String>?, exclude: Array<String>?,
        ): NetworkRule? {
            if (isRegex) {
                val regex = runCatching {
                    Regex(source.substring(1, source.length - 1), if (matchCase) emptySet() else setOf(RegexOption.IGNORE_CASE))
                }.getOrNull() ?: return null
                return NetworkRule(source, regex, false, false, false, matchCase, types, thirdParty, include, exclude)
            }
            var p = source
            val hostAnchor = p.startsWith("||")
            if (hostAnchor) p = p.substring(2)
            val startAnchor = !hostAnchor && p.startsWith('|')
            if (startAnchor) p = p.substring(1)
            var endAnchor = p.endsWith('|')
            if (endAnchor) p = p.dropLast(1)
            if (p.endsWith('*')) {
                p = p.trimEnd('*')
                endAnchor = false
            }
            var start = startAnchor
            if (!hostAnchor && p.startsWith('*')) {
                p = p.trimStart('*')
                start = false
            }
            if (!matchCase) p = p.lowercase()
            // A filter without a pattern and without options would block everything.
            if (p.isEmpty() && types == 0 && thirdParty == 0 && include == null && exclude == null) return null
            return NetworkRule(p, null, hostAnchor, start, endAnchor, matchCase, types, thirdParty, include, exclude)
        }

        private fun modified(comment: String): Long? {
            val value = comment.substringAfter("Last modified:", "").trim().takeIf { it.isNotEmpty() } ?: return null
            return runCatching {
                SimpleDateFormat("dd MMM yyyy HH:mm 'UTC'", Locale.US)
                    .apply { timeZone = TimeZone.getTimeZone("UTC") }.parse(value)?.time
            }.getOrNull()
        }
    }

    companion object {
        fun parse(vararg lists: String): FilterSet = Builder().apply { lists.forEach { add(it) } }.build()

        /** `domains##selector`, `#@#` (exception) and the extended kinds `#?#`, `#$#`, `#%#`. */
        private val COSMETIC = Regex("""^([A-Za-z0-9~.,*\-]*)#(@?)([?$%]?)#(.+)$""")

        /** Extended-CSS and other selectors a browser's CSS engine doesn't understand. */
        private val UNSUPPORTED_SELECTOR = listOf(
            ":-abp-", ":has-text(", ":contains(", ":xpath(", ":matches-css", ":upward(", ":remove(", ":style(",
            ":min-text-length(", ":watch-attr(", ":matches-path(", ":others(", ":matches-attr(", ":if(",
            ":if-not(", ":nth-ancestor(", ":matches-media(", ":matches-prop(", ":remove-attr(", ":remove-class(",
        )

        internal fun supportedSelector(selector: String) =
            !selector.startsWith("+js(") && !selector.startsWith('^') && '{' !in selector &&
                UNSUPPORTED_SELECTOR.none { it in selector }

        private fun bit(type: ResourceType) = 1 shl type.ordinal
        private val ALL_TYPES = ResourceType.entries.fold(0) { acc, t -> acc or bit(t) }
        private val TYPE_OPTIONS = mapOf(
            "script" to bit(ResourceType.SCRIPT),
            "image" to bit(ResourceType.IMAGE),
            "stylesheet" to bit(ResourceType.STYLESHEET), "css" to bit(ResourceType.STYLESHEET),
            "font" to bit(ResourceType.FONT),
            "media" to bit(ResourceType.MEDIA),
            "subdocument" to bit(ResourceType.SUBDOCUMENT), "frame" to bit(ResourceType.SUBDOCUMENT),
            "xmlhttprequest" to bit(ResourceType.XHR), "xhr" to bit(ResourceType.XHR),
            "other" to bit(ResourceType.OTHER), "ping" to bit(ResourceType.PING),
            "websocket" to bit(ResourceType.WEBSOCKET), "object" to bit(ResourceType.OBJECT),
        )

        /**
         * Hiding CSS in small groups: one selector a browser doesn't know drops its whole group,
         * so a group holds 20 at most.
         */
        internal fun css(selectors: Collection<String>): String {
            if (selectors.isEmpty()) return ""
            val out = StringBuilder()
            selectors.chunked(20).forEach { group ->
                group.joinTo(out, ",")
                out.append("{display:none!important}\n")
            }
            return out.toString()
        }
    }
}
