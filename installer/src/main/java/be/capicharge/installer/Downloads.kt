package be.capicharge.installer

import android.content.ContentResolver
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

/** Puts APKs in the cache folder that the FileProvider shares with Android's installer. */
class Downloads(cacheDir: File) {
    private val folder = File(cacheDir, "apks")

    /**
     * Downloads [release]'s APK; [progress] gets 0..1. GitHub redirects the download to its file
     * host, which `HttpURLConnection` follows (both https).
     */
    suspend fun download(release: AppRelease, progress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val target = fresh(Releases.appApkName(release.version))
        val connection = URL(release.apkUrl).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("User-Agent", "CapiCharge-installer")
            val code = connection.responseCode
            if (code != 200) error("GitHub answered $code")
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: release.apkSize
            copy(connection.inputStream, target, total, progress)
            if (release.apkSize > 0 && target.length() != release.apkSize) error("The download is incomplete")
            target
        } finally {
            connection.disconnect()
        }
    }

    /** Copies an APK the user picked (a `content://` URI) into the shared folder. */
    suspend fun copy(resolver: ContentResolver, uri: Uri): File = withContext(Dispatchers.IO) {
        val target = fresh("picked.apk")
        val input = resolver.openInputStream(uri) ?: error("Can't read the file")
        copy(input, target, 0) {}
        target
    }

    /** An empty file in the shared folder; old APKs are removed first, they're only needed once. */
    private fun fresh(name: String): File {
        folder.mkdirs()
        folder.listFiles()?.forEach { it.delete() }
        return File(folder, name)
    }

    private suspend fun copy(input: InputStream, target: File, total: Long, progress: (Float) -> Unit) {
        input.use { source ->
            target.outputStream().use { sink ->
                val buffer = ByteArray(64 * 1024)
                var done = 0L
                while (true) {
                    coroutineContext.ensureActive()
                    val read = source.read(buffer)
                    if (read < 0) break
                    sink.write(buffer, 0, read)
                    done += read
                    if (total > 0) progress((done.toFloat() / total).coerceAtMost(1f))
                }
            }
        }
    }
}
