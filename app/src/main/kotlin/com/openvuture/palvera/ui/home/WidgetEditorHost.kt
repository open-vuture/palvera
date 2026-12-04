package com.openvuture.palvera.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.data.WidgetFontRole
import com.openvuture.palvera.data.WidgetKind
import com.openvuture.palvera.data.withInfo
import com.openvuture.palvera.launcher.home.ScreenForm
import com.openvuture.palvera.ui.Overlay
import com.openvuture.palvera.ui.PalveraUiState
import com.openvuture.palvera.ui.PalveraViewModel
import com.openvuture.palvera.ui.components.isWallpaperBlurAvailable
import com.openvuture.palvera.ui.settings.ActionApps

/** Closes with the widget: a provider uninstalled while open takes the editor along. */
@Composable
fun WidgetEditorOverlay(
    viewModel: PalveraViewModel,
    kind: WidgetKind,
    state: PalveraUiState,
    depthBackground: ImageBitmap?,
    appearanceKey: Any,
    /** A window of compact height: the editor puts its preview beside the list. */
    lowWindow: Boolean,
    onUploadFont: (ScreenForm, WidgetKind, WidgetFontRole) -> Unit,
) {
    val configuration = LocalConfiguration.current
    val form = ScreenForm.of(configuration.screenWidthDp.toFloat(), configuration.screenHeightDp.toFloat())
    val widget = state.layouts.activeFor(form).widget(kind)
    if (widget == null) {
        LaunchedEffect(Unit) { viewModel.showOverlay(Overlay.None) }
        return
    }
    val edge = with(LocalDensity.current) { EDITOR_PICTURE_EDGE.roundToPx() }
    val homeId = state.settings.wallpaper.homeEntryId
    var picture by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(homeId, edge) {
        picture = homeId?.let { viewModel.wallpaper.thumbnail(it, edge) }?.asImageBitmap()
    }
    val close = { viewModel.showOverlay(Overlay.None) }
    WidgetEditor(
        widget = widget,
        wallpaper = picture ?: depthBackground,
        blurAvailable = isWallpaperBlurAvailable(),
        lowWindow = lowWindow,
        apps = ActionApps(
            apps = state.visibleApps,
            labelForKey = { key -> viewModel.appFor(key)?.let { state.customizations.labelFor(it) }.orEmpty() },
            appearanceKey = appearanceKey,
        ),
        actions = WidgetEditorActions(
            onDecorate = { background, border -> viewModel.widgets.decorateWidget(kind, background, border) },
            onOpacity = { viewModel.widgets.setWidgetOpacity(kind, it) },
            onLook = { change -> viewModel.widgets.restyleLook(form, kind, change) },
            info = InfoEditorActions(
                searchCity = viewModel.info::searchCities,
                onPlace = viewModel.info::setPlace,
                onUnit = viewModel.info::setUnit,
                onTimerSeconds = viewModel.info::setTimerDuration,
                onCountdown = { countdown -> viewModel.updateSettings { it.withInfo { info -> info.copy(countdown = countdown) } } },
            ),
            onUploadFont = { role -> onUploadFont(form, kind, role) },
            onDeleteFont = viewModel.fonts::delete,
            onRemove = {
                close()
                viewModel.widgets.removeFromEditor(kind, form)
            },
            onDone = close,
        ),
    )
}

/** The wallpaper behind the editor's stage and tiles only has to cover a phone's width. */
private val EDITOR_PICTURE_EDGE = 480.dp
