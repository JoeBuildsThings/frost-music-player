package com.joebuildsthings.frost.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.ui.DialogTitle
import com.joebuildsthings.frost.ui.FrostSheet
import com.joebuildsthings.frost.ui.theme.Accent
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted
import com.joebuildsthings.frost.ui.theme.OnAccent

@Composable
private fun RowScope.SettingText(label: String, detail: String) {
    Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
        Text(label, color = Ink, style = FrostType.row, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (detail.isNotEmpty()) Text(detail, color = InkMuted, style = FrostType.detail)
    }
}

/** A setting that opens something or does something. [detail] is its value now, or what it does. */
@Composable
internal fun SettingRow(
    label: String,
    detail: String,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                else Modifier.semantics(mergeDescendants = true) { }
            )
            .heightIn(min = 60.dp)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingText(label, detail)
        if (icon != null) {
            Spacer(Modifier.width(16.dp))
            Icon(icon, contentDescription = null, tint = InkMuted, modifier = Modifier.size(24.dp))
        }
    }
}

/** The whole row toggles, so the target is large and screen readers hear one switch. */
@Composable
internal fun SwitchRow(
    label: String,
    detail: String,
    checked: Boolean,
    onState: String = "On",
    offState: String = "Off",
    startPad: Dp = 20.dp,
    onChange: (Boolean) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .semantics { stateDescription = if (checked) onState else offState }
            .heightIn(min = 60.dp)
            .padding(start = startPad, end = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingText(label, detail)
        Spacer(Modifier.width(16.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            // The off thumb and outline are ink, because a pale thumb on a pale track disappears.
            colors = SwitchDefaults.colors(
                checkedThumbColor = OnAccent,
                checkedTrackColor = Accent,
                checkedBorderColor = Accent,
                uncheckedThumbColor = InkMuted,
                uncheckedTrackColor = Color.Transparent,
                uncheckedBorderColor = InkMuted
            )
        )
    }
}

internal class Choice<T>(val value: T, val label: String, val detail: String = "")

/** One choice out of a few, each with room to say what it does. */
@Composable
internal fun <T> ChoiceSheet(
    title: String,
    about: String,
    choices: List<Choice<T>>,
    selected: T,
    onDismiss: () -> Unit,
    onSelect: (T) -> Unit
) {
    FrostSheet(onDismiss) { close ->
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                DialogTitle(title)
                Text(about, color = InkMuted, style = FrostType.detail, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
            }
            Column(Modifier.selectableGroup()) {
                choices.forEach { choice ->
                    val on = choice.value == selected
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = on, role = Role.RadioButton) { close { onSelect(choice.value) } }
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingText(choice.label, choice.detail)
                        Box(Modifier.padding(start = 16.dp).size(24.dp)) {
                            if (on) Icon(Icons.Rounded.Check, contentDescription = null, tint = Accent)
                        }
                    }
                }
            }
        }
    }
}
