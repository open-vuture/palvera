package com.openvuture.palvera.data

import androidx.annotation.StringRes
import com.openvuture.palvera.R

/** [id] is a copied file: the photo picker grant is not persistable across restarts. */
data class WallpaperEntry(
    val id: String,
    val fit: WallpaperFit = WallpaperFit.Fill,
    /** On top of the fit, so a picture can be pushed in closer than filling requires. */
    val zoom: Float = DEFAULT_ZOOM,
    /** Where the visible window sits inside the overflow, from -1 to 1. 0 is centred. */
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    /** Whether the depth effect cuts this picture out; the switch in [WallpaperSettings] is the master. */
    val depth: Boolean = true,
    /** The orientation whose wall it is for; each orientation has its own library and choice. */
    val orientation: WallpaperOrientation = WallpaperOrientation.Portrait,
    val kind: WallpaperKind = WallpaperKind.Static,
    /** Overall colour for sorting the picker; null until measured. */
    val tone: Int? = null,
) {
    val isVideo: Boolean get() = kind == WallpaperKind.Live

    init {
        require(zoom in MIN_ZOOM..MAX_ZOOM) { "zoom out of range: $zoom" }
        require(offsetX in -1f..1f) { "offsetX out of range: $offsetX" }
        require(offsetY in -1f..1f) { "offsetY out of range: $offsetY" }
        require(id.isNotBlank() && SEPARATORS.none { it in id }) { "unusable picture id: $id" }
    }

    /** `position|id@fit,zoom,offsetX,offsetY,depth,orientation,kind,tone`; floats as percent. */
    fun encode(position: Int): String = "$position$POSITION_SEPARATOR$id$ID_SEPARATOR" +
        "${fit.name},${(zoom * PERCENT).toInt()}," +
        "${(offsetX * PERCENT).toInt()},${(offsetY * PERCENT).toInt()},${if (depth) 1 else 0}," +
        "${orientation.name},${kind.name},${tone?.let { Integer.toHexString(it) }.orEmpty()}"

    companion object {
        const val MIN_ZOOM = 1f
        const val MAX_ZOOM = 3f
        const val DEFAULT_ZOOM = 1f

        /** Every entry's still lies at `<id>.jpg` in the wallpapers directory; a video's own file beside it. */
        const val STILL_EXTENSION = ".jpg"
        val VIDEO_EXTENSIONS = listOf("mp4", "webm")

        fun decodePositioned(stored: String): Pair<Int, WallpaperEntry>? {
            val bar = stored.indexOf(POSITION_SEPARATOR)
            if (bar <= 0) return null

            val position = stored.substring(0, bar).toIntOrNull() ?: return null
            val rest = stored.substring(bar + 1)

            val at = rest.lastIndexOf(ID_SEPARATOR)
            if (at <= 0) return null

            val id = rest.substring(0, at)
            val fields = rest.substring(at + 1).split(',')
            // Shorter field counts are older formats and still decode.
            if (fields.size !in MIN_FIELD_COUNT..FIELD_COUNT) return null

            val fit = WallpaperFit.entries.firstOrNull { it.name == fields[0] } ?: return null
            val zoom = fields[1].toIntOrNull()?.div(PERCENT) ?: return null
            val offsetX = fields[2].toIntOrNull()?.div(PERCENT) ?: return null
            val offsetY = fields[3].toIntOrNull()?.div(PERCENT) ?: return null

            // Clamped, not rejected: losing the picture over a bad value is worse.
            return position to WallpaperEntry(
                id = id,
                fit = fit,
                zoom = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM),
                offsetX = offsetX.coerceIn(-1f, 1f),
                offsetY = offsetY.coerceIn(-1f, 1f),
                depth = fields.getOrNull(DEPTH_FIELD) != "0",
                orientation = fields.getOrNull(ORIENTATION_FIELD)
                    ?.let { name -> WallpaperOrientation.entries.firstOrNull { it.name == name } ?: return null }
                    ?: WallpaperOrientation.Portrait,
                kind = fields.getOrNull(KIND_FIELD)
                    ?.let { name -> WallpaperKind.entries.firstOrNull { it.name == name } ?: return null }
                    ?: WallpaperKind.Static,
                tone = fields.getOrNull(TONE_FIELD)?.takeIf { it.isNotEmpty() }?.toLongOrNull(HEX)?.toInt(),
            )
        }

        private const val MIN_FIELD_COUNT = 4
        private const val FIELD_COUNT = 8
        private const val TONE_FIELD = 7
        private const val HEX = 16
        private const val DEPTH_FIELD = 4
        private const val ORIENTATION_FIELD = 5
        private const val KIND_FIELD = 6
        private const val PERCENT = 100f
    }
}

/** Which way the screen is turned. Decided by the wallpaper canvas's shape, not by a sensor. */
enum class WallpaperOrientation(@StringRes val labelRes: Int) {
    Portrait(R.string.wallpaper_orientation_portrait),
    Landscape(R.string.wallpaper_orientation_landscape),
    ;

    companion object {
        /** Square counts as portrait: a phone's natural way up. */
        fun of(width: Int, height: Int): WallpaperOrientation = if (width > height) Landscape else Portrait
    }
}

/** A still picture, or a video that only Palvera's live wallpaper can play. */
enum class WallpaperKind { Static, Live }

private const val POSITION_SEPARATOR = '|'
private const val ID_SEPARATOR = '@'
private val SEPARATORS = listOf(POSITION_SEPARATOR, ID_SEPARATOR, ',')
