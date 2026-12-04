package com.openvuture.palvera.launcher.home

import com.openvuture.palvera.data.NativeWidget
import com.openvuture.palvera.data.WidgetKind

/** Whose home screen is showing: a picture Palvera put up, or anything else on the wall. */
sealed interface LayoutOwner {
    /** A wall Palvera did not put up, or no picture of its own yet. */
    data object Default : LayoutOwner

    data class Wallpaper(val entryId: String) : LayoutOwner
}

/** One layout per wallpaper; widget ids are shared and freed only when no layout holds them. */
data class LayoutBook(
    val default: HomeLayouts = HomeLayouts(),
    val byWallpaper: Map<String, HomeLayouts> = emptyMap(),
) {
    fun layoutsFor(owner: LayoutOwner): HomeLayouts = when (owner) {
        LayoutOwner.Default -> default
        is LayoutOwner.Wallpaper -> byWallpaper[owner.entryId] ?: default
    }

    fun hasOwn(owner: LayoutOwner): Boolean = when (owner) {
        LayoutOwner.Default -> true
        is LayoutOwner.Wallpaper -> owner.entryId in byWallpaper
    }

    /** Edits the layouts [owner] shows; a picture without its own gets one, made from what it showed. */
    fun update(owner: LayoutOwner, transform: (HomeLayouts) -> HomeLayouts): LayoutBook = when (owner) {
        LayoutOwner.Default -> copy(default = transform(default))
        is LayoutOwner.Wallpaper -> copy(byWallpaper = byWallpaper + (owner.entryId to transform(layoutsFor(owner))))
    }

    /** For what has to be true in every layout: an app widget whose provider is gone. */
    fun updateAll(transform: (HomeLayouts) -> HomeLayouts): LayoutBook = copy(
        default = transform(default),
        byWallpaper = byWallpaper.mapValues { (_, layouts) -> transform(layouts) },
    )

    /** A picture without a layout copies the one on screen, so widgets never vanish. */
    fun seed(next: LayoutOwner, previous: LayoutOwner): LayoutBook {
        if (next !is LayoutOwner.Wallpaper || hasOwn(next)) return this
        return copy(byWallpaper = byWallpaper + (next.entryId to layoutsFor(previous)))
    }

    fun forget(entryId: String): LayoutBook = copy(byWallpaper = byWallpaper - entryId)

    fun nativeWidgets(): Set<NativeWidget> =
        (listOf(default) + byWallpaper.values).flatMapTo(mutableSetOf()) { layouts ->
            layouts.grids.values.flatMap { grid ->
                grid.items.mapNotNull { ((it.item as? HomeItem.Widget)?.kind as? WidgetKind.Native)?.widget }
            }
        }

    fun appWidgetIds(): Set<Int> = default.appWidgetIds() + byWallpaper.values.flatMapTo(mutableSetOf()) { it.appWidgetIds() }
}

/** Every layout with only the launcher's own widgets: another app's widget lives by an id of this phone's host. */
fun LayoutBook.withoutAppWidgets(): LayoutBook {
    val own = NativeWidget.entries.mapTo(mutableSetOf<WidgetKind>()) { WidgetKind.Native(it) }
    return updateAll { layouts -> layouts.updateAll { it.retainWidgets(own) } }
}

/** The ids a change left no layout holding, which the host can have back. */
fun disappearedAppWidgetIds(before: LayoutBook, after: LayoutBook): Set<Int> =
    before.appWidgetIds() - after.appWidgetIds()
