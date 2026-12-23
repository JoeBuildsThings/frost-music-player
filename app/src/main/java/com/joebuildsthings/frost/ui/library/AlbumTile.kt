package com.joebuildsthings.frost.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.data.AlbumItem
import com.joebuildsthings.frost.ui.Art
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted

/** A cover with its name below. The 8 dp around it is both the gap between tiles and the press area. */
@Composable
internal fun AlbumTile(album: AlbumItem, modifier: Modifier = Modifier, detail: String = album.artist, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(8.dp)
    ) {
        Art(album.id, 512, Modifier.fillMaxWidth().aspectRatio(1f), 12.dp, 56.dp, album.name)
        Spacer(Modifier.height(8.dp))
        Text(album.name, color = Ink, style = FrostType.row, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(detail, color = InkMuted, style = FrostType.detail, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
