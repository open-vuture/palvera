package com.openvuture.palvera.launcher.live

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface

/** Every glyph once per level, white on black at the level's exact cell size: one row per level, coarse to fine. */
internal object AsciiAtlas {

    fun build(levels: List<AsciiLevel>, typeface: Typeface): Bitmap {
        val glyphs = AsciiGrid.GLYPHS
        val atlas = Bitmap.createBitmap(levels.maxOf { glyphs.length * it.cellWidth }, levels.sumOf { it.cellHeight }, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(atlas)
        canvas.drawColor(Color.BLACK)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            this.typeface = typeface
            textAlign = Paint.Align.CENTER
            // Velumeron draws its glyphs bold; the bundled mono has one weight.
            isFakeBoldText = true
        }
        var top = 0
        for (level in levels) {
            paint.textSize = level.cellWidth / EM_PER_ADVANCE
            val metrics = paint.fontMetrics
            val baseline = top + level.cellHeight / 2f - (metrics.ascent + metrics.descent) / 2f
            for (n in 1 until glyphs.length) {
                val left = n * level.cellWidth
                canvas.save()
                // A glyph wider than its cell would bleed into the neighbour's tile.
                canvas.clipRect(left, top, left + level.cellWidth, top + level.cellHeight)
                canvas.drawText(glyphs, n, n + 1, left + level.cellWidth / 2f, baseline, paint)
                canvas.restore()
            }
            top += level.cellHeight
        }
        return atlas
    }

    private const val EM_PER_ADVANCE = 0.6f
}
