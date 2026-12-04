package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.R
import com.openvuture.palvera.ui.components.PopoutButton
import com.openvuture.palvera.ui.components.PopoutDialog
import com.openvuture.palvera.ui.components.PopoutSecondaryButton
import com.openvuture.palvera.ui.theme.Hsl
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.theme.argbToHsl
import com.openvuture.palvera.ui.theme.bestForegroundOn
import com.openvuture.palvera.ui.theme.hslToArgb
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun OwnAccentRow(selected: Int, onSelect: (Int) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.settings_own_accent)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ROW_HEIGHT)
            .clickable { picking = true }
            .padding(horizontal = Palvera.space.lg, vertical = Palvera.space.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Palvera.space.md),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontSize = ROW_TEXT), modifier = Modifier.weight(1f))
        Text(
            text = hexOf(selected),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(Modifier.size(ROW_SWATCH).clip(MaterialTheme.shapes.extraSmall).background(Color(selected)))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (picking) {
        val start = argbToHsl(selected)
        var hue by rememberSaveable { mutableFloatStateOf(start.hue) }
        var saturation by rememberSaveable { mutableFloatStateOf(start.saturation) }
        var lightness by rememberSaveable { mutableFloatStateOf(start.lightness) }
        val colour = hslToArgb(Hsl(hue, saturation, lightness))
        PopoutDialog(
            onDismissRequest = { picking = false },
            title = { Text(title) },
            text = {
                ColourRing(
                    hue = hue,
                    saturation = saturation,
                    lightness = lightness,
                    onHue = { hue = it },
                    onSaturation = { saturation = it },
                    onLightness = { lightness = it },
                    onHex = { argb ->
                        val hsl = argbToHsl(argb)
                        // A grey has no hue: keep the one on the ring rather than jumping to red.
                        if (hsl.saturation > 0f && hsl.lightness > 0f && hsl.lightness < 1f) hue = hsl.hue
                        saturation = hsl.saturation
                        lightness = hsl.lightness
                    },
                )
            },
            confirmButton = {
                PopoutButton(stringResource(R.string.common_save), {
                    onSelect(colour)
                    picking = false
                })
            },
            dismissButton = { PopoutSecondaryButton(stringResource(R.string.common_cancel), { picking = false }) },
        )
    }
}

@Composable
private fun ColourRing(
    hue: Float,
    saturation: Float,
    lightness: Float,
    onHue: (Float) -> Unit,
    onSaturation: (Float) -> Unit,
    onLightness: (Float) -> Unit,
    onHex: (Int) -> Unit,
) {
    val colour = Color(hslToArgb(Hsl(hue, saturation, lightness)))
    Column(verticalArrangement = Arrangement.spacedBy(Palvera.space.lg)) {
        IconPlatePreview(colour)
        HueRing(hue = hue, colour = colour, onHue = onHue)
        GradientBar(
            value = saturation,
            brush = Brush.horizontalGradient(listOf(Color(hslToArgb(Hsl(hue, 0f, lightness))), Color(hslToArgb(Hsl(hue, 1f, lightness))))),
            onValue = onSaturation,
        )
        GradientBar(
            value = lightness,
            brush = Brush.horizontalGradient(listOf(Color.Black, Color(hslToArgb(Hsl(hue, saturation, HALF))), Color.White)),
            onValue = onLightness,
        )
        HexField(argb = colour.toArgb(), onHex = onHex)
    }
}

/** Five themed-icon plates in the colour, the way Solid icons will wear it. */
@Composable
private fun IconPlatePreview(colour: Color) {
    val glyph = Color(bestForegroundOn(colour.toArgb()))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surface)
            .padding(Palvera.space.md),
        horizontalArrangement = Arrangement.spacedBy(Palvera.space.sm, Alignment.CenterHorizontally),
    ) {
        for (icon in PreviewGlyphs) {
            Box(
                modifier = Modifier.size(PREVIEW_PLATE).clip(MaterialTheme.shapes.extraSmall).background(colour),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, contentDescription = null, tint = glyph, modifier = Modifier.size(PREVIEW_GLYPH)) }
        }
    }
}

@Composable
private fun HueRing(hue: Float, colour: Color, onHue: (Float) -> Unit) {
    /** Only touches on the band itself count: the disc inside, the corners and the centre do not. */
    fun onBand(position: Offset, size: Float, band: Float): Boolean {
        val radius = size / 2f - band / 2f
        val distance = kotlin.math.hypot(position.x - size / 2f, position.y - size / 2f)
        return distance in (radius - band)..(radius + band)
    }

    fun hueAt(position: Offset, size: Float): Float {
        val angle = atan2(position.y - size / 2f, position.x - size / 2f)
        return ((Math.toDegrees(angle.toDouble()).toFloat() + FULL_TURN) % FULL_TURN)
    }
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .size(RING_SIZE)
                .pointerInput(Unit) {
                    val band = RING_BAND.toPx()
                    detectTapGestures { if (onBand(it, size.width.toFloat(), band)) onHue(hueAt(it, size.width.toFloat())) }
                }
                .pointerInput(Unit) {
                    val band = RING_BAND.toPx()
                    var dragging = false
                    detectDragGestures(
                        onDragStart = {
                            dragging = onBand(it, size.width.toFloat(), band)
                            if (dragging) onHue(hueAt(it, size.width.toFloat()))
                        },
                    ) { change, _ ->
                        // Once on the band, the drag may wander off it and still turn the hue.
                        if (dragging) onHue(hueAt(change.position, size.width.toFloat()))
                    }
                },
        ) {
            val band = RING_BAND.toPx()
            val radius = min(size.width, size.height) / 2f - band / 2f
            drawCircle(
                brush = Brush.sweepGradient(RainbowStops.map { Color(hslToArgb(Hsl(it, 1f, HALF))) }),
                radius = radius,
                style = Stroke(width = band),
            )
            drawCircle(color = colour, radius = radius - band)
            val radians = hue / FULL_TURN * 2 * PI
            val knob = Offset(center.x + radius * cos(radians).toFloat(), center.y + radius * sin(radians).toFloat())
            drawCircle(Color.White, radius = band * KNOB_SHARE, center = knob, style = Stroke(width = KNOB_STROKE.toPx()))
            drawCircle(Color.Black.copy(alpha = KNOB_SHADE), radius = band * KNOB_SHARE + KNOB_STROKE.toPx(), center = knob, style = Stroke(width = 1f))
        }
    }
}

@Composable
private fun GradientBar(value: Float, brush: Brush, onValue: (Float) -> Unit) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(BAR_HEIGHT)
            .pointerInput(Unit) { detectTapGestures { onValue((it.x / size.width).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) {
                detectDragGestures(onDragStart = { onValue((it.x / size.width).coerceIn(0f, 1f)) }) { change, _ ->
                    onValue((change.position.x / size.width).coerceIn(0f, 1f))
                }
            },
    ) {
        val track = size.height * TRACK_SHARE
        drawRoundRect(
            brush = brush,
            topLeft = Offset(0f, (size.height - track) / 2f),
            size = androidx.compose.ui.geometry.Size(size.width, track),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(track / 2f),
        )
        val x = value * size.width
        drawCircle(Color.White, radius = size.height / 2f - KNOB_STROKE.toPx(), center = Offset(x, size.height / 2f), style = Stroke(width = KNOB_STROKE.toPx()))
    }
}

/** The colour as six hex digits; a complete, valid entry sets the colour at once. */
@Composable
private fun HexField(argb: Int, onHex: (Int) -> Unit) {
    var text by rememberSaveable(argb) { mutableStateOf(hexOf(argb).removePrefix("#")) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = Palvera.space.md, vertical = Palvera.space.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Palvera.space.md),
    ) {
        Box(Modifier.size(ROW_SWATCH).clip(MaterialTheme.shapes.extraSmall).background(Color(argb)))
        Text("#", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        BasicTextField(
            value = text,
            onValueChange = { entered ->
                // "0x3E7BFA" and an ARGB "FF3E7BFA" pasted in both mean the last six digits.
                val digits = entered.uppercase().removePrefix("0X").filter { it in HEX_DIGITS }
                val cleaned = if (digits.length == ARGB_LENGTH) digits.takeLast(HEX_LENGTH) else digits.take(HEX_LENGTH)
                text = cleaned
                if (cleaned.length == HEX_LENGTH) onHex(cleaned.toLong(HEX_RADIX).toInt() or OPAQUE)
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            modifier = Modifier.weight(1f),
        )
    }
}

private fun hexOf(argb: Int): String = "#%06X".format(argb and RGB_MASK)

private val PreviewGlyphs = listOf(
    Icons.Filled.Home,
    Icons.Filled.Call,
    Icons.Filled.Email,
    Icons.Filled.Place,
    Icons.Filled.Settings,
)

private val RainbowStops = listOf(0f, 60f, 120f, 180f, 240f, 300f, 360f)

private const val FULL_TURN = 360f
private const val HALF = 0.5f
private const val KNOB_SHARE = 0.42f
private const val KNOB_SHADE = 0.4f
private const val TRACK_SHARE = 0.5f
private const val HEX_LENGTH = 6
private const val ARGB_LENGTH = 8
private const val HEX_RADIX = 16
private const val HEX_DIGITS = "0123456789ABCDEF"
private const val RGB_MASK = 0x00FFFFFF
private const val OPAQUE = 0xFF000000.toInt()
private val ROW_SWATCH = 20.dp
private val RING_SIZE = 168.dp
private val RING_BAND = 22.dp
private val KNOB_STROKE = 2.5.dp
private val BAR_HEIGHT = 28.dp
private val PREVIEW_PLATE = 36.dp
private val PREVIEW_GLYPH = 22.dp
