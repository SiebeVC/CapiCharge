package be.capicharge.browser

import android.widget.VideoView
import android.media.MediaPlayer
import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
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

/** The viewer's controls hide after this long without a touch, while a video plays or a photo shows. */
private const val HIDE_AFTER_MS = 3_000L

/** The speed button cycles through these. */
private val SPEEDS = listOf(1f, 1.25f, 1.5f, 2f, 0.5f)

/** Video players draw their controls over the picture on a dark scrim; no design token covers that. */
private val Scrim = Color.Black
private val OnVideo = Color.White

/** Whether the viewer's controls show, and when they were last touched (for hiding them). */
private class ControlsState {
    var shown by mutableStateOf(true)
    var touchedAt by mutableLongStateOf(SystemClock.uptimeMillis())

    /** Any touch on a control: show them and start the hide countdown again. */
    fun poke() {
        shown = true
        touchedAt = SystemClock.uptimeMillis()
    }

    /** A tap on the picture itself. */
    fun toggle() {
        if (shown) shown = false else poke()
    }
}

/**
 * One photo or video over the whole screen, like a phone's player: the controls lie over the
 * picture and hide after [HIDE_AFTER_MS] while it plays; a tap on the picture shows or hides them.
 * The full-screen button fills the screen (cropping the edges) or fits the whole picture.
 */
@Composable
private fun Viewer(state: PhoneMediaState, library: PhoneMediaLibrary, d: CarDimens) {
    val items = state.items ?: return
    val index = state.viewing ?: return
    val item = items.getOrNull(index) ?: return
    val controls = remember { ControlsState() }
    // Photos "play" too: their controls hide the same way. A paused video keeps them.
    var playing by remember(item.id) { mutableStateOf(item.kind == MediaKind.PHOTO) }
    LaunchedEffect(controls.shown, controls.touchedAt, playing) {
        if (controls.shown && playing) {
            delay(HIDE_AFTER_MS)
            controls.shown = false
        }
    }
    Box(Modifier.fillMaxSize().background(Scrim).clipToBounds()) {
        key(item.kind, item.id) {
            when (item.kind) {
                MediaKind.PHOTO -> {
                    PhotoView(item, library, state.fill)
                    TapLayer(controls)
                    Fade(controls.shown, Modifier.align(Alignment.BottomEnd).padding(d.screenPadding)) {
                        FillButton(state, controls)
                    }
                }
                MediaKind.VIDEO -> VideoPlayer(item, state, controls, d, onPlaying = { playing = it })
            }
        }
        Fade(controls.shown, Modifier.align(Alignment.TopStart).fillMaxWidth()) {
            TopBar(item, index, items.size, d, onBack = state::back)
        }
        if (index > 0) {
            Fade(controls.shown, Modifier.align(Alignment.CenterStart).padding(start = d.screenPadding)) {
                OverlayButton(R.drawable.ic_back, "Previous") { state.viewing = index - 1 }
            }
        }
        if (index < items.lastIndex) {
            Fade(controls.shown, Modifier.align(Alignment.CenterEnd).padding(end = d.screenPadding)) {
                OverlayButton(R.drawable.ic_forward, "Next") { state.viewing = index + 1 }
            }
        }
    }
}

/** Catches taps on the picture to show or hide the controls. */
@Composable
private fun TapLayer(controls: ControlsState) {
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { controls.toggle() } })
}

@Composable
private fun Fade(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    AnimatedVisibility(visible, modifier = modifier, enter = fadeIn(), exit = fadeOut()) { content() }
}

@Composable
private fun TopBar(item: MediaItem, index: Int, count: Int, d: CarDimens, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Scrim.copy(alpha = 0.7f), Color.Transparent)))
            .padding(d.screenPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        OverlayButton(R.drawable.ic_back, "Back to the photos", onClick = onBack)
        Text(
            item.name,
            style = CapiType.button,
            color = OnVideo,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text("${index + 1} of $count", style = CapiType.caption, color = OnVideo.copy(alpha = 0.8f))
        // Android Auto's action button floats here.
        Spacer(Modifier.width(d.actionCorner))
    }
}

@Composable
private fun PhotoView(item: MediaItem, library: PhoneMediaLibrary, fill: Boolean) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val photo by produceState<ImageBitmap?>(null, item.id) { value = library.photo(item, width, height) }
        photo?.let {
            Image(
                it,
                contentDescription = item.name,
                contentScale = if (fill) ContentScale.Crop else ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun VideoPlayer(
    item: MediaItem,
    state: PhoneMediaState,
    controls: ControlsState,
    d: CarDimens,
    onPlaying: (Boolean) -> Unit,
) {
    val c = Capi.colors
    var view by remember { mutableStateOf<VideoView?>(null) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var videoSize by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var playing by remember { mutableStateOf(false) }
    var ended by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var position by remember { mutableIntStateOf(0) }
    var duration by remember { mutableIntStateOf(item.durationMs.toInt()) }
    var seeking by remember { mutableStateOf<Float?>(null) }
    var muted by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1f) }

    fun applySpeed() {
        // Setting a speed starts a paused MediaPlayer, so only while it plays.
        runCatching { player?.let { it.playbackParams = it.playbackParams.setSpeed(speed) } }
    }
    fun play() {
        val v = view ?: return
        ended = false
        v.start()
        applySpeed()
    }

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        // Fit: the whole picture with black bars. Fill: no bars, the edges cropped.
        val size = videoSize?.let { (w, h) ->
            val scale = if (state.fill) {
                maxOf(constraints.maxWidth.toFloat() / w, constraints.maxHeight.toFloat() / h)
            } else {
                minOf(constraints.maxWidth.toFloat() / w, constraints.maxHeight.toFloat() / h)
            }
            with(density) { (w * scale).toDp() to (h * scale).toDp() }
        }
        AndroidView(
            factory = { context ->
                VideoView(context).apply {
                    setOnPreparedListener { mp ->
                        player = mp
                        duration = mp.duration
                        if (mp.videoWidth > 0 && mp.videoHeight > 0) videoSize = mp.videoWidth to mp.videoHeight
                        mp.setOnVideoSizeChangedListener { _, w, h -> if (w > 0 && h > 0) videoSize = w to h }
                        if (muted) mp.setVolume(0f, 0f)
                        play()
                    }
                    setOnCompletionListener {
                        ended = true
                        controls.poke()
                    }
                    setOnErrorListener { _, _, _ ->
                        failed = true
                        true
                    }
                    setVideoURI(item.uri)
                    view = this
                    state.player = this
                }
            },
            modifier = if (size != null) Modifier.requiredSize(size.first, size.second) else Modifier.fillMaxSize(),
        )
        if (player == null && !failed) CircularProgressIndicator(color = OnVideo)
        if (failed) Text("This video can't be played here.", style = CapiType.body, color = OnVideo)
    }
    TapLayer(controls)
    DisposableEffect(Unit) {
        onDispose {
            view?.stopPlayback()
            if (state.player === view) state.player = null
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            view?.let {
                if (seeking == null) position = it.currentPosition
                if (playing != it.isPlaying) {
                    playing = it.isPlaying
                    onPlaying(playing)
                    // Paused (by the driving lock, say): show the controls.
                    if (!playing) controls.poke()
                }
            }
            delay(250)
        }
    }

    Box(Modifier.fillMaxSize()) {
        // Middle: back 10 s, play / pause / again, forward 10 s.
        Fade(controls.shown, Modifier.align(Alignment.Center)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(40.dp)) {
                SeekButton(R.drawable.ic_seek_back, "Back 10 seconds") {
                    controls.poke()
                    view?.let { it.seekTo((it.currentPosition - SKIP_MS).coerceAtLeast(0)) }
                }
                val (icon, label) = when {
                    ended -> R.drawable.ic_replay to "Play again"
                    playing -> R.drawable.ic_pause to "Pause"
                    else -> R.drawable.ic_play to "Play"
                }
                Box(
                    modifier = Modifier
                        .size(CapiSize.control + 24.dp)
                        .clip(CircleShape)
                        .background(c.accent)
                        .clickable(onClickLabel = label) {
                            controls.poke()
                            if (playing) view?.pause() else play()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(icon), contentDescription = label, tint = c.onAccent, modifier = Modifier.size(40.dp))
                }
                SeekButton(R.drawable.ic_seek_forward, "Forward 10 seconds") {
                    controls.poke()
                    view?.let { it.seekTo(minOf(it.currentPosition + SKIP_MS, it.duration)) }
                }
            }
        }
        // Bottom: the seek bar, the time, sound, speed and full screen.
        Fade(controls.shown, Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Scrim.copy(alpha = 0.75f))))
                    .padding(start = d.screenPadding, end = d.screenPadding, bottom = d.screenPadding / 2, top = 24.dp),
            ) {
                Slider(
                    value = (seeking ?: position.toFloat()).coerceIn(0f, duration.coerceAtLeast(1).toFloat()),
                    onValueChange = {
                        controls.poke()
                        seeking = it
                    },
                    onValueChangeFinished = {
                        seeking?.let { view?.seekTo(it.toInt()) }
                        seeking?.let { position = it.toInt() }
                        seeking = null
                        ended = false
                    },
                    valueRange = 0f..duration.coerceAtLeast(1).toFloat(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = CapiSize.minTouch),
                    colors = SliderDefaults.colors(
                        thumbColor = c.accent,
                        activeTrackColor = c.accent,
                        inactiveTrackColor = OnVideo.copy(alpha = 0.3f),
                    ),
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "${durationText((seeking?.toLong() ?: position.toLong()))} / ${durationText(duration.toLong())}",
                        style = CapiType.button,
                        color = OnVideo,
                        modifier = Modifier.weight(1f),
                    )
                    OverlayButton(
                        if (muted) R.drawable.ic_volume_off else R.drawable.ic_volume,
                        if (muted) "Sound on" else "Sound off",
                    ) {
                        controls.poke()
                        muted = !muted
                        val volume = if (muted) 0f else 1f
                        player?.setVolume(volume, volume)
                    }
                    OverlayPill(if (speed == speed.toInt().toFloat()) "${speed.toInt()}×" else "$speed×", "Playback speed") {
                        controls.poke()
                        speed = SPEEDS[(SPEEDS.indexOf(speed) + 1) % SPEEDS.size]
                        if (playing) applySpeed()
                    }
                    FillButton(state, controls)
                }
            }
        }
    }
}

/** Full screen: fill the screen (cropping the edges) or fit the whole picture. Kept for the next photo or video. */
@Composable
private fun FillButton(state: PhoneMediaState, controls: ControlsState) {
    OverlayButton(
        if (state.fill) R.drawable.ic_fullscreen_exit else R.drawable.ic_fullscreen,
        if (state.fill) "Show the whole picture" else "Full screen",
    ) {
        controls.poke()
        state.fill = !state.fill
    }
}

/** A round button over the picture: a light icon on a dark, see-through circle. */
@Composable
private fun OverlayButton(icon: Int, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .size(CapiSize.minTouch)
            .clip(CircleShape)
            .background(Scrim.copy(alpha = 0.45f))
            .clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = label, tint = OnVideo, modifier = Modifier.size(30.dp))
    }
}

/** Back or forward 10 seconds: the circular arrow with "10" inside. */
@Composable
private fun SeekButton(icon: Int, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(CapiSize.control)
            .clip(CircleShape)
            .background(Scrim.copy(alpha = 0.45f))
            .clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = label, tint = OnVideo, modifier = Modifier.size(52.dp))
        Text("10", style = CapiType.caption.copy(fontWeight = FontWeight(700)), color = OnVideo)
    }
}

@Composable
private fun OverlayPill(text: String, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .heightIn(min = CapiSize.minTouch)
            .widthIn(min = CapiSize.minTouch + 16.dp)
            .clip(RoundedCornerShape(CapiShape.button))
            .background(Scrim.copy(alpha = 0.45f))
            .clickable(onClickLabel = label, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = CapiType.button, color = OnVideo)
    }
}

/** The grid's round Back button, in the theme's colours. */
@Composable
private fun RoundButton(icon: Int, label: String, background: Color, tint: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(CapiSize.minTouch).clip(CircleShape).background(background).clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = label, tint = tint, modifier = Modifier.size(CapiSize.minTouch * 0.42f))
    }
}
