package com.openvuture.palvera.ui.home

import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import com.openvuture.palvera.data.WidgetKind
import com.openvuture.palvera.data.WidgetLook
import com.openvuture.palvera.launcher.home.HomeItem
import com.openvuture.palvera.ui.components.LocalWidgetViewHost
import com.openvuture.palvera.ui.theme.Stroke
import com.openvuture.palvera.ui.widgets.NativeWidgetContent

/** A widget's frame and content; panel and outline are independent, dragging belongs to the board. */
@Composable
fun HostedWidget(
    widget: HomeItem.Widget,
    editing: Boolean,
    modifier: Modifier = Modifier,
) {
    val host = LocalWidgetViewHost.current
    val density = LocalDensity.current

    // Measured, not read off the view: zero width on the first pass locks the smallest layout.
    var size by remember { mutableStateOf(IntSize.Zero) }

    // Clip only app views: clipping a native widget cut its shadows into a hard rectangle.
    val isApp = widget.kind is WidgetKind.App
    Box(
        modifier = modifier
            .then(if (isApp) Modifier.clip(MaterialTheme.shapes.medium) else Modifier)
            .background(
                if (isApp && widget.showBackground) {
                    MaterialTheme.colorScheme.surface.copy(alpha = widget.backgroundOpacity)
                } else {
                    Color.Transparent
                },
            )
            // `Dp.Hairline` is 0.dp yet still draws 1 px, so gate on the switch instead.
            .then(
                if (widget.showBorder) {
                    Modifier.border(
                        width = Stroke.border,
                        color = MaterialTheme.colorScheme.outline,
                        shape = MaterialTheme.shapes.medium,
                    )
                } else {
                    Modifier
                },
            )
            .onSizeChanged { size = it },
    ) {
        val kind = widget.kind
        when (kind) {
            is WidgetKind.Native -> NativeWidgetContent(
                widget = kind.widget,
                look = widget.look ?: WidgetLook(),
                editing = editing,
                imageScale = widget.imageScale,
                modifier = Modifier.fillMaxSize(),
            )

            is WidgetKind.App -> AndroidView(
                factory = { context ->
                    // Empty view, not null: the provider may be mid-reinstall.
                    host.createView(context, kind.appWidgetId) ?: View(context)
                },
                modifier = Modifier.fillMaxSize(),
                update = { view ->
                    if (size.width > 0 && size.height > 0) {
                        with(density) {
                            host.resize(view, size.width.toDp().value.toInt(), size.height.toDp().value.toInt())
                        }
                    }
                },
            )
        }
    }
}
