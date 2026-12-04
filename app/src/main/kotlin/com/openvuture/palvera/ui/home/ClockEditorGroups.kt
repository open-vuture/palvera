package com.openvuture.palvera.ui.home

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.data.ClockFace
import com.openvuture.palvera.data.ClockSettings
import com.openvuture.palvera.data.DatePatternError
import com.openvuture.palvera.data.DatePreset
import com.openvuture.palvera.data.HourFormat
import com.openvuture.palvera.data.datePatternError
import com.openvuture.palvera.data.hasDate
import com.openvuture.palvera.data.isPoster
import com.openvuture.palvera.data.GestureBinding
import com.openvuture.palvera.ui.settings.ActionApps
import com.openvuture.palvera.ui.settings.ActionPopout
import com.openvuture.palvera.ui.settings.describeAction
import com.openvuture.palvera.ui.settings.NavigationRow
import com.openvuture.palvera.ui.settings.SettingsGroup
import com.openvuture.palvera.ui.settings.SwitchRow
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Offered faces follow the date switch: faces with room for a date, or time alone. */
@Composable
internal fun EditorScope.ClockStyleGroup() {
    val clock = look.clock
    val dateShown = clock.showsDate
    SettingsGroup(title = stringResource(R.string.widget_section_style)) {
        SwitchRow(
            title = stringResource(R.string.widget_section_date),
            checked = dateShown,
            onChange = { on -> onLook { it.copy(clock = it.clock.withDate(on)) } },
        )
        LookChoice(
            title = stringResource(R.string.widget_clock_face),
            options = if (dateShown) FACES_WITH_DATE else FACES_WITHOUT_DATE,
            selected = clock.face.counterpart(dateShown),
            labelOf = { stringResource(it.labelRes) },
            lookWith = { current, face -> current.copy(clock = current.clock.copy(face = face, showDate = dateShown)) },
            // A face stored with the date off but drawn as its dateless twin: saving writes the twin.
            selectedIsApproximate = clock.face != clock.face.counterpart(dateShown),
        )
        AlignmentChoice()
        // A poster face fills its widget by design and has no size of its own to set.
        if (!clock.face.isPoster) {
            LookChoice(
                title = stringResource(R.string.widget_clock_size),
                options = tenths(from = MIN_SIZE_TENTHS),
                selected = nearest(tenths(from = MIN_SIZE_TENTHS), clock.timeScale),
                labelOf = { percentOf(it) },
                lookWith = { current, scale -> current.copy(clock = current.clock.copy(timeScale = scale)) },
                selectedIsApproximate = clock.timeScale !in tenths(from = MIN_SIZE_TENTHS),
                valueText = percentOf(clock.timeScale),
            )
        }
        // How the time is written is part of its style: one card, not a second one.
        LookChoice(
            title = stringResource(R.string.widget_clock_hours),
            options = HourFormat.entries,
            selected = clock.hourFormat,
            labelOf = { stringResource(it.shortRes) },
            lookWith = { current, format -> current.copy(clock = current.clock.copy(hourFormat = format)) },
        )
        // The poster faces draw hours and minutes only.
        if (!clock.face.isPoster) {
            SwitchRow(
                title = stringResource(R.string.widget_clock_seconds),
                checked = clock.showSeconds,
                onChange = { on -> onLook { it.copy(clock = it.clock.copy(showSeconds = on)) } },
            )
        }
    }
}

@Composable
internal fun EditorScope.ClockDateGroup() {
    val clock = look.clock
    if (!clock.showsDate) return
    SettingsGroup(title = stringResource(R.string.widget_section_date)) {
        LookChoice(
            title = stringResource(R.string.widget_date_format),
            options = DatePreset.entries,
            selected = clock.datePreset,
            labelOf = { dateSample(it, clock) },
            lookWith = { current, preset -> current.copy(clock = current.clock.copy(datePreset = preset)) },
        )
        if (clock.datePreset == DatePreset.Custom) {
            TextPopoutRow(
                title = stringResource(R.string.widget_clock_date_pattern),
                value = clock.customDatePattern,
                placeholder = "EEEE, d MMMM",
                onSave = { text -> onLook { it.copy(clock = it.clock.copy(customDatePattern = text)) } },
                errorOf = { text ->
                    when (val problem = datePatternError(text)) {
                        null -> null
                        DatePatternError.Empty -> stringResource(R.string.widget_date_pattern_empty)
                        is DatePatternError.Invalid -> problem.detail ?: stringResource(R.string.widget_date_pattern_invalid)
                    }
                },
            )
        }
        SwitchRow(
            title = stringResource(R.string.widget_clock_upper_case),
            checked = clock.dateUppercase,
            onChange = { on -> onLook { it.copy(clock = it.clock.copy(dateUppercase = on)) } },
        )
    }
}

/** "Nothing" is an action, so there is no Clear row. */
@Composable
internal fun EditorScope.ClockInteractionGroup(apps: ActionApps) {
    val clock = look.clock
    var editing by rememberSaveable { mutableStateOf<ClockInteraction?>(null) }
    SettingsGroup(title = stringResource(R.string.widget_section_interaction)) {
        for (interaction in ClockInteraction.entries) {
            NavigationRow(
                title = stringResource(interaction.titleRes),
                value = describeAction(interaction.bindingOf(clock), apps.labelForKey),
                onClick = { editing = interaction },
            )
        }
    }
    editing?.let { interaction ->
        ActionPopout(
            title = stringResource(interaction.titleRes),
            binding = interaction.bindingOf(clock),
            apps = apps,
            onSave = { binding ->
                editing = null
                onLook { it.copy(clock = interaction.withBinding(it.clock, binding)) }
            },
            onDismiss = { editing = null },
        )
    }
}

private enum class ClockInteraction(@StringRes val titleRes: Int) {
    Tap(R.string.widget_interaction_tap),
    DoubleTap(R.string.widget_interaction_double_tap);

    fun bindingOf(clock: ClockSettings): GestureBinding = if (this == Tap) clock.tap else clock.doubleTap

    fun withBinding(clock: ClockSettings, binding: GestureBinding): ClockSettings =
        if (this == Tap) clock.copy(tap = binding) else clock.copy(doubleTap = binding)
}

internal val ClockSettings.showsDate: Boolean get() = showDate && face.hasDate

private fun ClockSettings.withDate(on: Boolean): ClockSettings = copy(showDate = on, face = face.counterpart(on))

private fun ClockFace.counterpart(withDate: Boolean): ClockFace = when {
    isPoster -> this
    withDate -> when (this) {
        ClockFace.TimeOnly -> ClockFace.Stacked
        ClockFace.VerticalDigits -> ClockFace.Split
        else -> this
    }
    else -> when (this) {
        ClockFace.Stacked, ClockFace.Inline -> ClockFace.TimeOnly
        ClockFace.Split -> ClockFace.VerticalDigits
        else -> this
    }
}

private val FACES_WITH_DATE = listOf(ClockFace.Stacked, ClockFace.Split, ClockFace.Inline, ClockFace.PosterStack)
private val FACES_WITHOUT_DATE = listOf(ClockFace.TimeOnly, ClockFace.VerticalDigits, ClockFace.PosterStack)

/** The locale formats the date, so word order and names follow the device language. */
@Composable
private fun dateSample(preset: DatePreset, clock: ClockSettings): String {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val own = stringResource(R.string.widget_clock_date_own)
    return remember(preset, locale, clock.customDatePattern, clock.dateUppercase, own) {
        val pattern = preset.skeleton
            ?.let { DateFormat.getBestDateTimePattern(locale, it) }
            ?: return@remember own
        runCatching { LocalDateTime.now().format(DateTimeFormatter.ofPattern(pattern, locale)) }.getOrNull()
            ?.let { if (clock.dateUppercase) it.uppercase(locale) else it }
            ?: own
    }
}

/** The smallest clock offered, 40% of what the widget allows. */
private const val MIN_SIZE_TENTHS = 4

