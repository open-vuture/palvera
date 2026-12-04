package com.openvuture.palvera.ui.menu

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.launcher.svg.SvgGlyph
import com.openvuture.palvera.launcher.svg.SvgNode
import com.openvuture.palvera.launcher.svg.Transform

/** Imported SVG painted black and tinted at draw time; one group per SVG transform step. */
fun SvgGlyph.toImageVector(): ImageVector {
    val builder = ImageVector.Builder(
        name = "Own glyph",
        defaultWidth = GLYPH_DP.dp,
        defaultHeight = GLYPH_DP.dp,
        viewportWidth = viewBox.width,
        viewportHeight = viewBox.height,
    )
    // The view box's origin moves to the vector's, so an offset box draws where it should.
    builder.addGroup(translationX = -viewBox.minX, translationY = -viewBox.minY)
    nodes.forEach { builder.add(it) }
    builder.clearGroup()
    return builder.build()
}

/** Null when Compose's PathParser rejects a path, so a broken file cannot crash the home screen. */
fun SvgGlyph.toImageVectorOrNull(): ImageVector? = try {
    toImageVector()
} catch (e: IllegalArgumentException) {
    null
} catch (e: IllegalStateException) {
    null
} catch (e: NumberFormatException) {
    null
} catch (e: IndexOutOfBoundsException) {
    null
}

private fun ImageVector.Builder.add(node: SvgNode) {
    when (node) {
        is SvgNode.Shape -> addPath(
            pathData = PathParser().parsePathString(node.pathData).toNodes(),
            pathFillType = if (node.evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
            fill = if (node.filled) SolidColor(Color.Black) else null,
            stroke = if (node.stroked) SolidColor(Color.Black) else null,
            strokeLineWidth = node.strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        is SvgNode.Group -> {
            node.transforms.forEach { addStep(it) }
            node.children.forEach { add(it) }
            repeat(node.transforms.size) { clearGroup() }
        }
    }
}

private fun ImageVector.Builder.addStep(step: Transform) {
    when (step) {
        is Transform.Translate -> addGroup(translationX = step.x, translationY = step.y)
        is Transform.Scale -> addGroup(scaleX = step.x, scaleY = step.y)
        is Transform.Rotate -> addGroup(rotate = step.degrees, pivotX = step.cx, pivotY = step.cy)
    }
}

private const val GLYPH_DP = 24
