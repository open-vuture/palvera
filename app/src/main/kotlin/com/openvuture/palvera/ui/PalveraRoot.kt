package com.openvuture.palvera.ui

import androidx.compose.ui.graphics.ImageBitmap
import com.openvuture.palvera.ui.theme.Motion
import androidx.compose.animation.core.Animatable
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.openvuture.palvera.R
import com.openvuture.palvera.data.GestureAction
import com.openvuture.palvera.data.GestureSettings
import com.openvuture.palvera.data.Hand
import com.openvuture.palvera.launcher.home.HomeItem
import com.openvuture.palvera.launcher.home.ScreenForm
import com.openvuture.palvera.ui.alphabet.AlphabetEntry
import com.openvuture.palvera.ui.alphabet.AlphabetState
import com.openvuture.palvera.ui.alphabet.AlphabetStrip
import com.openvuture.palvera.ui.alphabet.alphabetGestures
import com.openvuture.palvera.ui.components.DepthLayer
import com.openvuture.palvera.ui.components.LoadingScreen
import com.openvuture.palvera.ui.components.isWallpaperBlurAvailable
import com.openvuture.palvera.ui.drawer.rememberDrawerTopGap
import com.openvuture.palvera.ui.home.BulgeColors
import com.openvuture.palvera.ui.home.HomeGestureConfig
import com.openvuture.palvera.ui.home.HomeGestureEvent
import com.openvuture.palvera.ui.home.LocalSwipeFeedback
import com.openvuture.palvera.ui.home.SwipeBulge
import com.openvuture.palvera.ui.home.boundCorners
import com.openvuture.palvera.ui.home.boundHoldDrags
import com.openvuture.palvera.ui.home.cornerButtonConfig
import com.openvuture.palvera.ui.home.homeGestures
import com.openvuture.palvera.ui.home.rememberCutoutBounds
import com.openvuture.palvera.ui.home.revealFromBlur
import com.openvuture.palvera.ui.home.widgetRevealDuringWallpaperChange
import com.openvuture.palvera.ui.menu.CornerMenu
import com.openvuture.palvera.ui.menu.CornerMenuActions
import com.openvuture.palvera.ui.menu.CornerMenuContent
import com.openvuture.palvera.ui.menu.CornerMenuState
import com.openvuture.palvera.ui.theme.AlphabetMetrics
import com.openvuture.palvera.ui.theme.DrawerMetrics
import com.openvuture.palvera.ui.theme.EdgeInset
import com.openvuture.palvera.ui.theme.GestureMetrics
import com.openvuture.palvera.ui.theme.MenuMetrics
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.widgets.LocalHomeRepeatTap
import kotlin.math.roundToInt
import com.openvuture.palvera.ui.theme.ensureContrast
import com.openvuture.palvera.ui.theme.bestForegroundOn
import com.openvuture.palvera.ui.theme.ContrastRequirement
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background

/** Not safeDrawing: including the IME would shrink the board whenever a keyboard is up. */
internal val homeInsets: WindowInsets
    @Composable get() = WindowInsets.systemBars.union(WindowInsets.displayCutout)

/** What the root can do. Gathered so each layout wires the same set. */
data class PalveraActions(
    val labelFor: (String) -> String,
    val onLaunch: (String) -> Unit,
    val onShowMenu: (String) -> Unit,
    /** The screen shape travels with every edit: the one the board was drawn in. */
    val onDrop: (ScreenForm, HomeItem, column: Int, row: Int) -> Unit,
    /** The measured raster travels with the shape: edits are made on it, as the board draws it. */
    val onGridResized: (ScreenForm, BoardRaster, ReservedCorner?) -> Unit,
    val onAddWidget: () -> Unit,
    val widgets: WidgetActions,
    val onGestureEvent: (HomeGestureEvent) -> Unit,
    val onExitEditing: () -> Unit,
    val menu: CornerMenuActions,
)

/** The single phone/tablet branch; keep it here rather than scattering isTablet checks. */
@Composable
fun PalveraRoot(
    windowSizeClass: WindowSizeClass,
    state: PalveraUiState,
    editing: Boolean,
    appearanceKey: Any,
    actions: PalveraActions,
    cornerMenu: CornerMenuState,
    depth: DepthState,
    /** The depth cutout is still being made: the widgets wait for it, so the subject stands in front from their first frame. */
    depthPending: Boolean,
    modifier: Modifier = Modifier,
) {
    // Transparent by design: the wallpaper is the background.
    Surface(modifier = modifier.fillMaxSize(), color = Color.Transparent) {
        if (state.loading) {
            LoadingScreen()
            return@Surface
        }

        // Kept above the width classes: state below them restarted on every turn and widgets popped in.
        val widgetReveal = widgetRevealDuringWallpaperChange(depthPending)
        when (windowSizeClass.widthSizeClass) {
            WindowWidthSizeClass.Compact ->
                SinglePane(state, editing, appearanceKey, actions, cornerMenu, depth, widgetReveal, EdgeInset.compact)

            WindowWidthSizeClass.Medium ->
                SinglePane(state, editing, appearanceKey, actions, cornerMenu, depth, widgetReveal, EdgeInset.medium)

            // A phone on its side is tablet-wide but phone-tall, so it keeps the medium inset.
            else -> if (windowSizeClass.heightSizeClass == WindowHeightSizeClass.Compact) {
                SinglePane(state, editing, appearanceKey, actions, cornerMenu, depth, widgetReveal, EdgeInset.medium)
            } else {
                SinglePane(state, editing, appearanceKey, actions, cornerMenu, depth, widgetReveal, EdgeInset.expanded)
            }
        }
    }
}

@Composable
private fun SinglePane(
    state: PalveraUiState,
    editing: Boolean,
    appearanceKey: Any,
    actions: PalveraActions,
    cornerMenu: CornerMenuState,
    depth: DepthState,
    widgetReveal: State<Float>,
    edgeInset: Dp,
) {
    HomeSurface(
        gestures = state.settings.gestures,
        onEvent = actions.onGestureEvent,
        appearanceKey = appearanceKey,
        modifier = Modifier.fillMaxSize(),
    ) {
        HomeLayer(state, editing, appearanceKey, actions, cornerMenu, depth, widgetReveal, edgeInset, Palvera.space.xxl)
    }
}

/** Board blur is a quantised draw-phase layer property, so opening the menu skips recomposition. */
@Composable
private fun BoxScope.HomeLayer(
    state: PalveraUiState,
    editing: Boolean,
    appearanceKey: Any,
    actions: PalveraActions,
    cornerMenu: CornerMenuState,
    depth: DepthState,
    /** The widgets and the closed menu button alike: gone through a wallpaper change or a turn. */
    widgetReveal: State<Float>,
    edgeInset: Dp,
    bottomStandOff: Dp,
) {
    // Where the menu button was last drawn, kept while editing hides it: its cells stay closed.
    var buttonBounds by remember { mutableStateOf<Rect?>(null) }
    val alphabet = state.settings.alphabet.enabled && !editing
    val leftHanded = state.settings.homeScreen.hand == Hand.Left
    // Set explicitly either way so an RTL locale does not flip the corner menu on its own.
    val handDirection = if (leftHanded) LayoutDirection.Rtl else LayoutDirection.Ltr
    val alphabetState = remember { AlphabetState() }
    // A letter list left open kept the corner button hidden with nothing on screen to close it.
    LaunchedEffect(alphabet, cornerMenu.homePresses) { alphabetState.close() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { alphabetState.close() }
    val alphabetListSize = AlphabetMetrics.listSize(state.settings.alphabet.iconSize, state.settings.alphabet.spacing)
    val entries = remember(state.visibleApps, state.customizations) {
        state.visibleApps.map { AlphabetEntry(it.app.componentKey, state.customizations.labelFor(it.app)) }
    }

    // Read around the board so a motionless edge tap still reaches the widget under the strip.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(if (alphabet) Modifier.alphabetGestures(alphabetState, entries, leftHanded, alphabetListSize, actions.onLaunch) else Modifier),
    ) {
        Box(modifier = Modifier.fillMaxSize().blurredBy(cornerMenu)) {
            // A hidden button closes nothing.
            Box(modifier = Modifier.fillMaxSize().graphicsLayer { revealFromBlur(widgetReveal.value) }) {
                Home(state, editing, actions, edgeInset, buttonBounds.takeIf { !state.settings.menu.hideButton })
            }
            // Not while editing: a widget being moved must be seen whole.
            if (depth is DepthState.Ready && !editing) {
                // Fade a new cutout in over shown widgets; a hard cut jumped in front of them.
                val cutoutIn = remember(depth.cutout) {
                    val isNew = CutoutFadeMemory.shown !== depth.cutout
                    CutoutFadeMemory.shown = depth.cutout
                    Animatable(if (isNew && widgetReveal.value >= 1f) 0f else 1f)
                }
                LaunchedEffect(cutoutIn) { cutoutIn.animateTo(1f, Motion.reveal()) }
                DepthLayer(depth.cutout, depth.background, Modifier.graphicsLayer { alpha = cutoutIn.value })
            }
        }

        if (alphabet) {
            CompositionLocalProvider(LocalLayoutDirection provides handDirection) {
                AlphabetStrip(
                    state = alphabetState,
                    alwaysVisible = state.settings.alphabet.alwaysVisible,
                    appearanceKey = appearanceKey,
                )
            }
        }
    }

    if (editing) {
        EditControls(
            onDone = actions.onExitEditing,
            onAddWidget = actions.onAddWidget,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(homeInsets)
                .padding(bottom = bottomStandOff),
        )
        return
    }

    // The tour lights the button only while it is drawn; a hidden one keeps no old place.
    val buttonShown = !state.settings.menu.hideButton && alphabetState.touch == null
    LaunchedEffect(buttonShown) { if (!buttonShown) cornerMenu.buttonBounds = null }
    DisposableEffect(Unit) { onDispose { cornerMenu.buttonBounds = null } }

    CompositionLocalProvider(LocalLayoutDirection provides handDirection) {
        CornerMenu(
            state = cornerMenu,
            content = CornerMenuContent(
                settings = state.settings.menu,
                apps = state.settings.menu.favourites.filter(state::isListed),
                labelFor = actions.labelFor,
            ),
            actions = actions.menu,
            appearanceKey = appearanceKey,
            blurAvailable = isWallpaperBlurAvailable(),
            edgeInset = edgeInset,
            // Also gone while the alphabet's list is open: that list owns the screen until it closes.
            showButton = buttonShown,
            onButtonPlaced = {
                buttonBounds = it
                cornerMenu.buttonBounds = it
            },
            buttonGestures = state.settings.gestures.cornerButtonConfig(),
            iconLook = Palvera.icons.themed(state.settings.appearance.iconStyle),
            closedButtonReveal = widgetReveal,
        )
    }
}

private fun Modifier.blurredBy(menu: CornerMenuState): Modifier = graphicsLayer {
    val step = (menu.progress * MenuMetrics.BLUR_STEPS).roundToInt()
    renderEffect = if (step == 0 || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        null
    } else {
        val radius = MenuMetrics.contentBlur.toPx() * step / MenuMetrics.BLUR_STEPS
        BlurEffect(radius, radius, TileMode.Decal)
    }
}

/** Edge bands and cutout are measured against the listening area, not the window (tablet panes). */
@Composable
private fun HomeSurface(
    gestures: GestureSettings,
    onEvent: (HomeGestureEvent) -> Unit,
    /** Busts the app icon the bulge shows for a gesture that opens an app. */
    appearanceKey: Any,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val systemGestures = WindowInsets.systemGestures
    val cutout = rememberCutoutBounds()
    val drawerTopGap = rememberDrawerTopGap()
    val glow = LocalSwipeFeedback.current

    var origin by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }

    val doubleEdgeLeft = gestures.edgeDoubleSwipeLeft.action != GestureAction.None
    val doubleEdgeRight = gestures.edgeDoubleSwipeRight.action != GestureAction.None
    val tripleTap = gestures.tripleTap.action != GestureAction.None
    val holdDrags = gestures.boundHoldDrags()
    val corners = gestures.boundCorners()

    val config = remember(
        density,
        layoutDirection,
        systemGestures,
        cutout,
        origin,
        size,
        drawerTopGap,
        doubleEdgeLeft,
        doubleEdgeRight,
        tripleTap,
        holdDrags,
        corners,
    ) {
        with(density) {
            HomeGestureConfig(
                widthPx = size.width.toFloat(),
                // A fraction of the drawer's travel, so a normal swipe brings it fully out.
                verticalTravelPx = ((size.height - drawerTopGap.toPx()) *
                    DrawerMetrics.DRAG_TRAVEL_FRACTION).coerceAtLeast(0f),
                edgeTravelPx = GestureMetrics.edgeSwipeTravel.toPx(),
                edgeBandPx = GestureMetrics.edgeBand.toPx(),
                edgeExclusionPx = maxOf(
                    systemGestures.getLeft(this, layoutDirection),
                    systemGestures.getRight(this, layoutDirection),
                ).toFloat(),
                cutout = cutout?.translate(-origin.x, -origin.y),
                doubleEdgeLeft = doubleEdgeLeft,
                doubleEdgeRight = doubleEdgeRight,
                tripleTap = tripleTap,
                swipeDownTopPx = size.height * GestureMetrics.SWIPE_DOWN_TOP_FRACTION,
                swipeUpBottomPx = size.height * (1f - GestureMetrics.SWIPE_UP_BOTTOM_FRACTION),
                holdDrags = holdDrags,
                heightPx = size.height.toFloat(),
                cornerSizePx = GestureMetrics.cornerSquare.toPx(),
                cornerTopInsetPx = systemGestures.getTop(this).toFloat(),
                cornerBottomInsetPx = systemGestures.getBottom(this).toFloat(),
                cornerDecidePx = GestureMetrics.cornerDecideTravel.toPx(),
                corners = corners,
            )
        }
    }

    Box(
        modifier = modifier
            .onGloballyPositioned {
                origin = it.positionInWindow()
                size = it.size
            }
            .homeGestures(config, onEvent),
        content = {
            val repeatTapBound = gestures.doubleTap.action != GestureAction.None || tripleTap
            CompositionLocalProvider(LocalHomeRepeatTap provides repeatTapBound) { content() }
            // Above the home screen so widgets cannot cover it; inside the area the swipe was measured in.
            SwipeBulge(
                state = glow,
                colors = BulgeColors(
                    plate = MaterialTheme.colorScheme.surface,
                    ink = MaterialTheme.colorScheme.onSurface,
                    accent = MaterialTheme.colorScheme.primary,
                ),
                appearanceKey = appearanceKey,
            )
        },
    )
}

/** Settings are not here: the menu's Settings entry cannot be switched off and stays the route in. */
@Composable
private fun EditControls(
    onDone: () -> Unit,
    onAddWidget: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(Palvera.space.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundButton(icon = Icons.Default.Add, description = stringResource(R.string.home_add_widget), inverted = true, onClick = onAddWidget)
        RoundButton(icon = Icons.Default.Check, description = stringResource(R.string.home_done_rearranging), onClick = onDone)
    }
}

/** Accent plate with a dark glyph; inverted (Add) uses a dark plate with an accent glyph. */
@Composable
private fun RoundButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    inverted: Boolean = false,
) {
    val accent = Palvera.wallpaper.accent
    val fill = if (inverted) MaterialTheme.colorScheme.surface else accent
    val ink = if (inverted) {
        Color(ensureContrast(accent.toArgb(), fill.toArgb(), ContrastRequirement.NON_TEXT))
    } else {
        Color(bestForegroundOn(accent.toArgb()))
    }
    Box(
        modifier = Modifier
            .size(MenuMetrics.button)
            .clip(MaterialTheme.shapes.medium)
            .background(fill)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(imageVector = icon, contentDescription = description, tint = ink)
    }
}

/** The last cutout drawn, so a home composed again (after settings, a turn) does not fade it in twice. */
private object CutoutFadeMemory {
    var shown: ImageBitmap? = null
}
