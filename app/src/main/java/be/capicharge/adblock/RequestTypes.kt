package be.capicharge.adblock

/**
 * What a request loads, for filter options such as `$script` or `$image`. [PING], [WEBSOCKET] and
 * [OBJECT] can't be recognised in WebView, so filters for only those never apply.
 */
enum class ResourceType { SCRIPT, IMAGE, STYLESHEET, FONT, MEDIA, SUBDOCUMENT, XHR, OTHER, PING, WEBSOCKET, OBJECT }

/**
 * WebView doesn't say what a request is for, so the type is guessed from the `Sec-Fetch-Dest` and
 * `Accept` headers and the file extension. Null when it can't be told: then a filter that only
 * applies to some types applies if it covers scripts or XHR (what such requests usually are).
 */
object RequestTypes {
    fun of(url: String, headers: Map<String, String>): ResourceType? {
        when (header(headers, "Sec-Fetch-Dest")) {
            "script", "worker", "sharedworker", "serviceworker" -> return ResourceType.SCRIPT
            "image" -> return ResourceType.IMAGE
            "style" -> return ResourceType.STYLESHEET
            "font" -> return ResourceType.FONT
            "audio", "video", "track" -> return ResourceType.MEDIA
            "iframe", "frame" -> return ResourceType.SUBDOCUMENT
            "empty" -> return ResourceType.XHR
        }
        val accept = header(headers, "Accept").orEmpty()
        when {
            accept.startsWith("image/") -> return ResourceType.IMAGE
            accept.startsWith("text/css") -> return ResourceType.STYLESHEET
            accept.startsWith("text/html") -> return ResourceType.SUBDOCUMENT
        }
        return when (extension(url)) {
            "js", "mjs" -> ResourceType.SCRIPT
            "css" -> ResourceType.STYLESHEET
            "png", "jpg", "jpeg", "gif", "webp", "avif", "svg", "ico", "bmp" -> ResourceType.IMAGE
            "woff", "woff2", "ttf", "otf", "eot" -> ResourceType.FONT
            "mp4", "webm", "m3u8", "mpd", "mp3", "aac", "m4a", "m4s", "ogg", "vtt" -> ResourceType.MEDIA
            "htm", "html" -> ResourceType.SUBDOCUMENT
            else -> null
        }
    }

    private fun header(headers: Map<String, String>, name: String): String? =
        headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value?.trim()?.lowercase()

    /** The extension of the URL's last path segment, lower case, or "". */
    internal fun extension(url: String): String {
        val start = url.indexOf("://").let { if (it < 0) 0 else Domains.hostEnd(url, it + 3) }
        var end = url.length
        for (i in start until url.length) if (url[i] == '?' || url[i] == '#') { end = i; break }
        val slash = url.lastIndexOf('/', end - 1)
        val dot = url.lastIndexOf('.', end - 1)
        return if (dot > slash && dot >= start) url.substring(dot + 1, end).lowercase() else ""
    }
}
