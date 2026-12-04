package com.openvuture.palvera.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import com.openvuture.palvera.R
import com.openvuture.palvera.data.DrawerSettings
import com.openvuture.palvera.data.IconShape
import com.openvuture.palvera.data.IconStyleChoice
import com.openvuture.palvera.data.Settings
import com.openvuture.palvera.launcher.AppRepository
import com.openvuture.palvera.launcher.IconColors
import com.openvuture.palvera.launcher.IconPack
import com.openvuture.palvera.launcher.IconPackRepository
import com.openvuture.palvera.launcher.IconRenderer
import com.openvuture.palvera.launcher.IconSource
import com.openvuture.palvera.launcher.IconStyle
import com.openvuture.palvera.launcher.InstalledApp
import com.openvuture.palvera.launcher.palicons.PaliconsPack
import com.openvuture.palvera.ui.onboarding.IconLook
import com.openvuture.palvera.ui.theme.IconPalette
import com.openvuture.palvera.ui.theme.Radius
import com.openvuture.palvera.ui.theme.iconColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Reads the user's choices from snapshot at the moment it draws. */
class IconController(
    private val context: Context,
    private val apps: AppRepository,
    private val scope: CoroutineScope,
    private val snapshot: () -> PalveraUiState,
    private val appFor: (String) -> InstalledApp?,
    private val updateSettings: ((Settings) -> Settings) -> Unit,
    private val report: (String) -> Unit,
) {
    private val iconPacks = IconPackRepository(context)

    private val iconRenderer = IconRenderer()

    fun clearCache() = iconRenderer.clear()

    /** The icon if it has already been drawn. A map lookup, safe on the frame path. */
    fun cachedIcon(componentKey: String, sizePx: Int, colors: IconColors): Bitmap? =
        iconRenderer.cached(cacheKeyFor(componentKey), sizePx, iconStyleFor(componentKey, colors))

    /** Expensive on a cache miss: call off the main thread. */
    fun renderIcon(componentKey: String, sizePx: Int, colors: IconColors): Bitmap? {
        val drawable = drawableFor(componentKey, sizePx) ?: return null
        return iconRenderer.render(cacheKeyFor(componentKey), drawable, sizePx, iconStyleFor(componentKey, colors))
    }

    /** Null without Palicon or monochrome layer: a flattened coloured icon is no line glyph. */
    fun renderGlyph(componentKey: String, sizePx: Int, filled: Boolean): Bitmap? {
        val key = glyphCacheKey(componentKey, filled)
        val style = glyphStyle()
        // Checked before resolving: resolving a Palicon parses its SVG.
        iconRenderer.cached(key, sizePx, style)?.let { return it }
        val glyph = if (filled) filledDrawableFor(componentKey, sizePx) else glyphDrawableFor(componentKey, sizePx)
        // Nothing to fill without a separable symbol: the outline stands in rather than a flat plate.
        if (glyph == null) return if (filled) renderGlyph(componentKey, sizePx, filled = false) else null
        return iconRenderer.render(key, glyph, sizePx, style)
    }

    /** [renderGlyph]'s result if it has already been drawn. A map lookup, safe on the frame path. */
    fun cachedGlyph(componentKey: String, sizePx: Int, filled: Boolean): Bitmap? =
        iconRenderer.cached(glyphCacheKey(componentKey, filled), sizePx, glyphStyle())

    /** Only adaptive icons have a symbol apart from the plate; anything else would be a flat plate. */
    private fun filledDrawableFor(componentKey: String, sizePx: Int): Drawable? {
        val source = IconSource.decode(snapshot().customizations[componentKey]?.borrowedIconFrom)
        val icon = if (source is IconSource.PackDrawable) {
            iconPacks.drawable(source.packPackage, source.drawableName, sizePx)
        } else {
            appFor((source as? IconSource.BorrowedApp)?.componentKey ?: componentKey)?.let(apps::iconFor)
        }
        return icon?.takeIf { it is AdaptiveIconDrawable }
    }

    /** Follows the user's per-app icon choice like [drawableFor]: a picked Palicon, or the borrowed app's glyph. */
    private fun glyphDrawableFor(componentKey: String, sizePx: Int): Drawable? {
        val source = IconSource.decode(snapshot().customizations[componentKey]?.borrowedIconFrom)
        if (source is IconSource.PackDrawable && source.packPackage == PaliconsPack.PACKAGE) {
            iconPacks.drawable(source.packPackage, source.drawableName, sizePx)?.let { return it }
        }
        val app = appFor((source as? IconSource.BorrowedApp)?.componentKey ?: componentKey) ?: return null
        return iconPacks.drawableFor(PaliconsPack.PACKAGE, app.componentKey, sizePx)
            ?: apps.iconFor(app)?.takeIf(::hasMonochrome)
    }

    /** Filed under its source, like [cacheKeyFor], so a changed per-app choice is drawn anew. */
    private fun glyphCacheKey(componentKey: String, filled: Boolean): String =
        (if (filled) "filled|" else "glyph|") + (snapshot().customizations[componentKey]?.borrowedIconFrom ?: componentKey)

    /** One style for both: the cache key tells outline and filled apart. */
    private fun glyphStyle(): IconStyle = iconStyle(GLYPH_COLORS).copy(themed = true, tintUnthemed = false)

    private fun hasMonochrome(icon: Drawable): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && (icon as? AdaptiveIconDrawable)?.monochrome != null

    /** Lawnicons has no Palvera glyph, so its own monochrome layer stands in. */
    private fun iconStyleFor(componentKey: String, colors: IconColors): IconStyle {
        val style = iconStyle(colors)
        val state = snapshot()
        val ownIconUnderPalicons = state.settings.appearance.iconPack == PaliconsPack.PACKAGE &&
            state.customizations[componentKey]?.borrowedIconFrom == null &&
            isPalvera(componentKey.substringBefore('/'))
        return if (ownIconUnderPalicons) style.copy(themed = true) else style
    }

    /** Per-app choice, then the chosen icon pack, then the app's own icon. */
    private fun drawableFor(componentKey: String, sizePx: Int): Drawable? {
        val state = snapshot()

        when (val source = IconSource.decode(state.customizations[componentKey]?.borrowedIconFrom)) {
            is IconSource.PackDrawable ->
                iconPacks.drawable(source.packPackage, source.drawableName, sizePx)
                    ?.let { return it }

            is IconSource.BorrowedApp ->
                appFor(source.componentKey)?.let { borrowed -> return ownIcon(borrowed, sizePx) }

            null -> Unit
        }

        return appFor(componentKey)?.let { ownIcon(it, sizePx) }
    }

    /** The pack's version of this app's icon, or the app's own. */
    private fun ownIcon(app: InstalledApp, sizePx: Int): Drawable? {
        val pack = snapshot().settings.appearance.iconPack
        if (pack != null) {
            iconPacks.drawableFor(pack, app.componentKey, sizePx)?.let { return it }
        }
        return apps.iconFor(app)
    }

    /** Keyed by source, not app, so a pack or per-app change never returns the old bitmap. */
    private fun cacheKeyFor(componentKey: String): String {
        val custom = snapshot().customizations[componentKey]?.borrowedIconFrom
        val pack = snapshot().settings.appearance.iconPack.orEmpty()
        return custom ?: "$pack|$componentKey"
    }

    private fun iconStyle(colors: IconColors): IconStyle {
        val appearance = snapshot().settings.appearance
        return IconStyle(
            shape = appearance.iconShape,
            blockRadiusPx = Radius.small.value * context.resources.displayMetrics.density,
            themed = appearance.themedIcons,
            tintUnthemed = appearance.tintUnthemedIcons,
            colors = colors,
        )
    }

    /** Clears the whole rendered cache: every icon is about to come from elsewhere. */
    fun setIconPack(packPackage: String?) {
        iconRenderer.clear()
        updateSettings { it.copy(appearance = it.appearance.copy(iconPack = packPackage)) }
        report(context.getString(if (packPackage == null) R.string.settings_icon_pack_cleared else R.string.settings_icon_pack_applied))

        // Preload the pack filter (seconds of XML) before an icon-drawing thread has to.
        packPackage?.let {
            scope.launch(Dispatchers.Default) { iconPacks.prepare(it) }
        }
    }

    /** Every icon pack installed on the device. An IPC per pack: ask off the main thread. */
    fun iconPacks(): List<IconPack> = iconPacks.installed()

    /** The first start's icon choice as it stands: Palicons, or anything else read as the apps' own. */
    fun iconLook(): IconLook =
        if (snapshot().settings.appearance.iconPack == PaliconsPack.PACKAGE) IconLook.Palicons else IconLook.Own

    /** The look already set writes nothing, so a rerun first start keeps other setups. */
    fun setIconLook(look: IconLook) {
        if (look == iconLook()) return
        val palicons = look == IconLook.Palicons
        updateSettings {
            it.copy(appearance = it.appearance.copy(iconPack = PaliconsPack.PACKAGE.takeIf { palicons }, themedIcons = palicons))
        }
        if (palicons) scope.launch(Dispatchers.Default) { iconPacks.prepare(PaliconsPack.PACKAGE) }
    }

    /** A few apps drawn the way [look] would draw them. Not for the main thread. */
    fun iconLookSamples(look: IconLook, sizePx: Int): List<Bitmap> = when (look) {
        IconLook.Palicons -> iconPackSamples(PaliconsPack.PACKAGE, sizePx, themed = true)
        IconLook.Own -> iconPackSamples(null, sizePx, themed = false)
    }

    /** Skips apps the pack has no icon for; reads the pack filter, so not on the main thread. */
    fun iconPackSamples(
        packPackage: String?,
        sizePx: Int,
        count: Int = ICON_PACK_SAMPLES,
        themed: Boolean? = null,
    ): List<Bitmap> {
        val colors = currentIconColors ?: return emptyList()
        val state = snapshot()
        // The first start shows a look that is not saved yet, so it may override the themed switch.
        val style = iconStyle(colors).let { style -> themed?.let { style.copy(themed = it) } ?: style }
        val candidates = (state.settings.menu.favourites.mapNotNull(appFor) + state.visibleApps.map { it.app })
            .distinctBy { it.componentKey }
        return candidates.asSequence().mapNotNull { app ->
            val drawable = if (packPackage == null) {
                apps.iconFor(app)
            } else {
                iconPacks.drawableFor(packPackage, app.componentKey, sizePx)
            } ?: return@mapNotNull null
            iconRenderer.render("sample:${packPackage.orEmpty()}:${style.themed}:${colors.hashCode()}|${app.componentKey}", drawable, sizePx, style)
        }.take(count).toList()
    }

    /** Favourites first, so the preview shows the user's own screen. */
    fun previewApps(count: Int = PREVIEW_APPS): List<InstalledApp> {
        val state = snapshot()
        return (state.settings.menu.favourites.mapNotNull(appFor) + state.visibleApps.map { it.app })
            .distinctBy { it.componentKey }
            .take(count)
    }

    /** Not for the main thread. */
    fun iconSampleWith(shape: IconShape, sizePx: Int): Bitmap? {
        val colors = currentIconColors ?: return null
        return renderFirstPreviewApp("shape", sizePx, iconStyle(colors).copy(shape = shape))
    }

    /** The same, themed in [choice] whether or not themed icons are on: one tile of the style strip. */
    fun iconSampleWith(choice: IconStyleChoice, sizePx: Int): Bitmap? {
        val palette = currentIconPalette ?: return null
        val style = iconStyle(palette.iconColors(choice)).copy(themed = true)
        return renderFirstPreviewApp("style", sizePx, style)
    }

    private fun renderFirstPreviewApp(tag: String, sizePx: Int, style: IconStyle): Bitmap? {
        val app = previewApps(1).firstOrNull() ?: return null
        val drawable = drawableFor(app.componentKey, sizePx) ?: return null
        return iconRenderer.render("$tag:${cacheKeyFor(app.componentKey)}", drawable, sizePx, style)
    }

    /** Everything one pack draws, including the icons that belong to no app. */
    fun iconPackCatalogue(packPackage: String): List<String> = iconPacks.catalogue(packPackage)

    fun iconPackDrawable(packPackage: String, drawableName: String, sizePx: Int): Bitmap? {
        val drawable = iconPacks.drawable(packPackage, drawableName, sizePx) ?: return null
        return iconRenderer.render(
            "pack:$packPackage/$drawableName",
            drawable,
            sizePx,
            iconStyle(currentIconColors ?: return null),
        )
    }

    /** Kept so a picker draws pack artwork as it will look on the home screen. */
    var currentIconColors: IconColors?
        get() = iconColorsState.value
        set(value) {
            iconColorsState.value = value
        }
    private val iconColorsState = MutableStateFlow<IconColors?>(null)

    /** [currentIconColors] as it changes, so a sample drawn in the old theme's colours is drawn again. */
    val iconColors: StateFlow<IconColors?> = iconColorsState.asStateFlow()

    /** Every look's colours, so a preview can draw a themed style that is not chosen yet. */
    var currentIconPalette: IconPalette? = null
}

/** A glyph alone: black ink, no plate, for the caller to tint. */
private val GLYPH_COLORS = IconColors(themedTint = Color.BLACK, themedBackground = Color.TRANSPARENT, plate = Color.TRANSPARENT)

private const val ICON_PACK_SAMPLES = 4

/** The release id; debug builds add a suffix to it, and both are Palvera. */
private const val PALVERA_PACKAGE = "com.openvuture.palvera"

private fun isPalvera(packageName: String) =
    packageName == PALVERA_PACKAGE || packageName == "$PALVERA_PACKAGE.debug"

/** The preview counts columns as held, about twice the upright count on a tablet sideways. */
private const val PREVIEW_APPS = DrawerSettings.MAX_COLUMNS * 2
