package com.openvuture.palvera.ui.menu

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.openvuture.palvera.R
import com.openvuture.palvera.data.ButtonShape
import com.openvuture.palvera.data.MenuFunction
import com.openvuture.palvera.data.MenuGlyph
import com.openvuture.palvera.data.MenuSettings
import com.openvuture.palvera.ui.components.LocalOverlayTurnAlpha
import com.openvuture.palvera.ui.components.ReportSheetOpen
import com.openvuture.palvera.ui.components.fadesOnTurn
import com.openvuture.palvera.ui.home.revealFromBlur
import com.openvuture.palvera.ui.components.AppIcon
import com.openvuture.palvera.launcher.dotKeyOf
import com.openvuture.palvera.ui.components.LocalNotifiedPackages
import com.openvuture.palvera.ui.components.rememberAppIcon
import com.openvuture.palvera.ui.home.HomeGesture
import com.openvuture.palvera.ui.homeInsets
import com.openvuture.palvera.ui.theme.ContrastRequirement
import com.openvuture.palvera.ui.theme.MenuMetrics
import com.openvuture.palvera.ui.components.SystemBarIconsOnVeil
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.theme.ThemedColors
import com.openvuture.palvera.ui.theme.bestForegroundOn
import com.openvuture.palvera.ui.theme.ensureContrast

/** What the menu shows. [apps] are already filtered to listed apps and capped to what fits. */
data class CornerMenuContent(
    val settings: MenuSettings,
    val apps: List<String>,
    val labelFor: (String) -> String,
)

data class CornerMenuActions(
    val onFunction: (MenuFunction) -> Unit,
    val onLaunch: (String) -> Unit,
    val onShowAppMenu: (String) -> Unit,
    /** A bound gesture on the closed button, handed on to whatever the home gestures are bound to. */
    val onButtonGesture: (HomeGesture) -> Unit,
)

/** Corner button and its menu, the home screen's only way to an app; it never moves. */
@Composable
fun CornerMenu(
    state: CornerMenuState,
    content: CornerMenuContent,
    actions: CornerMenuActions,
    appearanceKey: Any,
    blurAvailable: Boolean,
    edgeInset: Dp,
    modifier: Modifier = Modifier,
    /** False hides the closed button; the open menu still has its close button in the corner. */
    showButton: Boolean = true,
    /** The button's bounds in the window, each time it is placed; the board closes its cells. */
    onButtonPlaced: (Rect) -> Unit = {},
    /** Which gestures on the closed button are bound. The open button only closes. */
    buttonGestures: CornerButtonGestureConfig = CornerButtonGestureConfig.None,
    /** The themed icons' plate and glyph colours: the closed button wears them. */
    iconLook: ThemedColors? = null,
    /** Closed button hides with the widgets on turns and wallpaper changes; read in draw. */
    closedButtonReveal: State<Float>? = null,
) {
    BackHandler(enabled = state.isOpen) { state.close() }
    ReportSheetOpen("menu", state.isVisible)

    Box(modifier = modifier.fillMaxSize()) {
        if (state.isVisible) {
            SystemBarIconsOnVeil(darkIcons = Palvera.wallpaper.veilIsLight)
            val scrimAlpha = if (blurAvailable) MenuMetrics.SCRIM_BLURRED else MenuMetrics.SCRIM_UNBLURRED
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = state.progress }
                    .background(Palvera.wallpaper.veil.copy(alpha = Palvera.wallpaper.veilAlpha(scrimAlpha)))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = stringResource(R.string.menu_close),
                        onClick = state::close,
                    ),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(cornerPadding(edgeInset))
                // Open menu fades on a turn; the closed button hides via closedButtonReveal instead.
                .then(if (state.isVisible) Modifier.fadesOnTurn(LocalOverlayTurnAlpha.current) else Modifier),
        ) {
            if (state.isVisible) {
                MenuBody(state, content, actions, appearanceKey)
            }
            if (showButton || state.isVisible) {
                CornerButton(
                    shape = if (content.settings.buttonShape == ButtonShape.Round) CircleShape else MaterialTheme.shapes.small,
                    open = state.isOpen,
                    glyph = content.settings.glyph,
                    glyphAppKey = content.settings.glyphAppKey,
                    ownGlyph = when (content.settings.glyph) {
                        MenuGlyph.Lucide -> state.lucideGlyph
                        else -> state.ownGlyph
                    },
                    appearanceKey = appearanceKey,
                    iconLook = iconLook,
                    onClick = state::toggle,
                    gestures = if (state.isOpen) CornerButtonGestureConfig.None else buttonGestures,
                    onGesture = actions.onButtonGesture,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .graphicsLayer { if (!state.isVisible) closedButtonReveal?.let { revealFromBlur(it.value) } }
                        .onGloballyPositioned { onButtonPlaced(it.boundsInWindow()) },
                )
            }
        }
    }
}

@Composable
private fun MenuBody(
    state: CornerMenuState,
    content: CornerMenuContent,
    actions: CornerMenuActions,
    appearanceKey: Any,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = state.progress
                translationY = (1f - state.progress) * SLIDE_DP * density
            },
    ) {
        val icon = MenuMetrics.appIcon
        // Wider windows add tight columns; an upright phone spreads five like a dock.
        val tightStep = icon + MenuMetrics.appRowGap
        val columns = maxOf(MenuSettings.APP_COLUMNS, ((maxWidth - icon) / tightStep).toInt() + 1)
        val columnStep = if (columns > MenuSettings.APP_COLUMNS) {
            tightStep
        } else {
            minOf((maxWidth - icon) / (columns - 1), icon + MenuMetrics.maxAppGap)
        }
        val rowStep = icon + MenuMetrics.appRowGap
        val blockStart = maxWidth - icon - columnStep * (columns - 1)

        // Leave room for one function row: a sideways phone is only about 330dp tall.
        val roomForRows = (maxHeight - icon - MenuMetrics.sectionGap - MenuMetrics.rowHeight) / rowStep
        val apps = content.apps.take((1 + roomForRows.toInt().coerceAtLeast(0)) * columns - 1)
        val placement = AppPlacement(apps.size, columns)
        val appsHeight = icon + rowStep * placement.rowsAbove

        apps.forEachIndexed { index, key ->
            val cell = placement.cellOf(index)
            MenuApp(
                componentKey = key,
                label = content.labelFor(key),
                appearanceKey = appearanceKey,
                onLaunch = {
                    state.close()
                    actions.onLaunch(key)
                },
                onShowMenu = { actions.onShowAppMenu(key) },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = blockStart + columnStep * cell.column, y = -(rowStep * cell.rowFromBottom)),
            )
        }

        // Functions a fifth below mid-height, inset pushed past the edge to align with the button.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = appsHeight + MenuMetrics.sectionGap),
            contentAlignment = BiasAlignment(horizontalBias = 1f, verticalBias = FUNCTIONS_BIAS),
        ) {
            FunctionColumn(
                functions = content.settings.visibleFunctions,
                onFunction = { function ->
                    state.close()
                    actions.onFunction(function)
                },
                modifier = Modifier
                    .offset(x = Palvera.space.lg)
                    // Scrolls when the window is too short for every entry, never leaves the screen.
                    .verticalScroll(rememberScrollState()),
            )
        }
    }
}

@Composable
private fun FunctionColumn(functions: List<MenuFunction>, onFunction: (MenuFunction) -> Unit, modifier: Modifier) {
    val ink = Palvera.wallpaper.onVeil
    Column(
        // As wide as the longest entry, every row that wide, so their press fills match.
        modifier = modifier.width(IntrinsicSize.Max),
        verticalArrangement = Arrangement.spacedBy(MenuMetrics.rowGap),
    ) {
        for (function in functions) {
            // No plate: the entries stand free on the darkened home screen.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(MenuMetrics.rowHeight)
                    .clip(MaterialTheme.shapes.small)
                    .clickable(role = Role.Button) { onFunction(function) }
                    .padding(horizontal = Palvera.space.lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Palvera.space.md, Alignment.End),
            ) {
                Text(
                    text = stringResource(function.labelRes),
                    color = ink,
                    fontSize = MenuMetrics.labelSize,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
                Icon(
                    imageVector = function.icon(),
                    contentDescription = null,
                    tint = ink,
                    modifier = Modifier.size(MenuMetrics.rowIcon),
                )
            }
        }
    }
}

@Composable
private fun MenuApp(
    componentKey: String,
    label: String,
    appearanceKey: Any,
    onLaunch: () -> Unit,
    onShowMenu: () -> Unit,
    modifier: Modifier,
) {
    AppIcon(
        label = label,
        icon = rememberAppIcon(componentKey, MenuMetrics.appIcon, appearanceKey),
        iconSize = MenuMetrics.appIcon,
        onClick = onLaunch,
        onLongClick = onShowMenu,
        showLabel = false,
        dot = Palvera.wallpaper.veilAccent.takeIf { dotKeyOf(componentKey) in LocalNotifiedPackages.current },
        modifier = modifier
            .size(MenuMetrics.appIcon)
            .semantics { contentDescription = label },
    )
}

/** Closed: accent plate, dark glyph. Open: inverted so it never reads as an app. No border. */
@Composable
private fun CornerButton(
    shape: Shape,
    open: Boolean,
    glyph: MenuGlyph,
    glyphAppKey: String?,
    ownGlyph: ImageVector?,
    appearanceKey: Any,
    iconLook: ThemedColors?,
    onClick: () -> Unit,
    gestures: CornerButtonGestureConfig,
    onGesture: (HomeGesture) -> Unit,
    modifier: Modifier,
) {
    val description = stringResource(if (open) R.string.menu_close else R.string.menu_open)
    val interactionSource = remember { MutableInteractionSource() }
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnGesture by rememberUpdatedState(onGesture)
    val accent = Palvera.wallpaper.accent
    // Closed: exactly a themed icon's plate and glyph (Solid, Black, White or Bare). Open: inverted.
    val closedPlate = iconLook?.let { Color(it.plate) } ?: accent
    val closedGlyph = iconLook?.let { Color(it.symbol) } ?: Color(bestForegroundOn(accent.toArgb()))
    // Open plate inverts against the veil: dark on dark veil, light lift on light veil.
    val fill = if (!open) closedPlate else if (Palvera.wallpaper.veilIsLight) Palvera.wallpaper.veilLift else MaterialTheme.colorScheme.surface
    val ink = if (open) {
        Color(ensureContrast(accent.toArgb(), fill.toArgb(), ContrastRequirement.NON_TEXT))
    } else {
        closedGlyph
    }

    Box(
        modifier = modifier
            .size(MenuMetrics.button)
            .clip(shape)
            .background(fill)
            .indication(interactionSource, LocalIndication.current)
            // What `clickable` gave a keyboard or D-pad: focus, and Enter to press.
            .onKeyEvent { event ->
                val activates = event.key == Key.Enter || event.key == Key.NumPadEnter || event.key == Key.DirectionCenter
                if (activates && event.type == KeyEventType.KeyUp) currentOnClick()
                activates
            }
            .focusable(interactionSource = interactionSource)
            // Not `clickable`: its own pointer loop would compete with the gestures' one.
            .cornerButtonGestures(gestures, interactionSource, { currentOnClick() }, { currentOnGesture(it) })
            .semantics {
                contentDescription = description
                role = Role.Button
                onClick(label = description) {
                    currentOnClick()
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (open) {
            Icon(MenuIcons.Close, contentDescription = null, tint = ink)
            return@Box
        }
        val blossom = ImageVector.vectorResource(R.drawable.palvera_flower)
        // While a Lucide icon is still being read from the bundle, the dots stand in for a frame.
        val vector = blossom.takeIf { glyph == MenuGlyph.Default }
            ?: ownGlyph.takeIf { glyph == MenuGlyph.Lucide || glyph == MenuGlyph.Svg }
            ?: MenuIcons.Dots.takeIf { glyph == MenuGlyph.Lucide }
        val appIcon = if (glyph == MenuGlyph.App && glyphAppKey != null) {
            rememberAppIcon(glyphAppKey, MenuMetrics.rowIcon + Palvera.space.sm, appearanceKey)
        } else {
            null
        }
        when {
            vector != null -> Icon(vector, contentDescription = null, tint = ink, modifier = Modifier.size(MenuMetrics.rowIcon))
            appIcon != null -> Image(
                bitmap = appIcon.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.size(MenuMetrics.rowIcon + Palvera.space.sm),
            )
            // An app or file that is gone falls back to the default rather than to nothing.
            else -> Icon(blossom, contentDescription = null, tint = ink, modifier = Modifier.size(MenuMetrics.rowIcon))
        }
    }
}

/** A bias of 0.4 puts the column's middle 20% of the free height below its centre. */
private const val FUNCTIONS_BIAS = 0.4f

/** Equal distance from bottom and side edges, grown to any larger system inset. */
@Composable
private fun cornerPadding(edgeInset: Dp): PaddingValues {
    val direction = LocalLayoutDirection.current
    val insets = homeInsets.asPaddingValues()
    val corner = maxOf(edgeInset, insets.calculateEndPadding(direction), insets.calculateBottomPadding())
    return PaddingValues(
        start = insets.calculateStartPadding(direction) + edgeInset,
        top = insets.calculateTopPadding(),
        end = corner,
        bottom = corner,
    )
}

private const val SLIDE_DP = 16f
