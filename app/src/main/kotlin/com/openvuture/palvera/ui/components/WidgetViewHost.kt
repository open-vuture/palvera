package com.openvuture.palvera.ui.components

import android.content.Context
import android.view.View
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf

/** The one spot ui gets a Context and View: RemoteViews are platform-owned views. */
@Stable
interface WidgetViewHost {
    /** Null when the id is no longer bound, which is what an uninstalled provider looks like. */
    fun createView(context: Context, appWidgetId: Int): View?

    /** Tells the widget how much room it actually got, so it can pick a layout. */
    fun resize(view: View, widthDp: Int, heightDp: Int)
}

val LocalWidgetViewHost = staticCompositionLocalOf<WidgetViewHost> {
    error("No WidgetViewHost provided. HomeActivity provides it.")
}
