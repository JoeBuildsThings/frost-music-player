package com.joebuildsthings.frost.ui.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.data.SortMode
import com.joebuildsthings.frost.ui.FrostSheet
import com.joebuildsthings.frost.ui.theme.Accent
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Ink

internal val SortChoices = listOf(
    SortMode.TITLE to "Title",
    SortMode.RECENTLY_ADDED to "Recently added",
    SortMode.ARTIST to "Artist"
)
private val ShowChoices = listOf(0 to "All songs", 1 to "Played", 2 to "Favorites")

@Composable
internal fun SortSheet(vm: FrostViewModel, onDismiss: () -> Unit) {
    FrostSheet(onDismiss) { close ->
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Choices("Sort by", SortChoices, vm.sortMode) { close { vm.updateSort(it) } }
            Choices("Show", ShowChoices, vm.songFilter) { close { vm.updateFilter(it) } }
        }
    }
}

@Composable
private fun Choices(title: String, options: List<Pair<Int, String>>, selected: Int, onPick: (Int) -> Unit) {
    Text(
        title,
        color = Ink,
        style = FrostType.sheet,
        modifier = Modifier
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp)
            .semantics { heading() }
    )
    Column(Modifier.selectableGroup()) {
        options.forEach { (value, label) ->
            val on = value == selected
            Row(
                Modifier
                    .fillMaxWidth()
                    .selectable(selected = on, role = Role.RadioButton) { onPick(value) }
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, color = if (on) Accent else Ink, style = FrostType.row, modifier = Modifier.weight(1f))
                if (on) Icon(Icons.Rounded.Check, contentDescription = null, tint = Accent, modifier = Modifier.size(24.dp))
            }
        }
    }
}
