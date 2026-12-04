package com.openvuture.palvera.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.openvuture.palvera.R
import com.openvuture.palvera.ui.theme.OverlayMetrics

/** The blossom spins about its eye; the angle is read in draw, no recomposition. */
@Composable
fun LoadingIndicator(modifier: Modifier = Modifier, size: Dp = OverlayMetrics.loadingIndicator) {
    val transition = rememberInfiniteTransition(label = "loading")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = FULL_TURN,
        animationSpec = infiniteRepeatable(tween(TURN_MS, easing = LinearEasing), RepeatMode.Restart),
        label = "loadingAngle",
    )
    Icon(
        painter = painterResource(R.drawable.palvera_flower),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .size(size)
            .graphicsLayer {
                rotationZ = angle
                transformOrigin = BLOSSOM_EYE
            },
    )
}

/** The loading state as a full screen: the blossom alone in the middle of the wallpaper, no plate. */
@Composable
fun LoadingScreen(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        LoadingIndicator()
    }
}

private const val FULL_TURN = 360f
private const val TURN_MS = 1_800

/** Pivot on the eye's centroid, not the box centre, or it wobbles; remeasure on change. */
private val BLOSSOM_EYE = TransformOrigin(pivotFractionX = 30.10f / 62f, pivotFractionY = 29.87f / 62f)
