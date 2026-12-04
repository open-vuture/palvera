package com.openvuture.palvera.ui.theme

import android.graphics.Typeface
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.openvuture.palvera.R
import com.openvuture.palvera.data.ClockFont
import com.openvuture.palvera.data.FontChoice
import com.openvuture.palvera.launcher.UploadedFont

val LocalUploadedFonts = compositionLocalOf<List<UploadedFont>> { emptyList() }

/** An uploaded font that is gone draws as the system face. */
@Composable
fun fontFamilyOf(choice: FontChoice): FontFamily {
    val uploaded = LocalUploadedFonts.current
    return remember(choice, uploaded) { resolveFamily(choice, uploaded) }
}

/** What a choice is called in a list: the face's own name, or the uploaded file's. */
@Composable
fun labelOf(choice: FontChoice): String = when (choice) {
    is FontChoice.Builtin -> stringResource(choice.font.labelRes)
    is FontChoice.Uploaded -> LocalUploadedFonts.current.firstOrNull { it.id == choice.id }?.name ?: stringResource(R.string.settings_font_missing)
}

internal fun resolveFamily(choice: FontChoice, uploaded: List<UploadedFont>): FontFamily = when (choice) {
    is FontChoice.Builtin -> builtinFamily(choice.font)
    is FontChoice.Uploaded -> uploaded.firstOrNull { it.id == choice.id }?.let { FontFamily(it.typeface) }
        ?: FontFamily.Default
}

/** System families can be missing and fall back to default; bundled faces come from fetch-fonts.sh. */
private fun builtinFamily(font: ClockFont): FontFamily = when (font) {
    ClockFont.System -> FontFamily.Default
    ClockFont.SystemLight -> platformFamily("sans-serif-light")
    ClockFont.SystemThin -> platformFamily("sans-serif-thin")
    ClockFont.SystemCondensed -> platformFamily("sans-serif-condensed")
    ClockFont.SystemMedium -> platformFamily("sans-serif-medium")
    ClockFont.SystemBlack -> platformFamily("sans-serif-black")
    ClockFont.SystemSerif -> FontFamily.Serif
    ClockFont.SystemMono -> FontFamily.Monospace
    ClockFont.BagelFatOne -> FontFamily(Font(R.font.bagel_fat_one))
    ClockFont.SpaceMono -> FontFamily(Font(R.font.space_mono))
    ClockFont.Fraunces -> FontFamily(Font(R.font.fraunces))
    ClockFont.Syne -> FontFamily(Font(R.font.syne))
    ClockFont.Comfortaa -> comfortaa
    ClockFont.Federo -> FontFamily(Font(R.font.federo))
    ClockFont.Barlow -> FontFamily(Font(R.font.barlow))
}

/** Comfortaa ships unmodified (reserved name); pinned to SemiBold, declared W600 so no fake bold. */
@OptIn(ExperimentalTextApi::class)
private val comfortaa = FontFamily(
    Font(R.font.comfortaa, FontWeight.W600, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
)

private fun platformFamily(name: String): FontFamily = FontFamily(Typeface.create(name, Typeface.NORMAL))

/** Sizes and weights stay Material's; only the families are the user's. */
internal fun typographyOf(heading: FontFamily, body: FontFamily): Typography {
    val base = Typography()
    fun TextStyle.with(family: FontFamily) = copy(fontFamily = family)

    return base.copy(
        displayLarge = base.displayLarge.with(heading),
        displayMedium = base.displayMedium.with(heading),
        displaySmall = base.displaySmall.with(heading),
        headlineLarge = base.headlineLarge.with(heading),
        headlineMedium = base.headlineMedium.with(heading),
        headlineSmall = base.headlineSmall.with(heading),
        titleLarge = base.titleLarge.with(heading),
        titleMedium = base.titleMedium.with(heading),
        titleSmall = base.titleSmall.with(heading),
        bodyLarge = base.bodyLarge.with(body),
        bodyMedium = base.bodyMedium.with(body),
        bodySmall = base.bodySmall.with(body),
        labelLarge = base.labelLarge.with(body),
        labelMedium = base.labelMedium.with(body),
        labelSmall = base.labelSmall.with(body),
    )
}
