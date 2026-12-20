package com.openvuture.palvera.launcher

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.Log
import androidx.collection.LruCache
import com.openvuture.palvera.data.IconShape
import com.openvuture.palvera.launcher.palicons.GlyphDrawable

/** The colours an icon is drawn with. All three come from the theme, never from a literal. */
data class IconColors(
    val themedTint: Int,
    val themedBackground: Int,
    /** Plate behind artwork that does not fill its own square. */
    val plate: Int,
) {
    /** A transparent themed plate: the Bare look, a glyph with nothing behind it. */
    val isBare: Boolean get() = themedBackground ushr 24 == 0
}

data class IconStyle(
    val shape: IconShape,
    /** The theme's small radius in pixels, which [IconShape.Block] uses at every icon size. */
    val blockRadiusPx: Float,
    val themed: Boolean,
    /** Tint icons with no monochrome and no adaptive layer, from their alpha silhouette. */
    val tintUnthemed: Boolean,
    val colors: IconColors,
)

/** Cuts every icon to one outline and weight, rasterised once per (icon, size, style) and cached. */
class IconRenderer {

    // Rendering runs off the main thread while the grid reads; LruCache is not thread safe alone.
    private val lock = Any()
    private val cache = object : LruCache<String, Bitmap>(CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    /** The finished bitmap if it has already been drawn. Never does work, never blocks. */
    fun cached(key: String, sizePx: Int, style: IconStyle): Bitmap? =
        synchronized(lock) { cache.get(cacheKey(key, sizePx, style)) }

    /** Draws [icon] unless cached. Expensive (legacy icons are rasterised and scanned): call off main. */
    fun render(key: String, icon: Drawable, sizePx: Int, style: IconStyle): Bitmap {
        val cacheKey = cacheKey(key, sizePx, style)
        synchronized(lock) { cache.get(cacheKey) }?.let { return it }

        val rendered = try {
            // Shared drawable and drawing mutates bounds; two threads at two sizes would interleave.
            synchronized(icon) { draw(icon, sizePx, style) }
        } catch (e: Exception) {
            // A vendor drawable that throws must not crash the home screen; an empty icon is the lesser harm.
            Log.w(TAG, "cannot render icon for $key", e)
            Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        }

        synchronized(lock) { cache.put(cacheKey, rendered) }
        return rendered
    }

    fun clear() = synchronized(lock) { cache.evictAll() }

    private fun cacheKey(key: String, sizePx: Int, style: IconStyle) =
        "$key|$sizePx|${style.hashCode()}"

    private fun draw(icon: Drawable, sizePx: Int, style: IconStyle): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val outline = IconShapes.pathFor(
            style.shape,
            RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()),
            style.blockRadiusPx,
        )

        drawContent(canvas, icon, sizePx, outline, style)
        return bitmap
    }

    private fun drawContent(
        canvas: Canvas,
        icon: Drawable,
        sizePx: Int,
        outline: Path,
        style: IconStyle,
    ) {
        // A Palicons glyph has no colours of its own to fall back to: it is always a themed look.
        if (icon is GlyphDrawable) {
            drawThemedLayer(canvas, icon, sizePx, outline, style.colors)
            return
        }
        if (style.themed) {
            val layer = themeableLayerOf(icon)
            if (layer != null) {
                drawThemedLayer(canvas, layer, sizePx, outline, style.colors)
                return
            }
            if (style.tintUnthemed) {
                drawThemedSilhouette(canvas, icon, sizePx, outline, style.colors)
                return
            }
        }

        val adaptive = icon as? AdaptiveIconDrawable
        if (adaptive != null) {
            drawAdaptive(canvas, adaptive, sizePx, outline)
        } else {
            drawLegacy(canvas, icon, sizePx, outline, style)
        }
    }

    /** Draws the adaptive layers under our outline; the platform mask would override the chosen shape. */
    private fun drawAdaptive(canvas: Canvas, icon: AdaptiveIconDrawable, sizePx: Int, outline: Path) {
        canvas.save()
        canvas.clipPath(outline)
        icon.background?.let { drawAtLayerScale(canvas, it, sizePx) }
        icon.foreground?.let { drawAtLayerScale(canvas, it, sizePx) }
        canvas.restore()
    }

    private fun drawThemedLayer(
        canvas: Canvas,
        layer: Drawable,
        sizePx: Int,
        outline: Path,
        colors: IconColors,
    ) {
        val bare = colors.isBare
        if (!bare) fill(canvas, outline, colors.themedBackground)

        canvas.save()
        // With no plate there is no shape to cut to, and the glyph grows into the room the plate left.
        if (bare) {
            canvas.scale(BARE_GROWTH, BARE_GROWTH, sizePx / 2f, sizePx / 2f)
        } else {
            canvas.clipPath(outline)
        }
        // mutate(): the drawable is shared with the app list, a filter on it would tint it everywhere.
        val tinted = layer.mutate()
        tinted.colorFilter = PorterDuffColorFilter(colors.themedTint, PorterDuff.Mode.SRC_IN)
        drawAtLayerScale(canvas, tinted, sizePx)
        tinted.colorFilter = null
        canvas.restore()
    }

    /** Last-resort theming from the icon's alpha; full-bleed artwork becomes a flat accent plate. */
    private fun drawThemedSilhouette(
        canvas: Canvas,
        icon: Drawable,
        sizePx: Int,
        outline: Path,
        colors: IconColors,
    ) {
        val bare = colors.isBare
        if (!bare) fill(canvas, outline, colors.themedBackground)

        val silhouette = icon.mutate()
        silhouette.colorFilter = PorterDuffColorFilter(colors.themedTint, PorterDuff.Mode.SRC_IN)
        val clip = if (bare) fullSquare(sizePx) else outline
        drawScaled(canvas, silhouette, sizePx, clip, measureIconContent(icon), if (bare) SAFE_ZONE * BARE_GROWTH else SAFE_ZONE)
        silhouette.colorFilter = null
    }

    private fun drawLegacy(
        canvas: Canvas,
        icon: Drawable,
        sizePx: Int,
        outline: Path,
        style: IconStyle,
    ) {
        val alpha = probeAlpha(icon)
        val cornerFraction = style.shape.cornerRadiusPx(sizePx.toFloat(), style.blockRadiusPx) / sizePx
        val content = contentOf(alpha)

        // Artwork with a plate of its own is cut by the outline, never set on a second plate.
        coverScale(alpha, PROBE_SIZE) { x, y -> IconGeometry.contains(style.shape, cornerFraction, x, y) }?.let { cover ->
            drawScaled(canvas, icon, sizePx, outline, cover.plate, cover.share)
            return
        }

        if (content == null || content.isFullBleed) {
            canvas.save()
            canvas.clipPath(outline)
            icon.setBounds(0, 0, sizePx, sizePx)
            icon.draw(canvas)
            canvas.restore()
            return
        }

        fill(canvas, outline, style.colors.plate)
        drawScaled(canvas, icon, sizePx, outline, content, SAFE_ZONE)
    }

    private fun drawScaled(
        canvas: Canvas,
        icon: Drawable,
        sizePx: Int,
        outline: Path,
        content: IconContent?,
        share: Float,
    ) {
        canvas.save()
        canvas.clipPath(outline)

        val longestSide = maxOf(content?.width ?: 1f, content?.height ?: 1f)
        val scale = if (longestSide > 0f) share / longestSide else share
        val center = sizePx / 2f

        canvas.translate(center, center)
        canvas.scale(scale, scale)
        canvas.translate(
            -(content?.centerX ?: 0.5f) * sizePx,
            -(content?.centerY ?: 0.5f) * sizePx,
        )

        icon.setBounds(0, 0, sizePx, sizePx)
        icon.draw(canvas)
        canvas.restore()
    }

    /** Adaptive layers are authored at 1.5x with a parallax margin; icon bounds shrink the symbol to 2/3. */
    private fun drawAtLayerScale(canvas: Canvas, layer: Drawable, sizePx: Int) {
        val overscan = (sizePx * LAYER_OVERSCAN).toInt()
        layer.setBounds(-overscan, -overscan, sizePx + overscan, sizePx + overscan)
        layer.draw(canvas)
    }

    private fun fullSquare(sizePx: Int) = Path().apply {
        addRect(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), Path.Direction.CW)
    }

    private fun fill(canvas: Canvas, outline: Path, color: Int) {
        canvas.drawPath(outline, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    }

    /** Monochrome layer first, then the adaptive foreground; null when nothing is separable. */
    private fun themeableLayerOf(icon: Drawable): Drawable? {
        val adaptive = icon as? AdaptiveIconDrawable ?: return null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            adaptive.monochrome?.let { return it }
        }
        return adaptive.foreground
    }

    private companion object {
        const val TAG = "IconRenderer"

        /** Bytes, not entries: an icon grows with density and with the picker's sample size. */
        const val CACHE_BYTES = 16 * 1024 * 1024

        /** `AdaptiveIconDrawable` reserves a quarter of the canvas on each side. */
        const val LAYER_OVERSCAN = 0.25f

        /** A glyph with no plate takes the room the plate left: Bare's glyph is this much larger. */
        const val BARE_GROWTH = 1.3f

        /** Share of the icon that normalised artwork is scaled to fill. */
        const val SAFE_ZONE = 0.68f
    }
}
