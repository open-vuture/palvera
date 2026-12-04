package com.openvuture.palvera.launcher.palicons

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.util.Log
import androidx.core.graphics.PathParser
import com.openvuture.palvera.launcher.svg.SvgGlyph
import com.openvuture.palvera.launcher.svg.SvgNode
import com.openvuture.palvera.launcher.svg.Transform

/** A black Palicons glyph, placed like a monochrome layer and recoloured by the renderer's filter. */
class GlyphDrawable(private val glyph: SvgGlyph) : Drawable() {

    private class Outline(val path: Path, val filled: Boolean, val stroked: Boolean, val strokeWidth: Float)

    private val outlines: List<Outline> by lazy { buildList { glyph.nodes.forEach { collect(it, Matrix(), this) } } }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    override fun draw(canvas: Canvas) {
        val box = glyph.viewBox
        val visible = bounds.width() * VISIBLE_SHARE_OF_LAYER
        val scale = visible * CANVAS_SHARE / maxOf(box.width, box.height)

        canvas.save()
        canvas.translate(bounds.exactCenterX(), bounds.exactCenterY())
        canvas.scale(scale, scale)
        canvas.translate(-(box.minX + box.width / 2f), -(box.minY + box.height / 2f))
        for (outline in outlines) {
            if (outline.filled) {
                paint.style = Paint.Style.FILL
                canvas.drawPath(outline.path, paint)
            }
            if (outline.stroked) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = outline.strokeWidth
                canvas.drawPath(outline.path, paint)
            }
        }
        canvas.restore()
    }

    private fun collect(node: SvgNode, parent: Matrix, into: MutableList<Outline>) {
        when (node) {
            is SvgNode.Shape -> {
                val path = try {
                    PathParser.createPathFromPathData(node.pathData)
                } catch (e: RuntimeException) {
                    // One unreadable path loses one stroke of the glyph, not the icon.
                    Log.w(TAG, "skipping unreadable path data: ${node.pathData.take(PATH_PREVIEW)}", e)
                    return
                }
                path.fillType = if (node.evenOdd) Path.FillType.EVEN_ODD else Path.FillType.WINDING
                path.transform(parent)
                // The path is pre-transformed, so its stroke must be too: mapRadius is the matrix's mean scale.
                into += Outline(path, node.filled, node.stroked, parent.mapRadius(node.strokeWidth))
            }
            is SvgNode.Group -> {
                val matrix = Matrix(parent)
                // SVG lists steps outermost first, so each one is applied before the next.
                node.transforms.forEach { step ->
                    when (step) {
                        is Transform.Translate -> matrix.preTranslate(step.x, step.y)
                        is Transform.Scale -> matrix.preScale(step.x, step.y)
                        is Transform.Rotate -> matrix.preRotate(step.degrees, step.cx, step.cy)
                    }
                }
                node.children.forEach { collect(it, matrix, into) }
            }
        }
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java", ReplaceWith("PixelFormat.TRANSLUCENT"))
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    private companion object {
        const val TAG = "GlyphDrawable"

        /** An adaptive layer is 108 units, of which the icon shows the middle 72. */
        const val VISIBLE_SHARE_OF_LAYER = 72f / 108f

        /** Share of the visible icon the glyph's whole canvas spans. */
        const val CANVAS_SHARE = 0.85f

        const val PATH_PREVIEW = 40
    }
}
