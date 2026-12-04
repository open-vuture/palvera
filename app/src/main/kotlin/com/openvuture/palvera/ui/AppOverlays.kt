package com.openvuture.palvera.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.launcher.IconPack
import com.openvuture.palvera.launcher.WidgetChoice
import com.openvuture.palvera.launcher.WidgetGroup
import com.openvuture.palvera.ui.components.AppAction
import com.openvuture.palvera.ui.components.AppContextMenu
import com.openvuture.palvera.ui.components.IconChoices
import com.openvuture.palvera.ui.components.IconPickerDialog
import com.openvuture.palvera.ui.components.TextInputDialog
import com.openvuture.palvera.ui.components.WidgetArtwork
import com.openvuture.palvera.ui.components.WidgetPickerDialog
import com.openvuture.palvera.ui.components.rememberAppIcon
import com.openvuture.palvera.ui.theme.GridMetrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Settings, search, the deck and the widget editor are drawn elsewhere. */
@Composable
fun AppOverlays(
    viewModel: PalveraViewModel,
    overlay: Overlay,
    state: PalveraUiState,
    appearanceKey: Any,
    onOverlayChange: (Overlay) -> Unit,
    onAddWidget: (WidgetChoice) -> Unit,
) {
    val dismiss = { onOverlayChange(Overlay.None) }

    when (overlay) {
        // Settings renders as a full screen in place of the home screen, not here.
        Overlay.None, Overlay.Search, is Overlay.Settings, Overlay.WallpaperDeck, is Overlay.WidgetEditor -> Unit

        Overlay.PickWidget -> {
            // Provider listing and labels are IPC, so they never run on the frame that opens the dialog.
            var groups by remember { mutableStateOf(emptyList<WidgetGroup>()) }
            LaunchedEffect(Unit) {
                groups = withContext(Dispatchers.Default) { viewModel.widgets.widgetGroups() }
            }

            WidgetPickerDialog(
                groups = groups,
                artwork = remember {
                    WidgetArtwork(
                        previewOf = viewModel.widgets::widgetPreview,
                        appIconOf = viewModel.widgets::widgetAppIcon,
                    )
                },
                onPick = { choice ->
                    dismiss()
                    onAddWidget(choice)
                },
                onPickNative = { widget ->
                    dismiss()
                    viewModel.widgets.placeNativeWidget(widget)
                },
                onDismiss = dismiss,
            )
        }

        is Overlay.ContextMenu -> {
            val app = viewModel.appFor(overlay.componentKey)
            if (app == null) {
                dismiss()
                return
            }

            AppContextMenu(
                label = state.customizations.labelFor(app),
                icon = rememberAppIcon(overlay.componentKey, GridMetrics.icon, appearanceKey),
                customization = state.customizations[overlay.componentKey],
                // Per-screen mode: the menu must offer what applies to this screen.
                isInMenu = overlay.componentKey in state.settings.menu.favourites,
                canUninstall = true,
                onAction = { action ->
                    handleAction(viewModel, action, overlay.componentKey, onOverlayChange)
                },
                onDismiss = dismiss,
            )
        }

        is Overlay.Rename -> {
            val app = viewModel.appFor(overlay.componentKey) ?: return dismiss()
            TextInputDialog(
                title = stringResource(R.string.common_rename),
                initialValue = state.customizations.labelFor(app),
                label = stringResource(R.string.common_name),
                supportingText = stringResource(R.string.home_rename_hint, app.label),
                onConfirm = {
                    viewModel.rename(overlay.componentKey, it)
                    dismiss()
                },
                onDismiss = dismiss,
            )
        }

        is Overlay.EditTags -> {
            val current = state.customizations[overlay.componentKey]?.tags.orEmpty()
            TextInputDialog(
                title = stringResource(R.string.home_tags),
                initialValue = current.joinToString(", "),
                label = stringResource(R.string.home_tags),
                supportingText = stringResource(R.string.home_tags_hint),
                onConfirm = { text ->
                    viewModel.setTags(
                        overlay.componentKey,
                        text?.split(",")?.toSet().orEmpty(),
                    )
                    dismiss()
                },
                onDismiss = dismiss,
            )
        }

        is Overlay.ChangeIcon -> {
            // Listing packs is an IPC per pack, so not on the frame that opens the dialog.
            var packs by remember { mutableStateOf(emptyList<IconPack>()) }
            LaunchedEffect(Unit) {
                packs = withContext(Dispatchers.Default) { viewModel.icons.iconPacks() }
            }

            IconPickerDialog(
                title = stringResource(R.string.home_choose_icon),
                choices = IconChoices(
                    packs = packs,
                    apps = state.visibleApps,
                    labelFor = { state.customizations.labelFor(it.app) },
                    catalogueOf = { pack ->
                        withContext(Dispatchers.Default) { viewModel.icons.iconPackCatalogue(pack) }
                    },
                    bitmapOf = { pack, drawable, sizePx ->
                        withContext(Dispatchers.Default) {
                            viewModel.icons.iconPackDrawable(pack, drawable, sizePx)
                        }
                    },
                ),
                appearanceKey = appearanceKey,
                onPick = { source ->
                    viewModel.setIconSource(overlay.componentKey, source)
                    dismiss()
                },
                onDismiss = dismiss,
            )
        }
    }
}

private fun handleAction(
    viewModel: PalveraViewModel,
    action: AppAction,
    componentKey: String,
    onOverlayChange: (Overlay) -> Unit,
) {
    val app = viewModel.appFor(componentKey)

    when (action) {
        AppAction.PinToMenu -> {
            viewModel.pinToMenu(componentKey)
            onOverlayChange(Overlay.None)
        }
        AppAction.UnpinFromMenu -> {
            viewModel.unpinFromMenu(componentKey)
            onOverlayChange(Overlay.None)
        }
        AppAction.Rename -> onOverlayChange(Overlay.Rename(componentKey))
        AppAction.ChangeIcon -> onOverlayChange(Overlay.ChangeIcon(componentKey))
        AppAction.EditTags -> onOverlayChange(Overlay.EditTags(componentKey))
        AppAction.Hide -> {
            viewModel.setHidden(componentKey, true)
            onOverlayChange(Overlay.None)
        }
        AppAction.Unhide -> {
            viewModel.setHidden(componentKey, false)
            onOverlayChange(Overlay.None)
        }
        AppAction.AppInfo -> {
            app?.let(viewModel::openAppInfo)
            onOverlayChange(Overlay.None)
        }
        AppAction.Uninstall -> {
            app?.let(viewModel::uninstall)
            onOverlayChange(Overlay.None)
        }
    }
}
