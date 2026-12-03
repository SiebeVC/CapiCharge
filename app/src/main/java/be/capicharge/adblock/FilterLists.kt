package be.capicharge.adblock

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * The filter lists (X.2): EasyList and EasyPrivacy ship in the APK, so blocking works offline
 * from the first start. Once the loaded lists are a week old, newer ones are downloaded from
 * easylist.to into `files/adblock/` and used from then on. A failed download is tried again a day later.
 */
class FilterLists(
    context: Context,
    private val blocker: AdBlocker,
    private val download: (String) -> String? = ::downloadText,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val assets = context.applicationContext.assets
    private val dir = File(context.applicationContext.filesDir, "adblock")

    fun start(scope: CoroutineScope) = scope.launch(Dispatchers.Default) {
        load()
        while (true) {
            runCatching { updateIfOld() }.onFailure { Log.w(TAG, "List update failed", it) }
            delay(DAY_MS)
        }
    }

    /** Parses the downloaded lists if there are any, else the bundled ones. */
    suspend fun load() = withContext(Dispatchers.Default) {
        val started = System.currentTimeMillis()
        val texts = LISTS.map { name -> withContext(Dispatchers.IO) { read(name) } }
        val filters = FilterSet.parse(*texts.toTypedArray())
        blocker.filters = filters
        Log.i(TAG, "Loaded ${filters.networkRuleCount} network and ${filters.cosmeticRuleCount} hiding filters " +
            "in ${System.currentTimeMillis() - started} ms")
    }

    /** Downloads all lists when the loaded ones are a week old; true when new ones were loaded. */
    suspend fun updateIfOld(): Boolean {
        val date = blocker.listsDate.value
        if (date != null && now() - date < UPDATE_AFTER_MS) return false
        val texts = withContext(Dispatchers.IO) { LISTS.associateWith { download("$BASE_URL$it.txt") } }
        if (texts.values.any { it == null || !isValidList(it) }) return false
        withContext(Dispatchers.IO) {
            dir.mkdirs()
            texts.forEach { (name, text) ->
                val tmp = File(dir, "$name.txt.tmp")
                tmp.writeText(text!!)
                if (!tmp.renameTo(File(dir, "$name.txt"))) {
                    File(dir, "$name.txt").delete()
                    tmp.renameTo(File(dir, "$name.txt"))
                }
            }
        }
        load()
        return true
    }

    private fun read(name: String): String {
        val downloaded = File(dir, "$name.txt")
        if (downloaded.isFile) runCatching { return downloaded.readText() }
        return assets.open("adblock/$name.txt").bufferedReader().use { it.readText() }
    }

    companion object {
        private const val TAG = ADBLOCK_TAG
        private val LISTS = listOf("easylist", "easyprivacy")
        private const val BASE_URL = "https://easylist.to/easylist/"
        private const val DAY_MS = 24 * 60 * 60 * 1000L
        private const val UPDATE_AFTER_MS = 7 * DAY_MS

        /** A real list, not an error page or a cut-off download. */
        fun isValidList(text: String) =
            text.startsWith("[Adblock Plus") && "! Title:" in text && text.lineSequence().take(2000).count() >= 2000
    }
}

private fun downloadText(url: String): String? {
    val connection = URL(url).openConnection() as HttpURLConnection
    return try {
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        connection.setRequestProperty("User-Agent", "CapiCharge")
        if (connection.responseCode != 200) null else connection.inputStream.bufferedReader().use { it.readText() }
    } finally {
        connection.disconnect()
    }
}
