package com.joebuildsthings.frost.ui.settings

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.ui.Art
import com.joebuildsthings.frost.ui.EqBars
import com.joebuildsthings.frost.ui.IconAction
import com.joebuildsthings.frost.ui.SectionTitle
import com.joebuildsthings.frost.ui.formatDuration
import com.joebuildsthings.frost.ui.theme.Accent
import com.joebuildsthings.frost.ui.theme.AccentTint
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Heart
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted
import com.joebuildsthings.frost.ui.theme.OnAccent

@Composable
internal fun RowScope.SearchField(
    query: String,
    focus: FocusRequester,
    onChange: (String) -> Unit,
    onDone: () -> Unit
) {
    Row(
        Modifier
            .weight(1f)
            .padding(start = 4.dp, end = 20.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(AccentTint)
            .heightIn(min = 48.dp)
            .padding(start = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicTextField(
            value = query,
            onValueChange = onChange,
            singleLine = true,
            textStyle = FrostType.row.copy(color = Ink),
            cursorBrush = SolidColor(Accent),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Search
            ),
            keyboardActions = KeyboardActions(onSearch = { onDone() }),
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text("Search your music", color = InkMuted, style = FrostType.row, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    field()
                }
            },
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 12.dp)
                .focusRequester(focus)
                .semantics { contentDescription = "Search your music" }
        )
        if (query.isNotEmpty()) {
            IconAction(Icons.Rounded.Close, "Clear search", {
                onChange("")
                focus.requestFocus()
            }, tint = InkMuted)
        } else {
            Spacer(Modifier.width(18.dp))
        }
    }
}

/** A group's name, with a way to see the rest when only the first few are listed. */
@Composable
internal fun GroupTitle(text: String, count: Int, limit: Int, open: Boolean, onToggle: () -> Unit) {
    Row(verticalAlignment = Alignment.Bottom) {
        SectionTitle(text, Modifier.weight(1f))
        if (count > limit) {
            Box(
                Modifier
                    .padding(end = 8.dp)
                    // Sits level with the title, whose own padding is smaller below than a 48 dp target.
                    .offset(y = 4.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(role = Role.Button, onClick = onToggle)
                    .semantics { contentDescription = if (open) "Show fewer ${text.lowercase()}" else "Show all $count ${text.lowercase()}" }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(if (open) "Show fewer" else "Show all $count", color = Accent, style = FrostType.button, maxLines = 1)
            }
        }
    }
}

/** [text] with the matched parts in bold and full ink, so the emphasis never rests on colour alone. */
@Composable
private fun emphasised(text: String, words: List<String>, ink: Color): AnnotatedString = remember(text, words, ink) {
    buildAnnotatedString {
        append(text)
        matchRanges(text, words).forEach {
            addStyle(SpanStyle(color = ink, fontWeight = FontWeight.Bold), it.first, it.last + 1)
        }
    }
}

@Composable
private fun RowScope.HitText(title: String, detail: String, words: List<String>, color: Color) {
    Column(Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 8.dp)) {
        // Normal, one step lighter than other lists, so the bold parts stand out.
        Text(
            emphasised(title, words, color),
            color = color,
            style = FrostType.row,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (detail.isNotEmpty()) {
            Text(
                emphasised(detail, words, Ink),
                color = InkMuted,
                style = FrostType.detail,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** An artist, album, playlist or genre. Rests while songs are picked, so a slip cannot drop them. */
@Composable
internal fun HitRow(
    title: String,
    detail: String,
    words: List<String>,
    enabled: Boolean,
    onClick: () -> Unit,
    leading: @Composable () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(start = 20.dp, end = 20.dp)
            .heightIn(min = 64.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading()
        HitText(title, detail, words, Ink)
    }
}

/** The line under a song: its artist, or its album too when that is why the song is here. */
private fun detailFor(track: Track, words: List<String>): String {
    val named = words.all { it in fold(track.title) || it in fold(track.artist) }
    return if (named) track.artist else "${track.album} by ${track.artist}"
}

/** Matches TrackRow in the other lists, which cannot show part of a title in bold. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SongHitRow(
    track: Track,
    words: List<String>,
    active: Boolean,
    playing: Boolean,
    favorite: Boolean,
    selected: Boolean?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMore: () -> Unit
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
                onLongClickLabel = "Select songs",
                onLongClick = onLongClick,
                onClick = onClick
            )
            .padding(start = 20.dp, end = 4.dp)
            .heightIn(min = 64.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(48.dp)) {
            Art(track.albumId, 128, Modifier.fillMaxSize(), name = track.title)
            if (active || selected == true) {
                Box(
                    Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected == true) Accent else Color(0x8C000000)),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected == true) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = OnAccent, modifier = Modifier.size(26.dp))
                    } else {
                        EqBars(playing)
                    }
                }
            }
        }
        HitText(track.title, remember(track, words) { detailFor(track, words) }, words, if (active) Accent else Ink)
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
