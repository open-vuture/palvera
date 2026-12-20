package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.data.DrawerOrder
import com.openvuture.palvera.data.DrawerSpacing
import com.openvuture.palvera.ui.drawer.drawerColumnChoices
import com.openvuture.palvera.ui.drawer.drawerColumnsHeldNow

fun LazyListScope.drawerSection(context: SettingsContext, appearanceKey: Any, onOpenPage: (SettingsSection) -> Unit) {
    item {
        val drawer = context.settings.drawer
        val choices = drawerColumnChoices()
        val columns = drawer.columns.coerceIn(choices)

        SettingsGroup(title = stringResource(R.string.settings_icons), icon = SettingsIcons.Layers) {
            // Counts are stored for upright but shown as the drawer shows them now.
            IconSizePreview(
                columns = drawerColumnsHeldNow(columns),
                spacing = drawer.spacing,
                showLabels = drawer.showLabels,
                samples = context.icons.previewApps,
                appearanceKey = appearanceKey,
            )
            SegmentedChoice(
                title = stringResource(R.string.drawer_icons_per_row),
                options = choices.toList(),
                selected = columns,
                labelOf = { drawerColumnsHeldNow(it).toString() },
                onSelect = { count -> context.onChange { it.copy(drawer = it.drawer.copy(columns = count)) } },
            )
            SegmentedChoice(
                title = stringResource(R.string.drawer_spacing),
                options = DrawerSpacing.entries,
                selected = drawer.spacing,
                labelOf = { stringResource(it.labelRes) },
                onSelect = { choice -> context.onChange { it.copy(drawer = it.drawer.copy(spacing = choice)) } },
            )
            SwitchRow(
                title = stringResource(R.string.drawer_app_names),
                checked = drawer.showLabels,
                onChange = { value ->
                    context.onChange { it.copy(drawer = it.drawer.copy(showLabels = value)) }
                },
            )
            SegmentedChoice(
                title = stringResource(R.string.drawer_order),
                options = DrawerOrder.entries,
                selected = drawer.order,
                labelOf = { stringResource(it.labelRes) },
                onSelect = { order -> context.onChange { it.copy(drawer = it.drawer.copy(order = order)) } },
            )
            // Arranging only means something while the drawer follows the arrangement.
            if (drawer.order == DrawerOrder.Custom) {
                NavigationRow(title = stringResource(R.string.drawer_arrange), onClick = { onOpenPage(SettingsSection.DrawerOrder) })
            }
        }
    }

    item {
        val drawer = context.settings.drawer

        SettingsGroup(title = stringResource(R.string.drawer_panel), icon = SettingsIcons.Panels) {
            SwitchRow(
                title = stringResource(R.string.drawer_search_field),
                checked = drawer.showSearchField,
                onChange = { value ->
                    context.onChange { it.copy(drawer = it.drawer.copy(showSearchField = value)) }
                },
            )

            // A setting that only matters when another one is on is not shown until it is.
            if (drawer.showSearchField) {
                SwitchRow(
                    title = stringResource(R.string.drawer_focus_search),
                    checked = drawer.focusSearchOnOpen,
                    onChange = { value ->
                        context.onChange {
                            it.copy(drawer = it.drawer.copy(focusSearchOnOpen = value))
                        }
                    },
                )
            }
        }
    }
}
