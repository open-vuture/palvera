package com.openvuture.palvera.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.openvuture.palvera.data.DrawerOrder
import com.openvuture.palvera.ui.arranged
import com.openvuture.palvera.ui.drawer.ArrangeGrid
import com.openvuture.palvera.ui.drawer.drawerColumnChoices
import com.openvuture.palvera.ui.drawer.drawerPitchFor
import com.openvuture.palvera.ui.inDrawerOrder

/** Opens as the drawer itself, full screen; the custom order stays stored when another order is picked. */
@Composable
fun DrawerOrderPage(context: SettingsContext, appearanceKey: Any, modifier: Modifier = Modifier) {
    val drawer = context.settings.drawer
    val ordered = remember(context.apps, drawer.customOrder) {
        inDrawerOrder(context.apps, DrawerOrder.Custom, drawer.customOrder) { context.labelForKey(it.app.componentKey) }
            .map { it.app.componentKey }
    }
    val pitch = drawerPitchFor(drawer.columns.coerceIn(drawerColumnChoices()))
    ArrangeGrid(
        keys = ordered,
        labelOf = context.labelForKey,
        appearanceKey = appearanceKey,
        pitch = pitch,
        iconSize = pitch * drawer.spacing.iconShare,
        showLabels = drawer.showLabels,
        onArranged = { order -> context.onChange { it.copy(drawer = it.drawer.copy(customOrder = arranged(it.drawer.customOrder, order))) } },
        modifier = modifier,
    )
}
