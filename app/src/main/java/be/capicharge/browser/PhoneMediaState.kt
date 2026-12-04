package be.capicharge.browser

import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import be.capicharge.media.MediaItem
import be.capicharge.media.MediaKind

/**
 * A page's file input asks for a photo or video (X.12). [deliver] gets the chosen file, or null
 * when the user closes the picker; it must be called exactly once, or the page's upload button
 * stops working.
 */
class FilePick(val kinds: Set<MediaKind>, val site: String?, private val deliver: (Uri?) -> Unit) {
    private var done = false

    fun finish(uri: Uri?) {
        if (done) return
        done = true
        deliver(uri)
    }
}

/**
 * The phone's photos and videos on the car screen (X.12): the grid, opened from Home to look at
 * them ([openWatch]) or by a page's upload button to choose one ([openPick]), and the photo or
 * video being shown.
 */
class PhoneMediaState {
    var isOpen by mutableStateOf(false); private set

    /** Non-null while a page waits for a file. */
    var pick by mutableStateOf<FilePick?>(null); private set

    /** The items in the grid, loaded when it opens; null while loading. */
    var items by mutableStateOf<List<MediaItem>?>(null)

    /** The photo or video shown full screen, as an index into [items]; null shows the grid. */
    var viewing by mutableStateOf<Int?>(null)

    /** Changes each time the grid opens, so it loads again (new photos, permission just given). */
    var session by mutableIntStateOf(0); private set

    /** Car drags scroll the grid through this. */
    var grid = LazyGridState(); private set

    /** Full screen in the viewer: fill the screen (edges cropped) instead of fitting the whole picture. */
    var fill by mutableStateOf(false)

    /** The video playing now, so the driving lock can pause it. */
    var player: VideoView? = null

    val kinds: Set<MediaKind> get() = pick?.kinds ?: MediaKind.entries.toSet()

    fun openWatch() {
        pick?.finish(null)
        pick = null
        open()
    }

    fun openPick(request: FilePick) {
        pick?.finish(null)
        pick = request
        open()
    }

    private fun open() {
        items = null
        viewing = null
        grid = LazyGridState()
        session++
        isOpen = true
    }

    /** A tile was tapped: show it, or hand it to the waiting page. */
    fun choose(index: Int) {
        val item = items?.getOrNull(index) ?: return
        val request = pick
        if (request != null) {
            request.finish(item.uri)
            close()
        } else {
            viewing = index
        }
    }

    /** Back: from a photo or video to the grid, from the grid out (the page gets no file). */
    fun back() {
        if (viewing != null) viewing = null else close()
    }

    fun close() {
        pick?.finish(null)
        pick = null
        player?.stopPlayback()
        player = null
        viewing = null
        isOpen = false
    }

    fun pause() {
        player?.pause()
    }
}
