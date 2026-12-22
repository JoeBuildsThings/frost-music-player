package com.joebuildsthings.frost.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.playback.FrostSession
import com.joebuildsthings.frost.ui.theme.Accent
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted
import com.joebuildsthings.frost.ui.theme.frostPane
import com.joebuildsthings.frost.ui.theme.glassEdge
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

/**
 * Menus and choices come up from the bottom edge, under the thumb. [content] gets a function
 * that slides the sheet away first and then runs what was chosen. Pass [scrolls] false when the
 * content holds a list that scrolls by itself.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FrostSheet(
    onDismiss: () -> Unit,
    scrolls: Boolean = true,
    content: @Composable ColumnScope.(close: (() -> Unit) -> Unit) -> Unit
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    val close: (() -> Unit) -> Unit = { then ->
        // A second tap while the sheet slides away must not run a second choice.
        if (!closing) {
            closing = true
            scope.launch { state.hide() }.invokeOnCompletion {
                onDismiss()
                then()
            }
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        shape = SheetShape,
        containerColor = Color.Transparent,
        contentColor = Ink,
        // Drawn inside, on the frost, or the handle would float above the pane.
        dragHandle = null
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .frostPane()
                .glassEdge(SheetShape)
                .navigationBarsPadding()
                .nestedScroll(FlingStaysInside)
                .then(if (scrolls) Modifier.scrollsWhenTall() else Modifier)
                .padding(bottom = 12.dp),
            horizontalAlignment = Alignment.Start
        ) {
            BottomSheetDefaults.DragHandle(Modifier.align(Alignment.CenterHorizontally), color = InkMuted)
            content(close)
        }
    }
}

/**
 * Without this, a list flung to its top hands what is left of the speed to the sheet, which then
 * closes. Dragging the sheet itself still works, since the list takes no part in that.
 */
private object FlingStaysInside : NestedScrollConnection {
    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
        if (consumed.y != 0f) available else Velocity.Zero
}

/** Scrolls on small screens. The inner limit keeps a list placed inside from being asked for endless height. */
@Composable
private fun Modifier.scrollsWhenTall(): Modifier =
    verticalScroll(rememberScrollState()).heightIn(max = 4000.dp)

/** A small window for typing something. Makes room for the keyboard and scrolls when little is left. */
@Composable
fun GlassDialog(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    // Laid out across the whole window, because only then does it learn how tall the keyboard is.
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(onDismiss) { detectTapGestures { onDismiss() } }
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .frostPane()
                    .glassEdge(RoundedCornerShape(28.dp))
                    .pointerInput(Unit) { detectTapGestures { } }
                    .scrollsWhenTall()
                    .padding(20.dp),
                content = content
            )
        }
    }
}

@Composable
fun DialogTitle(text: String) {
    Text(
        text,
        color = Ink,
        style = FrostType.sheet,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.semantics { heading() }
    )
}

/**
 * A line in a sheet or dialog. Runs edge to edge in a [FrostSheet]. Set [selected] when the lines
 * are choices of which one is on.
 */
@Composable
fun MenuItem(
    label: String,
    icon: ImageVector,
    tint: Color = InkMuted,
    selected: Boolean? = null,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(
                if (selected == null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier.selectable(selected, role = Role.RadioButton, onClick = onClick)
                }
            )
            .heightIn(min = 52.dp)
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(18.dp))
        Text(
            label,
            color = Ink,
            style = FrostType.row,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (selected == true) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = Accent, modifier = Modifier.size(24.dp))
        }
    }
}

/** One line of text with its name above it. */
@Composable
internal fun FrostField(
    label: String,
    value: TextFieldValue,
    onChange: (TextFieldValue) -> Unit,
    onDone: (() -> Unit)?,
    modifier: Modifier = Modifier,
    capitals: KeyboardCapitalization = KeyboardCapitalization.Words
) {
    val shape = RoundedCornerShape(16.dp)
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    BasicTextField(
        value = value,
        onValueChange = { if (it.text.length <= MAX_FIELD) onChange(it.copy(text = it.text.replace('\n', ' '))) },
        singleLine = true,
        textStyle = FrostType.row.copy(color = Ink),
        cursorBrush = SolidColor(Accent),
        interactionSource = source,
        keyboardOptions = KeyboardOptions(
            capitalization = capitals,
            imeAction = if (onDone == null) ImeAction.Next else ImeAction.Done
        ),
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = label },
        decorationBox = { field ->
            Column(
                Modifier
                    .background(Ink.copy(alpha = 0.06f), shape)
                    .border(2.dp, if (focused) Accent else Color.Transparent, shape)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(label, color = InkMuted, style = FrostType.tab)
                field()
            }
        }
    )
}

private const val MAX_FIELD = 200

/** A field starting with [text], all of it selected so that typing replaces it. */
internal fun fieldOf(text: String, select: Boolean = false) =
    TextFieldValue(text, if (select) TextRange(0, text.length) else TextRange(text.length))

/** Cancel and the main choice side by side, or on top of each other when large text needs the room. */
@Composable
internal fun DialogButtons(confirmLabel: String, onCancel: () -> Unit, onConfirm: () -> Unit) {
    if (LocalDensity.current.fontScale > 1.3f && LocalConfiguration.current.screenWidthDp < 400) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton(confirmLabel, onConfirm, Modifier.fillMaxWidth())
            GhostButton("Cancel", onCancel, Modifier.fillMaxWidth())
        }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GhostButton("Cancel", onCancel, Modifier.weight(1f))
            PrimaryButton(confirmLabel, onConfirm, Modifier.weight(1f))
        }
    }
}

@Composable
fun NameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(fieldOf(initial, select = true)) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    GlassDialog(onDismiss) {
        DialogTitle(title)
        Spacer(Modifier.height(16.dp))
        FrostField(
            label = "Name",
            value = name,
            onChange = { name = it },
            onDone = { onConfirm(name.text) },
            modifier = Modifier.focusRequester(focus),
            capitals = KeyboardCapitalization.Sentences
        )
        Spacer(Modifier.height(20.dp))
        DialogButtons(confirmLabel, onDismiss) { onConfirm(name.text) }
    }
}

internal val SleepChoices = listOf(
    FrostSession.SLEEP_END_OF_TRACK to "End of song",
    15 to "15 minutes",
    30 to "30 minutes",
    45 to "45 minutes",
    60 to "1 hour"
)

/** "less than a minute", "1 minute", "24 minutes". Rounds up, so a fresh 15 minute timer says 15. */
internal fun timeLeftLabel(ms: Long): String =
    if (ms < 60_000L) "less than a minute" else countOf(((ms + 59_999L) / 60_000L).toInt(), "minute")

/** Sleep timer choices, how long is left of a running one, and the way to turn it off. */
@Composable
fun SleepSheet(vm: FrostViewModel, onDismiss: () -> Unit) {
    val on = vm.sleepMinutes != 0
    val endsAt = vm.sleepEndsAt
    val left by produceState(endsAt - System.currentTimeMillis(), endsAt) {
        while (endsAt > 0L) {
            value = endsAt - System.currentTimeMillis()
            delay(1_000L)
        }
    }
    FrostSheet(onDismiss) { close ->
        Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp)) {
            DialogTitle("Sleep timer")
            Text(
                when {
                    !on -> "Music stops by itself after the time you choose."
                    vm.sleepEndOfTrack -> "Music stops when this song ends."
                    else -> "Music stops in ${timeLeftLabel(left)}."
                },
                color = InkMuted,
                style = FrostType.detail,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        SleepChoices.forEach { (minutes, label) ->
            MenuItem(
                label,
                if (minutes > 0) FrostIcons.Timer else FrostIcons.MusicNote,
                selected = vm.sleepMinutes == minutes
            ) { close { vm.setSleepTimer(minutes) } }
        }
        if (on) {
            MenuItem("Turn off timer", Icons.Rounded.Close) { close { vm.setSleepTimer(0) } }
        }
    }
}
