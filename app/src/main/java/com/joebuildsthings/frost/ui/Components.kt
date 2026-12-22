package com.joebuildsthings.frost.ui

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.InfiniteTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.joebuildsthings.frost.data.ArtCache
import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.ui.theme.Accent
import com.joebuildsthings.frost.ui.theme.AccentTint
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Heart
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted
import com.joebuildsthings.frost.ui.theme.LocalPalette
import com.joebuildsthings.frost.ui.theme.OnAccent
import com.joebuildsthings.frost.ui.theme.tileColor
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** 1:05, or 1:02:09 once a recording passes an hour. */
fun formatDuration(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val hours = total / 3600L
    val minutes = total % 3600L / 60L
    val seconds = total % 60L
    return if (hours > 0L) "%d:%02d:%02d".format(hours, minutes, seconds) else "%d:%02d".format(minutes, seconds)
}

/** "1 song", "252 songs". */
fun countOf(n: Int, one: String, many: String = one + "s"): String = "$n ${if (n == 1) one else many}"

private data class Cover(val bitmap: Bitmap?)

/** Covers are drawn whole. A picture that is not square gets the tint beside it, never a cut. */
@Composable
fun Art(
    albumId: Long,
    requestPx: Int,
    modifier: Modifier,
    corner: Dp = 8.dp,
    iconSize: Dp = 22.dp,
    /** What the cover belongs to. Without a cover, its first letter stands on a tile of its own colour. */
    name: String = ""
) {
    val context = LocalContext.current
    // Null while loading, so the note only shows for songs that really have no cover.
    val cover by produceState(
        ArtCache.peek(albumId, requestPx)?.let(::Cover),
        albumId,
        requestPx
    ) {
        value = Cover(
            ArtCache.peek(albumId, requestPx)
                ?: withContext(Dispatchers.IO) { ArtCache.load(context, albumId, requestPx) }
        )
    }
    val image = remember(cover) { cover?.bitmap?.asImageBitmap() }
    Box(
        modifier
            .clip(RoundedCornerShape(corner))
            .background(AccentTint),
        contentAlignment = Alignment.Center
    ) {
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = if (nearlySquare(image.width, image.height)) ContentScale.Crop else ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else if (cover != null) {
            NameTile(name, iconSize)
        }
    }
}

/** Fills the square a missing cover leaves. Names that start with a number or sign get the note. */
@Composable
internal fun NameTile(name: String, iconSize: Dp) {
    val p = LocalPalette.current
    val letter = remember(name) { name.trim().firstOrNull()?.takeIf { it.isLetter() }?.uppercase() }
    val tile = if (name.isBlank()) {
        Modifier
    } else {
        val color = remember(name, p) { tileColor(name, p) }
        Modifier.background(Brush.linearGradient(listOf(lerp(color, Color.White, if (p.dark) 0.12f else 0.45f), color)))
    }
    Box(Modifier.fillMaxSize().then(tile), contentAlignment = Alignment.Center) {
        if (letter != null) {
            BasicText(
                letter,
                style = FrostType.sheet.copy(color = Ink, fontSize = with(LocalDensity.current) { iconSize.toSp() }, lineHeight = TextUnit.Unspecified),
                modifier = Modifier.clearAndSetSemantics { }
            )
        } else {
            Icon(FrostIcons.MusicNote, contentDescription = null, tint = if (name.isBlank()) Accent else Ink, modifier = Modifier.size(iconSize))
        }
    }
}

/** Off by a few pixels, a cover may fill its square instead of showing a hairline of tint. */
private fun nearlySquare(width: Int, height: Int): Boolean = abs(width - height) <= maxOf(width, height) / 25

/** Stands where a cover would, for rows that have none: folders, genres, playlists. */
@Composable
fun IconBlock(icon: ImageVector, modifier: Modifier = Modifier.size(48.dp)) {
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(AccentTint),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = Accent, modifier = Modifier.size(24.dp))
    }
}

/** A bare icon with a full 48 dp target. [active] tints it; nothing is drawn behind it. */
@Composable
fun IconAction(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Ink,
    enabled: Boolean = true,
    iconSize: Dp = 24.dp
) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier
            .size(48.dp)
            .pressScale(source)
            .clip(CircleShape)
            .clickable(
                interactionSource = source,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (enabled) tint else tint.copy(alpha = 0.38f),
            modifier = Modifier.size(iconSize)
        )
    }
}

/** The one solid accent shape on a screen: play. */
@Composable
fun PlayButton(
    playing: Boolean,
    onClick: () -> Unit,
    size: Dp,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    description: String = if (playing) "Pause" else "Play"
) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier
            .size(size)
            .pressScale(source)
            .clip(CircleShape)
            .background(if (enabled) Accent else AccentTint)
            .clickable(
                interactionSource = source,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Crossfade(targetState = playing, animationSpec = tween(140), label = "play") { on ->
            Icon(
                if (on) FrostIcons.Pause else FrostIcons.Play,
                contentDescription = description,
                tint = if (enabled) OnAccent else InkMuted,
                modifier = Modifier.size(size / 2)
            )
        }
    }
}

@Composable
fun PrimaryButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    TextButtonBase(label, onClick, modifier.background(Accent, ButtonShape), icon, OnAccent)
}

/** The quieter choice beside a [PrimaryButton], or a lone action that should not shout. */
@Composable
fun GhostButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    TextButtonBase(label, onClick, modifier.background(AccentTint, ButtonShape), icon, Ink)
}

private val ButtonShape = RoundedCornerShape(24.dp)

@Composable
private fun TextButtonBase(label: String, onClick: () -> Unit, modifier: Modifier, icon: ImageVector?, color: Color) {
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(ButtonShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, color = color, style = FrostType.button, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** One choice out of a few, always all visible: never scrolls, never cut off at the edge. */
@Composable
fun <T> Segments(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(AccentTint)
            .selectableGroup()
            .padding(4.dp)
    ) {
        options.forEach { (value, label) ->
            val on = value == selected
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (on) Accent else Color.Transparent)
                    .selectable(selected = on, role = Role.RadioButton) { onSelect(value) }
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    color = if (on) OnAccent else Ink,
                    style = FrostType.button,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        color = Ink,
        style = FrostType.section,
        modifier = modifier
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)
            .semantics { heading() }
    )
}

/**
 * A song in a list. Rows sit straight on the background and run edge to edge; the list around
 * them must not add side padding. [selected] is null unless songs are being picked.
 */
@Composable
fun TrackRow(
    track: Track,
    active: Boolean,
    favorite: Boolean,
    onClick: () -> Unit,
    onMore: () -> Unit,
    playing: Boolean = false,
    selected: Boolean? = null,
    onLongClick: (() -> Unit)? = null
) {
    SongLine(track, track.artist, active, favorite, onClick, onMore, playing, selected, onLongClick) {
        Box(Modifier.size(48.dp)) {
            Art(track.albumId, 128, Modifier.fillMaxSize(), name = track.title)
            if (selected == true) {
                PickedMark(Modifier.matchParentSize())
            } else if (active) {
                Box(
                    Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x8C000000)),
                    contentAlignment = Alignment.Center
                ) { EqBars(playing) }
            }
        }
    }
}

/** A song on its own album: the track number stands where the cover would repeat. */
@Composable
internal fun NumberedRow(
    track: Track,
    number: Int,
    detail: String,
    active: Boolean,
    favorite: Boolean,
    onClick: () -> Unit,
    onMore: () -> Unit,
    playing: Boolean,
    selected: Boolean?,
    onLongClick: () -> Unit
) {
    SongLine(track, detail, active, favorite, onClick, onMore, playing, selected, onLongClick) {
        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
            when {
                selected == true -> PickedMark(Modifier.fillMaxSize())
                active -> Bars(playing, Accent)
                number > 0 -> Text("$number", color = InkMuted, style = FrostType.time, maxLines = 1)
            }
        }
    }
}

@Composable
private fun PickedMark(modifier: Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Accent),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Rounded.Check, contentDescription = null, tint = OnAccent, modifier = Modifier.size(26.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SongLine(
    track: Track,
    detail: String,
    active: Boolean,
    favorite: Boolean,
    onClick: () -> Unit,
    onMore: () -> Unit,
    playing: Boolean,
    selected: Boolean?,
    onLongClick: (() -> Unit)?,
    leading: @Composable () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected == true) AccentTint else Color.Transparent)
            .semantics {
                if (active) stateDescription = if (playing) "Playing" else "Paused"
                if (selected != null) this.selected = selected
            }
            .combinedClickable(
                onClickLabel = if (selected == null) "Play" else "Select",
                onLongClickLabel = if (onLongClick != null) "Select songs" else null,
                onLongClick = onLongClick,
                onClick = onClick
            )
            .padding(start = 20.dp, end = 4.dp)
            .heightIn(min = 64.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading()
        RowText(track.title, detail, if (active) Accent else Ink, Modifier.weight(1f))
        if (favorite) {
            Icon(Icons.Rounded.Favorite, contentDescription = "Favorite", tint = Heart, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(formatDuration(track.durationMs), color = InkMuted, style = FrostType.time)
        if (selected == null) {
            IconAction(Icons.Rounded.MoreVert, "More options for ${track.title}", onMore, tint = InkMuted)
        } else {
            Spacer(Modifier.width(16.dp))
        }
    }
}

/** Anything in a list that is not a song. Same measurements as [TrackRow]. */
@Composable
fun ListRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    onMore: (() -> Unit)? = null,
    leading: @Composable () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 20.dp, end = if (onMore == null) 20.dp else 4.dp)
            .heightIn(min = 64.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading()
        RowText(title, subtitle, Ink, Modifier.weight(1f))
        if (onMore != null) IconAction(Icons.Rounded.MoreVert, "More options for $title", onMore, tint = InkMuted)
    }
}

@Composable
private fun RowText(title: String, detail: String, color: Color, modifier: Modifier) {
    Column(modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
        Text(title, color = color, style = FrostType.row, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (detail.isNotEmpty()) {
            Text(detail, color = InkMuted, style = FrostType.detail, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** An empty or blocked screen: says what is missing and offers the way forward. */
@Composable
fun EmptyNote(
    title: String,
    body: String,
    actionLabel: String? = null,
    modifier: Modifier = Modifier,
    icon: ImageVector = FrostIcons.MusicNote,
    onAction: () -> Unit = {}
) {
    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = InkMuted, modifier = Modifier.size(44.dp))
        Spacer(Modifier.height(16.dp))
        Text(title, color = Ink, style = FrostType.sheet, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(body, color = InkMuted, style = FrostType.body, textAlign = TextAlign.Center)
        if (actionLabel != null) {
            Spacer(Modifier.height(20.dp))
            PrimaryButton(actionLabel, onAction)
        }
    }
}

@Composable
fun Modifier.pressScale(source: InteractionSource, pressedScale: Float = 0.93f): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 600f),
        label = "press"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun EqBars(playing: Boolean) = Bars(playing, Color.White)

/** How often the bars move. Glass has to blur again whenever anything behind it changes, so not on every frame. */
private const val BAR_STEP_MS = 110L

/** Moves only while something plays and the bars can be seen, so a still screen stays still. */
@Composable
private fun Bars(playing: Boolean, color: Color) {
    val moving = playing && !LocalCovered.current && !animationsOff()
    var step by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(moving, owner) {
        if (!moving) return@LaunchedEffect
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(BAR_STEP_MS)
                step++
            }
        }
    }
    BarShape(color) { i ->
        when {
            moving -> 0.62f + 0.38f * sin(step * (0.95f + i * 0.31f) + i * 2.1f)
            i == 1 -> 0.6f
            else -> 0.4f
        }
    }
}

@Composable
private fun BarShape(color: Color, height: (Int) -> Float) {
    Canvas(Modifier.size(20.dp)) {
        val w = size.width / 5f
        for (i in 0 until 3) {
            val h = size.height * height(i)
            drawRoundRect(
                color = color,
                topLeft = Offset(w * (i * 2), size.height - h),
                size = Size(w, h),
                cornerRadius = CornerRadius(w / 2f)
            )
        }
    }
}
