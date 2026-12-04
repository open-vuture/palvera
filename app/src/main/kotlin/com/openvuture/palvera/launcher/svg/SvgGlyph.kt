package com.openvuture.palvera.launcher.svg

import androidx.annotation.StringRes
import com.openvuture.palvera.R
import kotlin.math.atan2
import kotlin.math.sqrt

/** Geometry only: colour, gradients, text and images are dropped since glyphs draw in one colour. */
data class SvgGlyph(val viewBox: ViewBox, val nodes: List<SvgNode>) {
    data class ViewBox(val minX: Float, val minY: Float, val width: Float, val height: Float)
}

sealed interface SvgNode {
    /** One transform step of a group, in the order SVG lists them (the last applies first). */
    data class Group(val transforms: List<Transform>, val children: List<SvgNode>) : SvgNode

    data class Shape(
        /** Path data in SVG syntax; the basic shapes are converted to it. */
        val pathData: String,
        val filled: Boolean,
        val stroked: Boolean,
        val strokeWidth: Float,
        val evenOdd: Boolean,
    ) : SvgNode
}

sealed interface Transform {
    data class Translate(val x: Float, val y: Float) : Transform
    data class Scale(val x: Float, val y: Float) : Transform

    /** Degrees around ([cx], [cy]). */
    data class Rotate(val degrees: Float, val cx: Float, val cy: Float) : Transform
}

class SvgParseException(@StringRes val reason: Int, vararg val reasonArgs: Any) :
    Exception("not a usable SVG glyph (reason $reason)")

/** Tag scanner, not XmlPullParser, so it runs in JVM unit tests; throws SvgParseException. */
fun parseSvgGlyph(svg: String): SvgGlyph {
    if (svg.length > MAX_CHARS) throw SvgParseException(R.string.menu_svg_too_large, MAX_CHARS / 1024)
    val tags = scanTags(svg)
    val root = tags.firstOrNull { it.name == "svg" && !it.closing }
        ?: throw SvgParseException(R.string.menu_svg_no_svg_element)
    val rootAttributes = attributesOf(root.attributes)
    val viewBox = viewBoxOf(rootAttributes)
        ?: throw SvgParseException(R.string.menu_svg_no_size)

    // Each open element pushes the paint it passes on; the root's is the bottom of the stack.
    val stack = ArrayDeque<Frame>()
    stack.addLast(Frame(Paint.DEFAULT.inherit(rootAttributes), mutableListOf(), emptyList()))
    // Shapes inside <defs>, <clipPath> and the like are references, not drawing.
    var hiddenDepth = 0
    var nodeCount = 0
    for (tag in tags.dropWhile { it !== root }.drop(1)) {
        val closing = tag.closing
        val name = tag.name
        val selfClosing = tag.selfClosing
        val attributes = attributesOf(tag.attributes)
        // An icon is a few dozen elements; a file built to exhaust the stack or the heap is not one.
        if (stack.size > MAX_DEPTH) throw SvgParseException(R.string.menu_svg_too_deep)
        if (++nodeCount > MAX_NODES) throw SvgParseException(R.string.menu_svg_too_many_elements)
        if (name in NOT_DRAWN) {
            if (closing) hiddenDepth = (hiddenDepth - 1).coerceAtLeast(0) else if (!selfClosing) hiddenDepth++
            continue
        }
        if (hiddenDepth > 0) continue
        when {
            closing && name == "g" && stack.size > 1 -> {
                val frame = stack.removeLast()
                stack.last().children += SvgNode.Group(frame.transforms, frame.children)
            }
            closing -> Unit
            name == "g" && !selfClosing -> stack.addLast(
                Frame(stack.last().paint.inherit(attributes), mutableListOf(), transformsOf(attributes["transform"])),
            )
            else -> shapeOf(name, attributes, stack.last().paint)?.let { shape ->
                val transforms = transformsOf(attributes["transform"])
                stack.last().children += if (transforms.isEmpty()) shape else SvgNode.Group(transforms, listOf(shape))
            }
        }
    }
    // An unclosed group still counts: browsers draw it, so a sloppy file should work here too.
    while (stack.size > 1) {
        val frame = stack.removeLast()
        stack.last().children += SvgNode.Group(frame.transforms, frame.children)
    }

    val nodes = stack.single().children
    if (nodes.none { it.hasShape() }) {
        throw SvgParseException(R.string.menu_svg_no_shapes)
    }
    return SvgGlyph(viewBox, nodes)
}

/** One tag as the scanner found it; [attributes] is the raw text between the name and the end. */
private class Tag(val name: String, val closing: Boolean, val selfClosing: Boolean, val attributes: String)

/** indexOf scan, not a regex: an unterminated tag made regex backtracking take minutes. */
private fun scanTags(svg: String): List<Tag> {
    val tags = mutableListOf<Tag>()
    var at = 0
    while (true) {
        val open = svg.indexOf('<', at)
        if (open < 0 || open + 1 >= svg.length) break
        when {
            svg.startsWith("<!--", open) -> {
                val end = svg.indexOf("-->", open + 4)
                if (end < 0) break
                at = end + 3
            }
            svg[open + 1] == '!' || svg[open + 1] == '?' -> {
                val end = svg.indexOf('>', open)
                if (end < 0) break
                at = end + 1
            }
            else -> {
                val end = svg.indexOf('>', open)
                if (end < 0) break
                parseTag(svg.substring(open + 1, end))?.let(tags::add)
                at = end + 1
            }
        }
    }
    return tags
}

private fun parseTag(text: String): Tag? {
    val closing = text.startsWith('/')
    val body = text.removePrefix("/").trimEnd()
    val selfClosing = body.endsWith('/')
    val inner = body.removeSuffix("/")
    val nameEnd = inner.indexOfFirst { it.isWhitespace() }.let { if (it < 0) inner.length else it }
    val name = inner.substring(0, nameEnd)
    if (name.isEmpty() || !name[0].isLetter()) return null
    return Tag(name, closing, selfClosing, inner.substring(nameEnd))
}

private data class Frame(val paint: Paint, val children: MutableList<SvgNode>, val transforms: List<Transform>)

/** What an element inherits from its parents: whether to fill, whether to stroke, and how wide. */
private data class Paint(val fill: Boolean, val stroke: Boolean, val strokeWidth: Float, val evenOdd: Boolean) {
    fun inherit(attributes: Map<String, String>): Paint {
        val style = styleOf(attributes["style"])
        fun value(name: String) = style[name] ?: attributes[name]
        return Paint(
            fill = value("fill")?.let { it != "none" } ?: fill,
            stroke = value("stroke")?.let { it != "none" } ?: stroke,
            strokeWidth = value("stroke-width")?.let(::numberOf) ?: strokeWidth,
            evenOdd = value("fill-rule")?.let { it == "evenodd" } ?: evenOdd,
        )
    }

    companion object {
        /** SVG's own defaults: filled black, no stroke, a stroke one unit wide. */
        val DEFAULT = Paint(fill = true, stroke = false, strokeWidth = 1f, evenOdd = false)
    }
}

private fun SvgNode.hasShape(): Boolean = when (this) {
    is SvgNode.Shape -> filled || stroked
    is SvgNode.Group -> children.any { it.hasShape() }
}

private fun shapeOf(name: String, attributes: Map<String, String>, inherited: Paint): SvgNode.Shape? {
    val paint = inherited.inherit(attributes)
    fun number(key: String) = attributes[key]?.let(::numberOf) ?: 0f
    val data = when (name) {
        "path" -> attributes["d"]?.takeIf { it.isNotBlank() }
        "rect" -> rectPath(number("x"), number("y"), number("width"), number("height"), number("rx"), number("ry"))
        "circle" -> ellipsePath(number("cx"), number("cy"), number("r"), number("r"))
        "ellipse" -> ellipsePath(number("cx"), number("cy"), number("rx"), number("ry"))
        "line" -> "M${number("x1")},${number("y1")} L${number("x2")},${number("y2")}"
        "polyline" -> attributes["points"]?.let { pointsPath(it, close = false) }
        "polygon" -> attributes["points"]?.let { pointsPath(it, close = true) }
        else -> null
    } ?: return null
    return SvgNode.Shape(data, paint.fill, paint.stroke, paint.strokeWidth, paint.evenOdd)
}

private fun rectPath(x: Float, y: Float, width: Float, height: Float, rx: Float, ry: Float): String? {
    if (width <= 0f || height <= 0f) return null
    // SVG: a missing radius takes the other one's value; both are capped at half the side.
    val cornerX = (if (rx > 0f) rx else ry).coerceAtMost(width / 2f)
    val cornerY = (if (ry > 0f) ry else rx).coerceAtMost(height / 2f)
    if (cornerX <= 0f) return "M$x,$y h$width v$height h${-width} Z"
    return "M${x + cornerX},$y h${width - 2 * cornerX} a$cornerX,$cornerY 0 0 1 $cornerX,$cornerY " +
        "v${height - 2 * cornerY} a$cornerX,$cornerY 0 0 1 ${-cornerX},$cornerY " +
        "h${-(width - 2 * cornerX)} a$cornerX,$cornerY 0 0 1 ${-cornerX},${-cornerY} " +
        "v${-(height - 2 * cornerY)} a$cornerX,$cornerY 0 0 1 $cornerX,${-cornerY} Z"
}

private fun ellipsePath(cx: Float, cy: Float, rx: Float, ry: Float): String? {
    if (rx <= 0f || ry <= 0f) return null
    return "M${cx - rx},$cy a$rx,$ry 0 1 0 ${2 * rx},0 a$rx,$ry 0 1 0 ${-2 * rx},0 Z"
}

private fun pointsPath(points: String, close: Boolean): String? {
    val numbers = NUMBER.findAll(points).map { it.value.toFloat() }.toList()
    if (numbers.size < 4) return null
    val pairs = numbers.chunked(2).filter { it.size == 2 }
    val path = pairs.mapIndexed { i, (x, y) -> "${if (i == 0) "M" else "L"}$x,$y" }.joinToString(" ")
    return if (close) "$path Z" else path
}

private fun viewBoxOf(attributes: Map<String, String>): SvgGlyph.ViewBox? {
    attributes["viewBox"]?.let { box ->
        val numbers = NUMBER.findAll(box).map { it.value.toFloat() }.toList()
        if (numbers.size == 4 && numbers[2] > 0f && numbers[3] > 0f) {
            return SvgGlyph.ViewBox(numbers[0], numbers[1], numbers[2], numbers[3])
        }
    }
    val width = attributes["width"]?.let(::numberOf) ?: return null
    val height = attributes["height"]?.let(::numberOf) ?: return null
    return if (width > 0f && height > 0f) SvgGlyph.ViewBox(0f, 0f, width, height) else null
}

/** The transform list of one element. Skews have no glyph-sized use and are left out. */
internal fun transformsOf(transform: String?): List<Transform> {
    if (transform.isNullOrBlank()) return emptyList()
    return TRANSFORM.findAll(transform).flatMap { match ->
        val values = NUMBER.findAll(match.groupValues[2]).map { it.value.toFloat() }.toList()
        when (match.groupValues[1]) {
            "translate" -> listOf(Transform.Translate(values.getOrElse(0) { 0f }, values.getOrElse(1) { 0f }))
            "scale" -> values.firstOrNull()?.let { x -> listOf(Transform.Scale(x, values.getOrElse(1) { x })) }.orEmpty()
            "rotate" -> values.firstOrNull()
                ?.let { listOf(Transform.Rotate(it, values.getOrElse(1) { 0f }, values.getOrElse(2) { 0f })) }
                .orEmpty()
            "matrix" -> if (values.size == 6) matrixSteps(values) else emptyList()
            else -> emptyList()
        }
    }.toList()
}

/** A matrix without skew, split into the translate, rotate and scale it is made of. */
private fun matrixSteps(m: List<Float>): List<Transform> {
    val (a, b, c, d, e) = m
    val f = m[5]
    val scaleX = sqrt(a * a + b * b)
    if (scaleX == 0f) return emptyList()
    val scaleY = (a * d - b * c) / scaleX
    val degrees = Math.toDegrees(atan2(b, a).toDouble()).toFloat()
    return listOf(Transform.Translate(e, f), Transform.Rotate(degrees, 0f, 0f), Transform.Scale(scaleX, scaleY))
}

private fun attributesOf(text: String): Map<String, String> =
    ATTRIBUTE.findAll(text).associate { it.groupValues[1] to (it.groupValues[2].ifEmpty { it.groupValues[3] }) }

private fun styleOf(style: String?): Map<String, String> =
    style.orEmpty().split(';').mapNotNull { declaration ->
        val parts = declaration.split(':', limit = 2)
        if (parts.size == 2) parts[0].trim() to parts[1].trim() else null
    }.toMap()

/** "24", "24px", "1.5em" - the unit is dropped; a glyph is scaled to its button anyway. */
private fun numberOf(text: String): Float? = NUMBER.find(text)?.value?.toFloatOrNull()

private val NOT_DRAWN = setOf("defs", "clipPath", "mask", "symbol", "pattern", "marker", "linearGradient", "radialGradient")
/** The limits that keep a hostile file from becoming a crash or a hang. */
private const val MAX_CHARS = 256 * 1024
private const val MAX_DEPTH = 32
private const val MAX_NODES = 2000
private val ATTRIBUTE = Regex("([A-Za-z_:][\\w:.-]*)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')")
private val TRANSFORM = Regex("(translate|scale|rotate|matrix|skewX|skewY)\\s*\\(([^)]*)\\)")
private val NUMBER = Regex("-?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?")
