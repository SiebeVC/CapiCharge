package be.capicharge.session

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Site icons in `filesDir/favicons/<host>.png` (P3.4). Icons come from pages the car shows
 * (`WebChromeClient.onReceivedIcon`) or, for a new pin, from the site's `/favicon.ico`.
 */
class FaviconStore(filesDir: File) {
    private val dir = File(filesDir, "favicons")

    /** Saves an icon for the URL's host and returns its path. */
    suspend fun save(url: String, icon: Bitmap): String? = withContext(Dispatchers.IO) {
        if (Sites.host(url).isEmpty()) return@withContext null
        dir.mkdirs()
        val file = File(dir, Sites.faviconFileName(url))
        runCatching {
            file.outputStream().use { icon.compress(Bitmap.CompressFormat.PNG, 100, it) }
            file.path
        }.getOrNull()
    }

    /** Downloads `https://<host>/favicon.ico` unless the host already has an icon. */
    suspend fun fetch(url: String): String? = withContext(Dispatchers.IO) {
        val host = runCatching { URL(url).host }.getOrNull() ?: return@withContext null
        val existing = File(dir, Sites.faviconFileName(url))
        if (existing.exists()) return@withContext existing.path
        runCatching {
            val connection = URL("https://$host/favicon.ico").openConnection() as HttpURLConnection
            connection.connectTimeout = 5_000
            connection.readTimeout = 5_000
            try {
                if (connection.responseCode != 200) return@runCatching null
                val bytes = connection.inputStream.use { it.readNBytesCompat(MAX_BYTES) }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } finally {
                connection.disconnect()
            }
        }.getOrNull()?.let { save(url, it) }
    }

    private fun java.io.InputStream.readNBytesCompat(max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (out.size() < max) {
            val n = read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }

    private companion object {
        const val MAX_BYTES = 256 * 1024
    }
}
