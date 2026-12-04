package com.openvuture.palvera.launcher.outline

/** Outer and hole edges of a binary mask; ported from Velumeron subject-map.py (after WallpaperFx). */
object Contours {

    /** Clockwise in image coordinates (y down), starting west, as (dy, dx). */
    private val STEP_Y = intArrayOf(0, -1, -1, -1, 0, 1, 1, 1)
    private val STEP_X = intArrayOf(-1, -1, 0, 1, 1, 1, 0, -1)

    fun of(mask: BooleanArray, width: Int, height: Int, minLength: Int, minArea: Int): List<IntArray> {
        require(mask.size == width * height) { "mask must be $width x $height" }
        val found = mutableListOf<IntArray>()
        collect(mask, width, height, eightConnected = true, holes = false, minLength, minArea, found)
        val background = BooleanArray(mask.size) { !mask[it] }
        collect(background, width, height, eightConnected = false, holes = true, minLength, minArea, found)
        return found
    }

    @Suppress("LongParameterList")
    private fun collect(
        cells: BooleanArray,
        width: Int,
        height: Int,
        eightConnected: Boolean,
        holes: Boolean,
        minLength: Int,
        minArea: Int,
        found: MutableList<IntArray>,
    ) {
        val label = IntArray(cells.size)
        val stack = IntArray(cells.size)
        var next = 0
        // Row-major scan: the first cell of a region is its topmost, then leftmost.
        for (start in cells.indices) {
            if (!cells[start] || label[start] != 0) continue
            next++
            var top = 0
            stack[top++] = start
            label[start] = next
            var area = 0
            var touchesBorder = false
            while (top > 0) {
                val at = stack[--top]
                area++
                val x = at % width
                val y = at / width
                if (x == 0 || y == 0 || x == width - 1 || y == height - 1) touchesBorder = true
                for (dy in -1..1) for (dx in -1..1) {
                    if ((dx == 0 && dy == 0) || (!eightConnected && dx != 0 && dy != 0)) continue
                    val nx = x + dx
                    val ny = y + dy
                    if (nx !in 0 until width || ny !in 0 until height) continue
                    val neighbour = ny * width + nx
                    if (cells[neighbour] && label[neighbour] == 0) {
                        label[neighbour] = next
                        stack[top++] = neighbour
                    }
                }
            }
            if (holes && touchesBorder) continue // the outside of the picture, not a hole
            if (area < minArea) continue
            val contour = trace(label, next, start, width, height)
            if (contour.size >= minLength) found += contour
        }
    }

    /** Moore neighbour tracing of the region labelled [id], from its topmost-leftmost cell [start]. */
    private fun trace(label: IntArray, id: Int, start: Int, width: Int, height: Int): IntArray {
        fun inside(y: Int, x: Int) = x in 0 until width && y in 0 until height && label[y * width + x] == id
        val startY = start / width
        val startX = start % width
        var y = startY
        var x = startX
        val points = GrowingInts(start)
        var came = 2 // as if the last step had gone north
        var firstStep = -1
        while (true) {
            var direction = -1
            for (k in 0 until 8) {
                val candidate = (came + 6 + k) % 8
                if (inside(y + STEP_Y[candidate], x + STEP_X[candidate])) {
                    direction = candidate
                    break
                }
            }
            if (direction < 0) return points.toArray() // a single cell
            if (y == startY && x == startX && firstStep >= 0 && direction == firstStep) {
                return points.toArray(points.size - 1)
            }
            if (firstStep < 0) firstStep = direction
            y += STEP_Y[direction]
            x += STEP_X[direction]
            came = direction
            points.add(y * width + x)
        }
    }

    /** An int list without boxing: a long contour as boxed integers was megabytes of garbage. */
    private class GrowingInts(first: Int) {
        private var values = IntArray(INITIAL_CAPACITY)
        var size = 0
            private set

        init {
            add(first)
        }

        fun add(value: Int) {
            if (size == values.size) values = values.copyOf(size * 2)
            values[size++] = value
        }

        fun toArray(count: Int = size): IntArray = values.copyOf(count)
    }

    private const val INITIAL_CAPACITY = 256
}
