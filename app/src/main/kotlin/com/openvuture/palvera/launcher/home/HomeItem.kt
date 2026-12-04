package com.openvuture.palvera.launcher.home

import com.openvuture.palvera.data.WidgetKind
import com.openvuture.palvera.data.WidgetLook
import com.openvuture.palvera.data.keepingOldAlignment
import kotlin.math.roundToInt

/** What a grid item is and how many cells it spans; position lives in [GridItem]. */
sealed interface HomeItem {
    val width: Int
    val height: Int

    /** Unique within a grid. */
    val id: String

    /** One line, `|`-separated. Stored, so it may not change without a migration. */
    fun encode(): String

    data class Icon(val componentKey: String) : HomeItem {
        override val width get() = 1
        override val height get() = 1
        override val id get() = "icon:$componentKey"
        override fun encode() = "$ICON|$componentKey"
    }

    data class Widget(
        val kind: WidgetKind,
        override val width: Int,
        override val height: Int,
        /** An app widget's plate. The launcher's own widgets set a background per part in their look. */
        val showBackground: Boolean = true,
        val showBorder: Boolean = true,
        /** How large the widget draws its own artwork, relative to what it would pick itself. */
        val imageScale: Float = DEFAULT_IMAGE_SCALE,
        /** How much of the wallpaper the background lets through: 1 is opaque. */
        val backgroundOpacity: Float = 1f,
        /** A native widget's face, fonts and colours; null for an app widget, which draws itself. */
        val look: WidgetLook? = null,
        /** Drawn half a cell further right or down: set only when a drag snapped it onto a guide line. */
        val halfCellRight: Boolean = false,
        val halfCellDown: Boolean = false,
    ) : HomeItem {
        init {
            require(width in MIN_SPAN..MAX_WIDTH) { "widget width out of range: $width" }
            require(height in MIN_SPAN..MAX_HEIGHT) { "widget height out of range: $height" }
            require(imageScale in MIN_IMAGE_SCALE..MAX_IMAGE_SCALE) { "imageScale out of range: $imageScale" }
            require(backgroundOpacity in MIN_OPACITY..1f) { "backgroundOpacity out of range: $backgroundOpacity" }
        }

        override val id get() = idOf(kind)

        override fun encode() = "$WIDGET|$width,$height,${showBackground.bit},${showBorder.bit}," +
            "${(imageScale * PERCENT).roundToInt()},${(backgroundOpacity * PERCENT).roundToInt()}" +
            // Only when set: builds before half cells read six fields and drop a widget with seven.
            (halfCellRight.bit or (halfCellDown.bit shl 1)).let { if (it == 0) "" else ",$it" } +
            "|${kind.encode()}" + look?.let { "|${it.encode()}" }.orEmpty()

        companion object {
            fun idOf(kind: WidgetKind): String = "widget:${kind.encode()}"

            const val MIN_SPAN = 1
            /** As large as any grid; a grid clamps a widget to itself on the way in. */
            const val MAX_WIDTH = HomeGrid.MAX_SPAN
            const val MAX_HEIGHT = HomeGrid.MAX_SPAN
            const val MIN_IMAGE_SCALE = 0.5f
            const val MAX_IMAGE_SCALE = 2f
            const val DEFAULT_IMAGE_SCALE = 1f
            const val MIN_OPACITY = 0.1f
        }
    }

    companion object {
        private const val ICON = "i"
        private const val WIDGET = "w"
        private const val PERCENT = 100f
        private const val HALF_CELL_FIELDS = 7

        /** Null for an unreadable line, so one bad entry costs one item (the old gap `g` included). */
        fun decode(line: String): HomeItem? {
            // The look field holds no raw `|`: every value in it is URL-encoded.
            val parts = line.split('|', limit = 4)
            return when (parts[0]) {
                ICON -> parts.getOrNull(1)?.takeIf { it.isNotEmpty() }?.let(::Icon)
                WIDGET -> decodeWidget(parts)
                else -> null
            }
        }

        private fun decodeWidget(parts: List<String>): Widget? {
            if (parts.size != 3 && parts.size != 4) return null
            val kind = WidgetKind.decode(parts[2]) ?: return null
            val look = parts.getOrNull(3)?.let { stored -> WidgetLook.decode(stored).keepingOldAlignment(kind, stored) }
            val fields = parts[1].split(',').map { it.toIntOrNull() ?: return null }
            // Older formats: five or six fields, or eight with plate colour and hue.
            if (fields.size !in 5..8) return null
            val (width, height, background, border) = fields
            if (width !in Widget.MIN_SPAN..Widget.MAX_WIDTH || height !in Widget.MIN_SPAN..Widget.MAX_HEIGHT) {
                return null
            }
            val scale = (fields[4] / PERCENT).coerceIn(Widget.MIN_IMAGE_SCALE, Widget.MAX_IMAGE_SCALE)
            if (fields.size == 5) return Widget(kind, width, height, background != 0, border != 0, scale, look = look)
            val halfCells = if (fields.size == HALF_CELL_FIELDS) fields[6] else 0
            return Widget(
                kind, width, height, background != 0, border != 0, scale,
                backgroundOpacity = (fields[5] / PERCENT).coerceIn(Widget.MIN_OPACITY, 1f),
                look = look,
                halfCellRight = halfCells and 1 != 0,
                halfCellDown = halfCells and 2 != 0,
            )
        }

        private val Boolean.bit get() = if (this) 1 else 0
    }
}
