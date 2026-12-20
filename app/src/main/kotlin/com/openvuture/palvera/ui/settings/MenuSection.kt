package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.openvuture.palvera.R
import com.openvuture.palvera.ui.components.BlockSwitch
import com.openvuture.palvera.data.ButtonShape
import com.openvuture.palvera.data.Favourites
import com.openvuture.palvera.data.MenuGlyph
import com.openvuture.palvera.data.MenuSettings
import com.openvuture.palvera.data.MenuFunction
import com.openvuture.palvera.ui.components.AppPickerDialog
import com.openvuture.palvera.ui.menu.MenuIcons
import com.openvuture.palvera.ui.menu.icon
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.components.rememberAppIcon
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.asImageBitmap

/** Only the grip starts a drag, so the list still scrolls from anywhere else. */
fun LazyListScope.menuSection(context: SettingsContext, appearanceKey: Any) {
    item { GlyphGroup(context, appearanceKey) }
    item { EntriesGroup(context) }
    item { AppsGroup(context, appearanceKey) }
}

@Composable
private fun GlyphGroup(context: SettingsContext, appearanceKey: Any) {
    val menu = context.settings.menu
    var pickingApp by remember { mutableStateOf(false) }
    var pickingLucide by remember { mutableStateOf(false) }

    SettingsGroup(title = stringResource(R.string.menu_icon), icon = MenuIcons.Dots) {
        FeatureRow(
            title = stringResource(R.string.menu_hide_button),
            explanation = listOf(stringResource(R.string.menu_hide_button_summary)),
            isOn = menu.hideButton,
            onTurnOn = { context.onMenu { it.copy(hideButton = true) } },
            onTurnOff = { context.onMenu { it.copy(hideButton = false) } },
        )
        SegmentedChoice(
            title = stringResource(R.string.settings_shape),
            options = ButtonShape.entries,
            selected = menu.buttonShape,
            labelOf = { stringResource(it.labelRes) },
            onSelect = { shape -> context.onMenu { it.copy(buttonShape = shape) } },
        )
        // Two rows of two: the blossom, a Lucide icon (search), an app's icon, an own SVG.
        Column(
            modifier = Modifier.padding(horizontal = Palvera.space.md, vertical = Palvera.space.sm),
            verticalArrangement = Arrangement.spacedBy(Palvera.space.sm),
        ) {
            for (row in MenuGlyph.entries.chunked(GLYPH_COLUMNS)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Palvera.space.sm)) {
                    for (glyph in row) {
                        GlyphTile(
                            glyph = glyph,
                            chosen = glyph == menu.glyph,
                            vector = context.ownMenuGlyph.takeIf { glyph == MenuGlyph.Svg }
                                ?: context.lucide.chosen.takeIf { glyph == MenuGlyph.Lucide }
                                ?: when (glyph) {
                                    MenuGlyph.Default -> ImageVector.vectorResource(R.drawable.palvera_flower)
                                    // Until a file is imported the tile says what tapping it does.
                                    MenuGlyph.Svg -> SettingsIcons.Upload
                                    MenuGlyph.Lucide -> SettingsIcons.Search
                                    MenuGlyph.App -> SettingsIcons.Wallpaper
                                },
                            label = stringResource(glyph.labelRes),
                            onClick = {
                                when {
                                    glyph == MenuGlyph.App -> pickingApp = true
                                    glyph == MenuGlyph.Lucide -> pickingLucide = true
                                    // The first tap without a file has nothing to switch to yet.
                                    glyph == MenuGlyph.Svg && (glyph == menu.glyph || context.ownMenuGlyph == null) ->
                                        context.onImportMenuGlyph()
                                    else -> context.onMenu { it.copy(glyph = glyph) }
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

    if (pickingLucide) {
        LucidePickerDialog(
            lucide = context.lucide,
            onPick = { name ->
                pickingLucide = false
                context.onMenu { it.copy(glyph = MenuGlyph.Lucide, glyphLucide = name) }
            },
            onDismiss = { pickingLucide = false },
        )
    }

    if (pickingApp) {
        AppPickerDialog(
            title = stringResource(R.string.menu_show_app_icon),
            apps = context.apps,
            appearanceKey = appearanceKey,
            onPick = { key ->
                pickingApp = false
                context.onMenu { it.copy(glyph = MenuGlyph.App, glyphAppKey = key) }
            },
            onDismiss = { pickingApp = false },
        )
    }
}

@Composable
private fun EntriesGroup(context: SettingsContext) {
    SettingsGroup(title = stringResource(R.string.menu_entries), icon = SettingsIcons.Tune) {
        ReorderableColumn(
            items = context.settings.menu.entries,
            keyOf = { it.function },
            onReorder = { order -> context.onMenu { it.copy(entries = order) } },
        ) { entry, handle ->
            OrderRow(icon = entry.function.icon(), title = stringResource(entry.function.labelRes), handle = { DragHandle(handle) }) {
                // Settings cannot be hidden: without it there would be no way back in here.
                if (entry.function != MenuFunction.Settings) BlockSwitch(
                    checked = entry.enabled,
                    label = stringResource(entry.function.labelRes),
                    onCheckedChange = { on ->
                        context.onMenu { menu ->
                            menu.copy(entries = menu.entries.map { if (it.function == entry.function) it.copy(enabled = on) else it })
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun AppsGroup(context: SettingsContext, appearanceKey: Any) {
    val menu = context.settings.menu
    var adding by remember { mutableStateOf(false) }

    SettingsGroup(title = stringResource(R.string.menu_apps), icon = SettingsIcons.Drawer) {
        ReorderableColumn(
            items = menu.favourites,
            keyOf = { it },
            onReorder = { order -> context.onMenu { it.copy(favourites = order) } },
        ) { key, handle ->
            val notInstalled = stringResource(R.string.menu_not_installed)
            OrderRow(
                icon = null,
                title = context.labelForKey(key).ifEmpty { notInstalled },
                handle = { DragHandle(handle) },
                picture = { MenuAppIcon(key, appearanceKey) },
            ) {
                RowButton(MenuIcons.Close, stringResource(R.string.menu_remove_app, context.labelForKey(key))) {
                    context.onMenu { it.copy(favourites = Favourites.unpin(it.favourites, key)) }
                }
            }
        }
        NavigationRow(title = stringResource(R.string.menu_add_app), onClick = { adding = true })
    }

    if (adding) {
        AppPickerDialog(
            title = stringResource(R.string.menu_add_to_menu),
            apps = context.apps.filter { it.app.componentKey !in menu.favourites },
            appearanceKey = appearanceKey,
            onPick = { key ->
                adding = false
                context.onMenu { it.copy(favourites = Favourites.pin(it.favourites, key)) }
            },
            onDismiss = { adding = false },
        )
    }
}

@Composable
internal fun OrderRow(
    icon: ImageVector?,
    title: String,
    handle: @Composable () -> Unit,
    /** The thing itself where it has a picture, such as an app's icon. */
    picture: (@Composable () -> Unit)? = null,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = GridMetrics.minimumTouchTarget)
            .padding(end = Palvera.space.md, top = Palvera.space.xs, bottom = Palvera.space.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Palvera.space.sm),
    ) {
        handle()
        icon?.let { Icon(it, contentDescription = null, modifier = Modifier.size(GridMetrics.icon / 2)) }
        picture?.invoke()
        Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, modifier = Modifier.weight(1f))
        trailing()
    }
}

/** An app's icon as the menu draws it, at the size of a row's picture; nothing while it loads. */
@Composable
internal fun MenuAppIcon(componentKey: String, appearanceKey: Any) {
    val bitmap = rememberAppIcon(componentKey, ROW_APP_ICON, appearanceKey)
    Box(modifier = Modifier.size(ROW_APP_ICON)) {
        bitmap?.let { Image(it.asImageBitmap(), contentDescription = null, modifier = Modifier.size(ROW_APP_ICON)) }
    }
}

@Composable
private fun RowButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(GridMetrics.minimumTouchTarget)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun SettingsContext.onMenu(change: (MenuSettings) -> MenuSettings) =
    onChange { it.copy(menu = change(it.menu)) }

@Composable
private fun GlyphTile(glyph: MenuGlyph, chosen: Boolean, vector: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier) {
    val ink = if (chosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    // Three choices of different kinds: each is named, the icon alone did not say "search" or "app".
    Column(
        modifier = modifier
            .heightIn(min = GridMetrics.minimumTouchTarget * 2)
            .clip(MaterialTheme.shapes.small)
            .background(if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label }
            .padding(Palvera.space.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Palvera.space.xs, Alignment.CenterVertically),
    ) {
        Icon(imageVector = vector, contentDescription = null, tint = ink)
        Text(label, style = MaterialTheme.typography.labelLarge, color = ink, maxLines = 1)
    }
}

private const val GLYPH_COLUMNS = 2

private val ROW_APP_ICON = 32.dp
