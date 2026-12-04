package com.openvuture.palvera.ui.widgets

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

/** Sized in dp, converted once: Android 14 scales sp non-linearly. */
internal fun Density.spOfDp(value: Float): TextUnit = value.dp.toSp()
