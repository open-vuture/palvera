package com.openvuture.palvera.launcher.depth

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorSpace
import com.openvuture.palvera.launcher.outline.TransitionMaps
import java.io.File
import java.io.IOException

/** Outline maps beside the mask; `.center` is written last and stamps them. Read as plain ARGB_8888. */
internal class OutlineMapFiles(private val directory: File) {

    class Stored(val field: Bitmap, val order: Bitmap, val centerX: Float, val centerY: Float) {
        fun recycle() {
            field.recycle()
            order.recycle()
        }
    }

    fun exists(key: String): Boolean = center(key).exists()

    /** The stamp goes first, so a delete stopped halfway leaves no key that looks complete. */
    fun delete(key: String) {
        listOf(center(key), field(key), order(key)).forEach { it.delete() }
    }

    fun write(key: String, maps: TransitionMaps) {
        writePng(maps.field, maps.width, maps.height, field(key))
        writePng(maps.order, maps.width, maps.height, order(key))
        val partial = File(directory, "$key$PARTIAL")
        partial.writeText("${maps.centerX} ${maps.centerY}")
        if (!partial.renameTo(center(key))) throw IOException("could not move ${partial.name} into place")
    }

    fun read(key: String): Stored? {
        val parts = center(key).takeIf { it.exists() }?.readText()?.trim()?.split(" ") ?: return null
        val x = parts.getOrNull(0)?.toFloatOrNull() ?: return null
        val y = parts.getOrNull(1)?.toFloatOrNull() ?: return null
        val options = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB)
            inPremultiplied = false
            inScaled = false
        }
        val fieldMap = BitmapFactory.decodeFile(field(key).path, options) ?: return null
        val orderMap = BitmapFactory.decodeFile(order(key).path, options) ?: run {
            fieldMap.recycle()
            return null
        }
        return Stored(fieldMap, orderMap, x, y)
    }

    private fun writePng(pixels: IntArray, width: Int, height: Int, target: File) {
        val bitmap = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
        val partial = File(directory, "${target.name}$PARTIAL")
        try {
            partial.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
        } finally {
            bitmap.recycle()
        }
        if (!partial.renameTo(target)) throw IOException("could not move ${partial.name} into place")
    }

    private fun field(key: String) = File(directory, "$key$FIELD_SUFFIX")
    private fun order(key: String) = File(directory, "$key$ORDER_SUFFIX")
    private fun center(key: String) = File(directory, "$key$CENTER_SUFFIX")

    companion object {
        const val FIELD_SUFFIX = ".field.png"
        const val ORDER_SUFFIX = ".order.png"
        const val CENTER_SUFFIX = ".center"
        private const val PARTIAL = ".tmp"
        private const val PNG_QUALITY = 100

        /** Whether [name] is one of the three map files of some key, finished or still being written. */
        fun isMapFile(name: String): Boolean {
            val finished = name.removeSuffix(PARTIAL)
            return finished.endsWith(FIELD_SUFFIX) || finished.endsWith(ORDER_SUFFIX) || finished.endsWith(CENTER_SUFFIX)
        }
    }
}
