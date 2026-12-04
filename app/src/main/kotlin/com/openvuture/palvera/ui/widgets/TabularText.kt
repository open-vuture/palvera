package com.openvuture.palvera.ui.widgets

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow

data class TextRun(val text: String, val color: Color)

/** Hand-made tabular digits: bundled and uploaded fonts may lack tnum, so figures would shift. */
@Composable
fun TabularLine(runs: List<TextRun>, style: TextStyle, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val cell = remember(style, density) { with(density) { measurer.digitCellPx(style).toDp() } }
    // Always LTR: on an RTL device the pieces would turn "21:04" into "40:12".
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
            for (run in runs) {
                for (piece in piecesOf(run.text)) {
                    if (piece.isDigit) {
                        Box(modifier = Modifier.width(cell), contentAlignment = Alignment.Center) {
                            Piece(piece.text, run.color, style)
                        }
                    } else {
                        Piece(piece.text, run.color, style)
                    }
                }
            }
        }
    }
}

@Composable
private fun Piece(text: String, color: Color, style: TextStyle) {
    Text(text = text, color = color, style = style, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
}

/** How wide [text] is drawn by [TabularLine] in [style], in pixels. */
fun TextMeasurer.tabularWidthPx(text: String, style: TextStyle): Float {
    if (text.isEmpty()) return 0f
    val cell = digitCellPx(style)
    return piecesOf(text).sumOf { piece ->
        if (piece.isDigit) cell.toDouble() else measure(piece.text, style, softWrap = false, maxLines = 1).size.width.toDouble()
    }.toFloat()
}

/** The widest of the ten digits in [style]: the cell every digit stands in. */
private fun TextMeasurer.digitCellPx(style: TextStyle): Float =
    DIGITS.maxOf { measure(it.toString(), style, softWrap = false, maxLines = 1).size.width }.toFloat()

private class Piece(val text: String, val isDigit: Boolean)

/** Each digit on its own, the text between digits in one piece so it keeps its kerning. */
private fun piecesOf(text: String): List<Piece> {
    val pieces = ArrayList<Piece>(text.length)
    val other = StringBuilder()
    for (char in text) {
        if (char in DIGITS) {
            if (other.isNotEmpty()) pieces += Piece(other.toString(), isDigit = false).also { other.clear() }
            pieces += Piece(char.toString(), isDigit = true)
        } else {
            other.append(char)
        }
    }
    if (other.isNotEmpty()) pieces += Piece(other.toString(), isDigit = false)
    return pieces
}

internal const val DIGITS = "0123456789"
