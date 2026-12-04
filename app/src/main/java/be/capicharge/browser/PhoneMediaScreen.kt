package be.capicharge.browser

import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import be.capicharge.R
import be.capicharge.media.MediaItem
import be.capicharge.media.MediaKind
import be.capicharge.media.PhoneMediaLibrary
import be.capicharge.media.durationText
import be.capicharge.ui.theme.Capi
import be.capicharge.ui.theme.CapiShape
import be.capicharge.ui.theme.CapiSize
import be.capicharge.ui.theme.CapiType
import kotlinx.coroutines.delay

/** Thumbnails are made at this size in pixels; tiles are about 210 dp. */
private const val THUMBNAIL_PX = 320

/** The video controls skip this far. */
private const val SKIP_MS = 10_000

/**
 * The phone's photos and videos on the car screen (X.12): a grid, newest first, and a full-screen
 * view of one photo or video. Opened from Home's Photos button, or by a page's upload button to
 * choose the file it gets. No design exists for it; it follows the Tab overview's header and cards.
 */
@Composable
fun PhoneMediaScreen(state: PhoneMediaState, library: PhoneMediaLibrary, d: CarDimens) {
    LaunchedEffect(state.session) {
        state.items = if (library.hasAccess() && state.kinds.isNotEmpty()) library.load(state.kinds) else emptyList()
    }
    if (state.viewing != null) Viewer(state, library, d) else Grid(state, library, d)
}

@Composable
private fun Grid(state: PhoneMediaState, library: PhoneMediaLibrary, d: CarDimens) {
    val c = Capi.colors
    val pick = state.pick
    Column(
        modifier = Modifier.fillMaxSize().background(c.bg).padding(
            start = if (d.compact) d.screenPadding else 36.dp,
            end = if (d.compact) d.screenPadding else 36.dp,
            top = if (d.compact) d.screenPadding else 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(d.overviewGap),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(d.overviewHeader),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (d.compact) 12.dp else 20.dp),
        ) {
            RoundButton(R.drawable.ic_back, if (pick != null) "Cancel" else "Close", c.surface, c.text, onClick = state::back)
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        pick == null -> "Photos and videos"
                        pick.kinds == setOf(MediaKind.PHOTO) -> "Choose a photo"
                        pick.kinds == setOf(MediaKind.VIDEO) -> "Choose a video"
                        else -> "Choose a photo or video"
                    },
                    style = CapiType.screenTitle.copy(fontSize = d.overviewTitle),
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (pick?.site != null) {
                    Text("For ${pick.site}", style = CapiType.caption, color = c.textMuted, maxLines = 1)
                }
            }
            // Android Auto's action button floats here.
            Spacer(Modifier.width(d.actionCorner))
        }
        val items = state.items
        when {
            !library.hasAccess() -> Message(
                "CapiCharge can't see your photos and videos yet. On the phone, open CapiCharge → Settings → " +
                    "Photos and videos → Allow photos and videos.",
            )
            state.kinds.isEmpty() -> Message("This site wants a kind of file the car can't offer, such as a PDF. Use the phone for it.")
            items == null -> Message("Loading…")
            items.isEmpty() -> Message("No photos or videos on this phone.")
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(if (d.compact) 150.dp else 210.dp),
                state = state.grid,
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(d.tabCardGap),
                verticalArrangement = Arrangement.spacedBy(d.tabCardGap),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = if (d.compact) d.screenPadding else 32.dp),
            ) {
                itemsIndexed(items, key = { _, item -> "${item.kind}${item.id}" }) { index, item ->
                    Tile(item, library) { state.choose(index) }
                }
            }
        }
    }
}

@Composable
private fun Tile(item: MediaItem, library: PhoneMediaLibrary, onClick: () -> Unit) {
    val c = Capi.colors
    val shape = RoundedCornerShape(CapiShape.card)
    val thumbnail by produceState<ImageBitmap?>(null, item.id) { value = library.thumbnail(item, THUMBNAIL_PX) }
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.border, shape)
            .clickable(onClickLabel = item.name, onClick = onClick),
    ) {
        thumbnail?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        if (item.kind == MediaKind.VIDEO) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(CapiShape.button))
                    .background(c.bg.copy(alpha = 0.8f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(painterResource(R.drawable.ic_play), contentDescription = "Video", tint = c.text, modifier = Modifier.size(16.dp))
                Text(durationText(item.durationMs), style = CapiType.caption, color = c.text)
            }
        }
    }
}

@Composable
private fun Message(text: String) {
    Text(text, style = CapiType.body, color = Capi.colors.textSecondary, modifier = Modifier.padding(top = 8.dp))
}

/** One photo or video over the whole screen, with back, previous and next. */
@Composable
private fun Viewer(state: PhoneMediaState, library: PhoneMediaLibrary, d: CarDimens) {
    val c = Capi.colors
    val items = state.items ?: return
    val index = state.viewing ?: return
    val item = items.getOrNull(index) ?: return
    // Photos and videos are shown on black, like the pages' full-screen video.
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        key(item.kind, item.id) {
            when (item.kind) {
                MediaKind.PHOTO -> PhotoView(item, library)
                MediaKind.VIDEO -> VideoPlayer(item, state, d)
            }
        }
        Row(
            modifier = Modifier.align(Alignment.TopStart).fillMaxWidth().padding(d.screenPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            RoundButton(R.drawable.ic_back, "Back to the photos", c.surface, c.text, onClick = state::back)
            Text(
                item.name,
                style = CapiType.body,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(d.actionCorner))
        }
        if (index > 0) {
            RoundButton(
                R.drawable.ic_back, "Previous", c.surface, c.text,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = d.screenPadding),
            ) { state.viewing = index - 1 }
        }
        if (index < items.lastIndex) {
            RoundButton(
                R.drawable.ic_forward, "Next", c.surface, c.text,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = d.screenPadding),
            ) { state.viewing = index + 1 }
        }
    }
}

@Composable
private fun PhotoView(item: MediaItem, library: PhoneMediaLibrary) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val photo by produceState<ImageBitmap?>(null, item.id) { value = library.photo(item, width, height) }
        photo?.let { Image(it, contentDescription = item.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()) }
    }
}

@Composable
private fun VideoPlayer(item: MediaItem, state: PhoneMediaState, d: CarDimens) {
    val c = Capi.colors
    var view by remember { mutableStateOf<VideoView?>(null) }
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableIntStateOf(0) }
    var duration by remember { mutableIntStateOf(item.durationMs.toInt()) }
    var failed by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AndroidView(factory = { context ->
            VideoView(context).apply {
                setOnPreparedListener { player ->
                    duration = player.duration
                    start()
                }
                setOnErrorListener { _, _, _ ->
                    failed = true
                    true
                }
                setVideoURI(item.uri)
                view = this
                state.player = this
            }
        })
        if (failed) Text("This video can't be played here.", style = CapiType.body, color = Color.White)
    }
    DisposableEffect(Unit) {
        onDispose {
            view?.stopPlayback()
            if (state.player === view) state.player = null
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            view?.let {
                position = it.currentPosition
                playing = it.isPlaying
            }
            delay(300)
        }
    }

    Box(Modifier.fillMaxSize().padding(d.screenPadding), contentAlignment = Alignment.BottomCenter) {
        Row(
            modifier = Modifier.clip(RoundedCornerShape(CapiShape.panel)).background(c.surface.copy(alpha = 0.9f)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PillButton("−10 s") { view?.let { it.seekTo((it.currentPosition - SKIP_MS).coerceAtLeast(0)) } }
            RoundButton(
                if (playing) R.drawable.ic_pause else R.drawable.ic_play,
                if (playing) "Pause" else "Play",
                c.accent,
                c.onAccent,
                size = CapiSize.control,
            ) {
                view?.let { if (it.isPlaying) it.pause() else it.start() }
            }
            PillButton("+10 s") { view?.let { it.seekTo(minOf(it.currentPosition + SKIP_MS, it.duration)) } }
            Text(
                "${durationText(position.toLong())} / ${durationText(duration.toLong())}",
                style = CapiType.body,
                color = c.textSecondary,
                modifier = Modifier.widthIn(min = 140.dp).padding(end = 12.dp),
            )
        }
    }
}

@Composable
private fun RoundButton(
    icon: Int,
    label: String,
    background: Color,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = CapiSize.minTouch,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier.size(size).clip(CircleShape).background(background).clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = label, tint = tint, modifier = Modifier.size(size * 0.42f))
    }
}

@Composable
private fun PillButton(label: String, onClick: () -> Unit) {
    val c = Capi.colors
    val shape = RoundedCornerShape(CapiShape.button)
    Box(
        modifier = Modifier
            .heightIn(min = CapiSize.minTouch)
            .widthIn(min = CapiSize.minTouch)
            .clip(shape)
            .border(1.dp, c.borderStrong, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = CapiType.button, color = c.text)
    }
}
