package com.openvuture.palvera.ui.components

import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.core.graphics.drawable.toBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.theme.PalveraTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Checks an icon renders the same physical size at any density; run on phone and tablet. */
@RunWith(AndroidJUnit4::class)
class AppIconSizeTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun iconRendersAtTheDeclaredSizeWhateverTheDensity() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val bitmap = context.packageManager.getApplicationIcon(context.packageName)
            .toBitmap(width = 128, height = 128)

        compose.setContent {
            PalveraTheme {
                AppIcon(
                    label = "Test",
                    icon = bitmap,
                    iconSize = GridMetrics.icon,
                    onClick = {},
                    onLongClick = {},
                )
            }
        }

        // The clickable wrapper merges child semantics, so the icon only exists unmerged.
        compose.onNodeWithTag(APP_ICON_IMAGE_TAG, useUnmergedTree = true)
            .assertWidthIsEqualTo(GridMetrics.icon)
            .assertHeightIsEqualTo(GridMetrics.icon)
    }

    @Test
    fun iconFollowsTheCellSize() {
        // The drawer preset sizes the cell; the icon in it has to follow, not just the grid maths.
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val bitmap = context.packageManager.getApplicationIcon(context.packageName)
            .toBitmap(width = 128, height = 128)
        val scaled = GridMetrics.iconIn(GridMetrics.cell * 1.5f)

        compose.setContent {
            PalveraTheme {
                AppIcon(
                    label = "Test",
                    icon = bitmap,
                    iconSize = scaled,
                    onClick = {},
                    onLongClick = {},
                )
            }
        }

        compose.onNodeWithTag(APP_ICON_IMAGE_TAG, useUnmergedTree = true)
            .assertWidthIsEqualTo(scaled)
    }
}
