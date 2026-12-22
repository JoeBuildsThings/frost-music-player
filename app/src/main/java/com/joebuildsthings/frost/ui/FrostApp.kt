package com.joebuildsthings.frost.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.ui.library.DockFade
import com.joebuildsthings.frost.ui.library.PermissionGate
import com.joebuildsthings.frost.ui.library.Shell
import com.joebuildsthings.frost.ui.library.Tab
import com.joebuildsthings.frost.ui.library.TabBar
import com.joebuildsthings.frost.ui.library.TabSaver
import com.joebuildsthings.frost.ui.library.rememberTabStates
import com.joebuildsthings.frost.ui.player.rememberLeaving
import com.joebuildsthings.frost.ui.theme.ArtPalette
import com.joebuildsthings.frost.ui.theme.CoverColors
import com.joebuildsthings.frost.ui.theme.LocalFrost
import com.joebuildsthings.frost.ui.theme.LocalLiveGlass
import com.joebuildsthings.frost.ui.theme.frostBackground
import com.joebuildsthings.frost.ui.theme.rememberFrost
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val AUDIO_PERMISSION: String =
    if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

private fun hasPermission(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

/** Android stops showing its question after two refusals. From then on only settings can help. */
private fun mayAskAgain(activity: Activity?): Boolean =
    activity?.shouldShowRequestPermissionRationale(AUDIO_PERMISSION) == true

private fun openAppSettings(context: Context) {
    val intent = Intent(
        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null)
    )
    context.startActivity(intent)
}

/** How the next page change should look. */
private enum class Move { FORWARD, BACK, CUT }

@Composable
fun FrostApp(vm: FrostViewModel) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var granted by remember { mutableStateOf(hasPermission(context, AUDIO_PERMISSION)) }
    var blocked by rememberSaveable { mutableStateOf(false) }
    var askedNotifications by rememberSaveable { mutableStateOf(false) }

    val audioLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        blocked = !ok && !mayAskAgain(activity)
    }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    LifecycleResumeEffect(Unit) {
        granted = hasPermission(context, AUDIO_PERMISSION)
        onPauseOrDispose { }
    }

    LaunchedEffect(granted) {
        if (granted) vm.loadIfNeeded()
        if (granted && Build.VERSION.SDK_INT >= 33 && !askedNotifications &&
            !hasPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        ) {
            askedNotifications = true
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val currentAlbum = vm.current?.albumId ?: 0L
    val cover by produceState<CoverColors?>(null, currentAlbum) {
        value = if (currentAlbum > 0L) {
            withContext(Dispatchers.IO) { ArtPalette.colorsOf(context, currentAlbum) }
        } else {
            null
        }
    }

    val frost = rememberFrost(cover)
    CompositionLocalProvider(LocalFrost provides frost, LocalLiveGlass provides (vm.liveGlass && canBlur)) {
        if (granted) {
            Pages(vm)
        } else {
            Box(Modifier.fillMaxSize().frostBackground(frost)) {
                PermissionGate(blocked, { audioLauncher.launch(AUDIO_PERMISSION) }, { openAppSettings(context) })
            }
        }
    }
}

/**
 * The library with pages stacked over it, and the player as a sheet over everything. The page
 * under the player stays where it is, so pulling the player down uncovers it.
 */
@Composable
private fun Pages(vm: FrostViewModel) {
    val frost = LocalFrost.current
    val stack = rememberSaveable(saver = StackSaver) { mutableStateListOf() }
    var tab by rememberSaveable(stateSaver = TabSaver) { mutableStateOf(Tab.HOME) }
    var visits by remember { mutableIntStateOf(0) }
    var move by remember { mutableStateOf(Move.CUT) }
    val states = rememberTabStates { vm.browseBy }
    val kept = rememberSaveableStateHolder()
    val scope = rememberCoroutineScope()
    val haze = rememberHazeState()

    val playerOpen = stack.lastOrNull() == Overlay.NowPlaying
    val page = stack.lastOrNull { it != Overlay.NowPlaying }

    val back: () -> Unit = {
        if (stack.isNotEmpty()) {
            move = Move.BACK
            val gone = stack.removeAt(stack.lastIndex)
            if (gone !in stack) kept.removeState(keyOf(gone))
        }
    }
    val open: (Overlay) -> Unit = { target ->
        // Opening a page from the player puts the player away. The page is then already in place
        // underneath, so only one thing moves.
        val fromPlayer = target != Overlay.NowPlaying && stack.remove(Overlay.NowPlaying)
        if (stack.lastOrNull() != target) {
            move = if (fromPlayer) Move.CUT else Move.FORWARD
            stack.add(target)
            if (target == Overlay.NowPlaying) visits++
        }
    }

    // Songs picked on one page make no sense on the next, so moving anywhere drops them.
    val selection = remember { Selection() }
    LaunchedEffect(tab, stack.lastOrNull()) { selection.clear() }

    BackHandler(enabled = stack.isNotEmpty()) { back() }
    BackHandler(enabled = selection.active) { selection.clear() }

    // Nobody sees the page while the player covers all of it, so it is not drawn. Asked while drawing,
    // which brings it back in the same frame the player starts to move.
    val sheet = remember { MutableTransitionState(playerOpen) }
    sheet.targetState = playerOpen
    val leaving = key(visits) { rememberLeaving() }
    val hidden by remember(leaving) { derivedStateOf { sheet.isIdle && sheet.currentState && leaving.pulled == 0f } }

    val dock = rememberDockSize()
    var headerHeight by remember { mutableStateOf(0.dp) }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // On Home the shelf is the player for as long as it can be seen, so the small one waits its turn.
    val shelfSeen by remember { derivedStateOf { tab == Tab.HOME && vm.tracks.isNotEmpty() && states.home.firstVisibleItemIndex == 0 } }
    val miniShown = vm.current != null && !(page == null && shelfSeen)
    val dockShown = page != Overlay.Search || selection.active
    val bottomPad = if (dockShown) {
        dock.height(player = vm.current != null, tabs = page == null, picking = selection.active) + navBottom + 12.dp
    } else {
        navBottom + 16.dp
    }
    // Keeps rows clear of a camera cutout or side buttons once the phone is turned.
    val sides = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))

    CompositionLocalProvider(LocalSelection provides selection, LocalOpen provides open) {
        Box(Modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalCovered provides playerOpen) {
                Box(
                    (if (playerOpen) Modifier.clearAndSetSemantics { } else Modifier).drawWithContent {
                        if (!hidden) drawContent()
                    }
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .hazeSource(haze)
                            .frostBackground(frost)
                    ) {
                        AnimatedContent(page, sides, transitionSpec = { pageMove(move) }, label = "pages") { target ->
                            if (target == null) {
                                Shell(vm, tab, states, headerHeight, bottomPad, { headerHeight = it }, { tab = it }, open)
                            } else {
                                kept.SaveableStateProvider(keyOf(target)) {
                                    OverlayHost(target, vm, bottomPad, open, back)
                                }
                            }
                        }
                        if (dockShown) {
                            val bars = dock.height(player = miniShown, tabs = page == null, picking = selection.active)
                            DockFade(bars + navBottom + 12.dp, Modifier.align(Alignment.BottomCenter))
                        }
                    }
                    if (dockShown) {
                        Dock(
                            vm, dock, haze, page != null, miniShown, tab,
                            onTab = { if (it == tab) scope.launch { states.toTop(it) } else tab = it },
                            onOpen = open,
                            modifier = sides.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
            AnimatedVisibility(
                visibleState = sheet,
                enter = slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it },
                exit = slideOutVertically(tween(260, easing = FastOutSlowInEasing)) { it }
            ) {
                // The empty pointer input keeps taps on bare parts of the player from reaching the page below.
                Box(Modifier.fillMaxSize().pointerInput(Unit) { }) {
                    // Fresh on every visit, even when it is opened again while still sliding away.
                    key(visits) { NowPlayingScreen(vm, leaving, { if (playerOpen) back() }, open) }
                }
            }
        }
    }
}

private fun pageMove(move: Move): ContentTransform = when (move) {
    Move.FORWARD -> (slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { it / 8 } +
        fadeIn(tween(220))) togetherWith fadeOut(tween(140))
    Move.BACK -> (fadeIn(tween(220)) togetherWith
        (slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 8 } +
            fadeOut(tween(160)))).apply { targetContentZIndex = -1f }
    Move.CUT -> EnterTransition.None togetherWith ExitTransition.None
}

@Composable
private fun OverlayHost(
    page: Overlay,
    vm: FrostViewModel,
    bottomPad: Dp,
    onOpen: (Overlay) -> Unit,
    onBack: () -> Unit
) {
    when (page) {
        is Overlay.Detail -> DetailScreen(page.source, vm, bottomPad, onBack)
        Overlay.Search -> SearchScreen(vm, bottomPad, onBack, onOpen)
        Overlay.Settings -> SettingsScreen(vm, bottomPad, onBack, onOpen)
        Overlay.Equalizer -> EqualizerScreen(vm, bottomPad, onBack)
        Overlay.NowPlaying -> Unit
    }
}

/**
 * How tall each bar is, measured one by one. Lists get their bottom space from the bars that are
 * meant to be there, not from bars still sliding in, so a list is laid out once and not on every frame.
 */
private class DockSize(val sideBySide: Boolean) {
    var player by mutableStateOf(0.dp)
    var tabs by mutableStateOf(0.dp)
    var picking by mutableStateOf(0.dp)

    fun height(player: Boolean, tabs: Boolean, picking: Boolean): Dp {
        val a = if (player) this.player else 0.dp
        val b = if (tabs) this.tabs else 0.dp
        return when {
            picking -> this.picking
            sideBySide -> maxOf(a, b)
            else -> a + b
        }
    }
}

/** On a phone lying on its side the player and tabs share one line, or half the list would be covered. */
@Composable
private fun rememberDockSize(): DockSize {
    val config = LocalConfiguration.current
    val sideBySide = config.screenHeightDp < 480 && config.screenWidthDp >= 560
    return remember(sideBySide) { DockSize(sideBySide) }
}

@Composable
private fun Dock(
    vm: FrostViewModel,
    size: DockSize,
    haze: HazeState,
    onPage: Boolean,
    mini: Boolean,
    tab: Tab,
    onTab: (Tab) -> Unit,
    onOpen: (Overlay) -> Unit,
    modifier: Modifier
) {
    val selection = LocalSelection.current
    val density = LocalDensity.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    if (selection.active) {
        SelectionBar(
            vm,
            selection,
            modifier.onSizeChanged { size.picking = (with(density) { it.height.toDp() } - navBottom).coerceAtLeast(0.dp) },
            haze
        )
        return
    }
    val player: @Composable () -> Unit = {
        Box(Modifier.onSizeChanged { size.player = with(density) { it.height.toDp() } }) {
            MiniPlayer(vm, haze, padNav = onPage) { onOpen(Overlay.NowPlaying) }
        }
    }
    val tabs: @Composable () -> Unit = {
        Box(Modifier.onSizeChanged { size.tabs = with(density) { it.height.toDp() } }) { TabBar(tab, haze, onTab) }
    }
    if (size.sideBySide) {
        Row(modifier.navigationBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
            if (mini) Box(Modifier.weight(1f)) { player() }
            if (!onPage) Box(Modifier.weight(1f)) { tabs() }
        }
        return
    }
    Column(modifier.navigationBarsPadding().widthIn(max = 640.dp)) {
        AnimatedVisibility(
            visible = mini,
            enter = slideInVertically(tween(280)) { it } + fadeIn(tween(220)),
            exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(160))
        ) { player() }
        AnimatedVisibility(
            visible = !onPage,
            enter = expandVertically(tween(240)) + fadeIn(tween(220)),
            exit = shrinkVertically(tween(240)) + fadeOut(tween(140))
        ) { tabs() }
    }
}
