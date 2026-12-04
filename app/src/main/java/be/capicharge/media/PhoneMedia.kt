package be.capicharge.media

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A photo or a video. */
enum class MediaKind { PHOTO, VIDEO }

/** One photo or video in the phone's media library (X.12). */
data class MediaItem(
    val id: Long,
    val uri: Uri,
    val kind: MediaKind,
    val mimeType: String,
    val name: String,
    /** Seconds since 1970, for the newest-first order. */
    val added: Long,
    /** Videos only. */
    val durationMs: Long = 0,
)

/**
 * Which kinds a page's file input takes (X.12), from its `accept` list: MIME types such as
 * `video/mp4` or any image type, and extensions such as `.jpg`. Nothing or a wildcard means both. An empty result: the page wants other files
 * (a PDF, say), which the car's picker can't offer.
 */
fun kindsFor(acceptTypes: List<String>): Set<MediaKind> {
    val types = acceptTypes.flatMap { it.split(',') }.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
    if (types.isEmpty()) return MediaKind.entries.toSet()
    val kinds = mutableSetOf<MediaKind>()
    for (type in types) {
        when {
            type == "*/*" || type == "*" -> return MediaKind.entries.toSet()
            type.startsWith("image/") -> kinds += MediaKind.PHOTO
            type.startsWith("video/") -> kinds += MediaKind.VIDEO
            type.removePrefix(".") in PHOTO_EXTENSIONS -> kinds += MediaKind.PHOTO
            type.removePrefix(".") in VIDEO_EXTENSIONS -> kinds += MediaKind.VIDEO
        }
    }
    return kinds
}

/** "0:42", "12:05", "1:02:09": a video's length on its tile. */
fun durationText(ms: Long): String {
    val total = ms / 1000
    val h = total / 3600
    val m = total % 3600 / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

private val PHOTO_EXTENSIONS = setOf("jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "bmp", "avif")
private val VIDEO_EXTENSIONS = setOf("mp4", "m4v", "mov", "webm", "3gp", "mkv")

/** The permissions that give access to the phone's photos and videos, per Android version. */
val MEDIA_PERMISSIONS: Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
    )
    Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

/** Any access at all: all photos and videos, or (Android 14+) the ones the user picked. */
fun hasMediaAccess(context: Context) =
    MEDIA_PERMISSIONS.any { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

/**
 * The phone's photos and videos through Android's media library (X.12), newest first, with
 * cached thumbnails. Reads only; never changes or deletes anything.
 */
class PhoneMediaLibrary(context: Context) {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val thumbnails = LruCache<Long, ImageBitmap>(THUMBNAIL_CACHE)

    fun hasAccess() = hasMediaAccess(appContext)

    /** The newest [LIMIT] photos and/or videos. */
    suspend fun load(kinds: Set<MediaKind>): List<MediaItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<MediaItem>()
        if (MediaKind.PHOTO in kinds) items += query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, MediaKind.PHOTO)
        if (MediaKind.VIDEO in kinds) items += query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, MediaKind.VIDEO)
        items.sortedByDescending { it.added }.take(LIMIT)
    }

    private fun query(collection: Uri, kind: MediaKind): List<MediaItem> {
        val projection = buildList {
            add(MediaStore.MediaColumns._ID)
            add(MediaStore.MediaColumns.MIME_TYPE)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.DATE_ADDED)
            if (kind == MediaKind.VIDEO) add(MediaStore.Video.VideoColumns.DURATION)
        }.toTypedArray()
        val sort = "${MediaStore.MediaColumns.DATE_ADDED} DESC"
        return runCatching {
            resolver.query(collection, projection, null, null, sort)?.use { cursor ->
                val list = mutableListOf<MediaItem>()
                while (cursor.moveToNext() && list.size < LIMIT) {
                    val id = cursor.getLong(0)
                    list += MediaItem(
                        id = id,
                        uri = ContentUris.withAppendedId(collection, id),
                        kind = kind,
                        mimeType = cursor.getString(1).orEmpty(),
                        name = cursor.getString(2).orEmpty(),
                        added = cursor.getLong(3),
                        durationMs = if (kind == MediaKind.VIDEO) cursor.getLong(4) else 0,
                    )
                }
                list
            }
        }.getOrNull().orEmpty()
    }

    /** A square-ish thumbnail of about [px] pixels, or null when the phone can't make one. */
    suspend fun thumbnail(item: MediaItem, px: Int): ImageBitmap? {
        thumbnails.get(item.id)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val bitmap = if (Build.VERSION.SDK_INT >= 29) {
                    resolver.loadThumbnail(item.uri, Size(px, px), null)
                } else if (item.kind == MediaKind.VIDEO) {
                    @Suppress("DEPRECATION")
                    MediaStore.Video.Thumbnails.getThumbnail(resolver, item.id, MediaStore.Video.Thumbnails.MINI_KIND, null)
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Thumbnails.getThumbnail(resolver, item.id, MediaStore.Images.Thumbnails.MINI_KIND, null)
                }
                bitmap?.asImageBitmap()
            }.getOrNull()?.also { thumbnails.put(item.id, it) }
        }
    }

    /** A photo scaled down to fit [maxWidth] × [maxHeight], or null when it can't be read. */
    suspend fun photo(item: MediaItem, maxWidth: Int, maxHeight: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        runCatching {
            if (Build.VERSION.SDK_INT >= 28) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, item.uri)) { decoder, info, _ ->
                    val scale = minOf(1f, maxWidth.toFloat() / info.size.width, maxHeight.toFloat() / info.size.height)
                    decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1), (info.size.height * scale).toInt().coerceAtLeast(1))
                }
            } else {
                decodeSampled(item.uri, maxWidth, maxHeight)
            }?.asImageBitmap()
        }.getOrNull()
    }

    private fun decodeSampled(uri: Uri, maxWidth: Int, maxHeight: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxWidth || bounds.outHeight / (sample * 2) >= maxHeight) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }

    companion object {
        /** The grid shows at most this many: the newest, which is what a car needs. */
        const val LIMIT = 2000
        private const val THUMBNAIL_CACHE = 120
    }
}
