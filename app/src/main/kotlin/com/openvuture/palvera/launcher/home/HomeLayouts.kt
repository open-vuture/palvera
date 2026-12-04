package com.openvuture.palvera.launcher.home

/** An unedited shape shows the nearest shape's grid as a seed, stored on its first edit. */
data class HomeLayouts(val grids: Map<ScreenForm, HomeGrid> = emptyMap()) {

    fun activeFor(form: ScreenForm): HomeGrid = grids[form] ?: seedFor(form)

    /** Null when [transform] refused, so a failed edit never stores a seed either. */
    fun edit(form: ScreenForm, transform: (HomeGrid) -> HomeGrid?): HomeLayouts? =
        transform(activeFor(form))?.let { copy(grids = grids + (form to it)) }

    /** For what is true everywhere: a widget removed or restyled. Seeds follow by themselves. */
    fun updateAll(transform: (HomeGrid) -> HomeGrid): HomeLayouts =
        copy(grids = grids.mapValues { (_, grid) -> transform(grid) })

    /** Stores the seed of every shape that shows [form]'s grid as its own, before [form] changes. */
    fun storingFollowersOf(form: ScreenForm): HomeLayouts {
        if (form !in grids) return this
        val followers = ScreenForm.entries.filter { it !in grids && it.seedSources().firstOrNull { source -> source in grids } == form }
        return if (followers.isEmpty()) this else copy(grids = grids + followers.associateWith(::activeFor))
    }

    /** Stores the old-rule seeds so the portrait/landscape split changes nothing users see. */
    fun withFormerSeedsStored(): HomeLayouts {
        if (grids.isEmpty()) return this
        // Only where the rules differ, so other shapes keep following their source.
        val stored = ScreenForm.entries.filter { it !in grids }.mapNotNull { form ->
            val former = seedFrom(form.formerCrossSources()) ?: return@mapNotNull null
            if (former == seedFrom(form.seedSources())) null else form to former
        }
        return if (stored.isEmpty()) this else copy(grids = grids + stored)
    }

    private fun seedFor(form: ScreenForm): HomeGrid = seedFrom(form.seedSources()) ?: EMPTY

    private fun seedFrom(sources: List<ScreenForm>): HomeGrid? = sources.firstNotNullOfOrNull { grids[it] }

    private companion object {
        /** Nothing placed yet. Its raster does not matter: the board scales it onto its own. */
        val EMPTY = HomeGrid(HomeGrid.MIN_SPAN, HomeGrid.MIN_SPAN)
    }
}

/** Home holds widgets only; see homeIconsToFavouritesMigration. */
fun HomeLayouts.extractIcons(): Pair<List<String>, HomeLayouts> {
    val order = listOf(ScreenForm.NarrowPortrait) + ScreenForm.entries.filter { it != ScreenForm.NarrowPortrait }
    val icons = order.flatMap { form ->
        grids[form]?.items.orEmpty()
            .filter { it.item is HomeItem.Icon }
            .sortedWith(compareBy({ it.y }, { it.x }))
            .map { (it.item as HomeItem.Icon).componentKey }
    }.distinct()
    val cleaned = copy(grids = grids.mapValues { (form, grid) -> grid.withoutIcons(form) })
    return icons to cleaned
}

/** Drops the rows that only existed to keep icons, which would otherwise stay empty forever. */
private fun HomeGrid.withoutIcons(form: ScreenForm): HomeGrid {
    val rest = items.filterNot { it.item is HomeItem.Icon }
    if (rest.size == items.size) return this
    // Only layouts of the quarter-cell builds still hold icons, so the rows are in quarters.
    val needed = maxOf(form.legacyRows * HomeGrid.LEGACY_SUBDIVISION, rest.maxOfOrNull { it.y + it.item.height } ?: 0)
    return copy(rows = minOf(rows, needed), items = rest)
}
