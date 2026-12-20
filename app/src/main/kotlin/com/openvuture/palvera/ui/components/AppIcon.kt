package com.openvuture.palvera.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.theme.Motion
import com.openvuture.palvera.ui.theme.Palvera

/** Takes a pre-rasterised icon; rasterising here redid it every keystroke. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppIcon(
    label: String,
    icon: Bitmap?,
    iconSize: Dp,
    onClick: () -> Unit,
    /** Null leaves the long press to the wrapper; the edit-mode drag detector needs it. */
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    labelOnWallpaper: Boolean = true,
    showLabel: Boolean = true,
    /** Whether a hidden label still keeps its line, so the cell is as tall as with it. */
    keepLabelSlot: Boolean = false,
    dot: Color? = null,
) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()

    AppIconContent(
        label = label,
        icon = icon,
        iconSize = iconSize,
        pressed = pressed,
        labelOnWallpaper = labelOnWallpaper,
        showLabel = showLabel,
        keepLabelSlot = keepLabelSlot,
        dot = dot,
        modifier = modifier.then(
            if (onLongClick != null) {
                Modifier.combinedClickable(
                    interactionSource = interactions,
                    indication = null,
                    onClick = onClick,
                    onLongClick = onLongClick,
                )
            } else {
                Modifier.clickable(
                    interactionSource = interactions,
                    indication = null,
                    onClick = onClick,
                )
            },
        ),
    )
}

/** No gesture handling: the home grid's single pointer loop owns tap, press and drag. */
@Composable
fun AppIconContent(
    label: String,
    icon: Bitmap?,
    iconSize: Dp,
    modifier: Modifier = Modifier,
    pressed: Boolean = false,
    labelOnWallpaper: Boolean = true,
    showLabel: Boolean = true,
    keepLabelSlot: Boolean = false,
    dot: Color? = null,
) {
    val wallpaper = Palvera.wallpaper

    // The icon acknowledges presses itself; a scale is a cheap draw-phase property.
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) PRESSED_SCALE else 1f,
        animationSpec = Motion.lift(),
        label = "iconPressScale",
    )
    val pressHalo by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = Motion.quick(),
        label = "iconPressHalo",
    )

    Column(
        modifier = modifier
            // Before the clip: the dot stands beside the icon, which may be outside this box.
            .notificationDot(dot, iconSize)
            .sizeIn(
                minWidth = GridMetrics.minimumTouchTarget,
                minHeight = GridMetrics.minimumTouchTarget,
            )
            .clip(MaterialTheme.shapes.small),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // A halo plus shrink; scale alone was invisible on a photograph.
        val haloColor = if (labelOnWallpaper) wallpaper.scrim else MaterialTheme.colorScheme.onSurface

        Box(
            modifier = Modifier
                .size(iconSize)
                .drawBehind {
                    if (pressHalo <= 0f) return@drawBehind
                    drawCircle(
                        color = haloColor,
                        radius = size.minDimension * HALO_RADIUS,
                        alpha = pressHalo * HALO_ALPHA,
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            if (icon != null) {
                Image(
                    bitmap = icon.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier
                        .size(iconSize)
                        .scale(pressScale)
                        .testTag(APP_ICON_IMAGE_TAG),
                )
            }
        }

        if (!showLabel && !keepLabelSlot) return@Column

        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.onWallpaper(labelOnWallpaper),
            color = if (labelOnWallpaper) {
                wallpaper.onWallpaper
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            // Always one line, or row heights depend on app names.
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(top = Palvera.space.xs)
                // Hidden label still measured and read out; the icon image has no description.
                .then(if (showLabel) Modifier else Modifier.alpha(0f)),
        )
    }
}

private const val PRESSED_SCALE = 0.90f

/** Wider than the icon, so the halo reads as a ring around it rather than a tint on it. */
private const val HALO_RADIUS = 0.62f
private const val HALO_ALPHA = 0.22f

/** Lets the instrumented size test find the icon on any device. */
const val APP_ICON_IMAGE_TAG = "app-icon-image"
