package com.openvuture.palvera.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.R
import com.openvuture.palvera.data.NativeWidget
import com.openvuture.palvera.data.WidgetFontRole
import com.openvuture.palvera.data.WidgetKind
import com.openvuture.palvera.data.WidgetLook
import com.openvuture.palvera.ui.settings.ActionApps
import com.openvuture.palvera.launcher.home.HomeItem
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.components.SystemBarIconsOnVeil
import com.openvuture.palvera.ui.settings.SettingsColors
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.theme.SettingsMetrics
import com.openvuture.palvera.ui.widgets.LocalWidgetSettings
import com.openvuture.palvera.ui.widgets.ProvidePreviewTime

class WidgetEditorActions(
    val onDecorate: (background: Boolean, border: Boolean) -> Unit,
    /** An app widget's plate; the launcher's own widgets set a background per part in their look. */
    val onOpacity: (Float) -> Unit,
    /** This widget's face, fonts or colours, on this wallpaper in this orientation. */
    val onLook: ((WidgetLook) -> WidgetLook) -> Unit,
    val info: InfoEditorActions,
    val onUploadFont: (WidgetFontRole) -> Unit,
    /** Deletes an uploaded font by id, after the picker asked. */
    val onDeleteFont: (String) -> Unit,
    val onRemove: () -> Unit,
    val onDone: () -> Unit,
)

/** [lowWindow] puts the preview beside the list, or the list would be too thin to use. */
@Composable
fun WidgetEditor(
    widget: HomeItem.Widget,
    wallpaper: ImageBitmap?,
    blurAvailable: Boolean,
    lowWindow: Boolean,
    apps: ActionApps,
    actions: WidgetEditorActions,
) {
    SystemBarIconsOnVeil(darkIcons = Palvera.wallpaper.veilIsLight)
    // Settings tones in both themes, or dark rows fall back to black ink on grey tiles.
    SettingsColors { WidgetEditorContent(widget, wallpaper, blurAvailable, lowWindow, apps, actions) }
}

@Composable
private fun WidgetEditorContent(
    widget: HomeItem.Widget,
    wallpaper: ImageBitmap?,
    blurAvailable: Boolean,
    lowWindow: Boolean,
    apps: ActionApps,
    actions: WidgetEditorActions,
) {
    val veil = Palvera.wallpaper.veil.copy(
        alpha = Palvera.wallpaper.veilAlpha(if (blurAvailable) SettingsMetrics.VEIL_BLURRED else SettingsMetrics.VEIL_UNBLURRED),
    )
    val native = (widget.kind as? WidgetKind.Native)?.widget
    val title = stringResource(native?.labelRes ?: R.string.widget_generic)
    // The board's cells are square, so the spans are the widget's proportions.
    val aspect = widget.width.toFloat() / widget.height
    val modifier = Modifier
        .fillMaxSize()
        .background(veil)
        // The home stays composed underneath so its state survives; nothing reaches it.
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
        .statusBarsPadding()
        .navigationBarsPadding()
        .windowInsetsPadding(WindowInsets.displayCutout)

    // Every widget below is a preview: one shared minute, no ticker of its own, no tap.
    ProvidePreviewTime {
        if (lowWindow) {
            Row(modifier = modifier.padding(Palvera.space.md), horizontalArrangement = Arrangement.spacedBy(Palvera.space.lg)) {
                Column(modifier = Modifier.width(SIDE_STAGE_WIDTH).fillMaxHeight()) {
                    TopBar(title, actions.onDone)
                    if (native != null) WidgetOnWallpaper(widget, wallpaper, aspect, Modifier.padding(top = Palvera.space.md).weight(1f))
                }
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Groups(widget, native, aspect, wallpaper, apps, actions, Modifier.weight(1f))
                    Foot(actions, Modifier.padding(top = Palvera.space.sm))
                }
            }
        } else {
            Column(modifier = modifier.padding(vertical = Palvera.space.sm)) {
                TopBar(title, actions.onDone, Modifier.padding(horizontal = Palvera.space.lg))
                if (native != null) {
                    WidgetOnWallpaper(widget, wallpaper, aspect, Modifier.padding(horizontal = Palvera.space.lg).padding(top = Palvera.space.md).height(STAGE_HEIGHT))
                }
                Groups(widget, native, aspect, wallpaper, apps, actions, Modifier.padding(top = Palvera.space.sm).weight(1f))
                Foot(actions, Modifier.padding(horizontal = Palvera.space.lg).padding(top = Palvera.space.md))
            }
        }
    }
}

/** Rows with values and popouts like the settings pages; no dropdowns. */
@Composable
private fun Groups(
    widget: HomeItem.Widget,
    native: NativeWidget?,
    aspect: Float,
    wallpaper: ImageBitmap?,
    apps: ActionApps,
    actions: WidgetEditorActions,
    modifier: Modifier,
) {
    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        if (native == null) {
            AppWidgetGroup(widget, actions)
            return@Column
        }
        val scope = EditorScope(widget, widget.look ?: WidgetLook(), aspect, wallpaper, actions.onLook)
        with(scope) {
            if (native == NativeWidget.Clock) {
                ClockStyleGroup()
                ClockDateGroup()
            } else {
                InfoStyleGroup()
                InfoDataGroup(native, LocalWidgetSettings.current.info, actions.info)
            }
            FontGroup(native, actions.onUploadFont, actions.onDeleteFont)
            ColoursGroup(native)
            if (native == NativeWidget.Clock) ClockInteractionGroup(apps)
        }
    }
}

@Composable
private fun TopBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Palvera.space.md)) {
        SquareButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back), MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface, onBack)
        Text(title, style = MaterialTheme.typography.titleLarge, color = Palvera.wallpaper.onVeil)
    }
}

@Composable
private fun Foot(actions: WidgetEditorActions, modifier: Modifier) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Palvera.space.sm)) {
        // Plate with error ink, not an error fill: on a red wallpaper Remove looked like Done.
        FootButton(Icons.Default.Delete, stringResource(R.string.common_remove), MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.error, actions.onRemove, Modifier.weight(1f))
        FootButton(Icons.Default.Check, stringResource(R.string.common_done), MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary, actions.onDone, Modifier.weight(1f))
    }
}

@Composable
private fun SquareButton(icon: ImageVector, description: String, fill: Color, ink: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(GridMetrics.minimumTouchTarget)
            .clip(MaterialTheme.shapes.small)
            .background(fill)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = ink)
    }
}

@Composable
private fun FootButton(icon: ImageVector, label: String, fill: Color, ink: Color, onClick: () -> Unit, modifier: Modifier) {
    Row(
        modifier = modifier
            .height(FOOT_HEIGHT)
            .clip(MaterialTheme.shapes.small)
            .background(fill)
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Palvera.space.sm, Alignment.CenterHorizontally),
    ) {
        Icon(icon, contentDescription = null, tint = ink)
        Text(label, style = MaterialTheme.typography.titleSmall, color = ink)
    }
}

private val STAGE_HEIGHT = 200.dp

private val SIDE_STAGE_WIDTH = 300.dp

/** The foot's two buttons: a full thumb's height, like the corner button they sit beside. */
private val FOOT_HEIGHT = 52.dp
