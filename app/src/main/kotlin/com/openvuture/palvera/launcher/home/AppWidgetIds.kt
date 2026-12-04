package com.openvuture.palvera.launcher.home

import com.openvuture.palvera.data.WidgetKind

/** A seed holds nothing of its own; the grid it was taken from holds the same ids. */
fun HomeLayouts.appWidgetIds(): Set<Int> =
    grids.values.flatMapTo(mutableSetOf()) { grid ->
        grid.items.mapNotNull { ((it.item as? HomeItem.Widget)?.kind as? WidgetKind.App)?.appWidgetId }
    }

/** Only ids an edit dropped: sweeping every unplaced id would pull a widget away mid-add. */
fun disappearedAppWidgetIds(before: HomeLayouts, after: HomeLayouts): Set<Int> =
    before.appWidgetIds() - after.appWidgetIds()

/** Null if the host's ids are unfit for deleting: an empty answer is likely a host not up yet. */
fun trustedLiveIds(liveIds: Set<Int>?, stored: HomeLayouts): Set<Int>? = when {
    liveIds == null -> null
    liveIds.isEmpty() && stored.appWidgetIds().isNotEmpty() -> null
    else -> liveIds
}

/** [trustedLiveIds] against every layout of the book, for the same reason. */
fun trustedLiveIds(liveIds: Set<Int>?, stored: LayoutBook): Set<Int>? = when {
    liveIds == null -> null
    liveIds.isEmpty() && stored.appWidgetIds().isNotEmpty() -> null
    else -> liveIds
}
