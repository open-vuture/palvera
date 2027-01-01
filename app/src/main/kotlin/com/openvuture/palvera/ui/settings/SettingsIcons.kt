package com.openvuture.palvera.ui.settings

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Own line icons: material-icons-extended costs about a megabyte. Black, Icon tints it. */
internal object SettingsIcons {
    /** Lucide's coffee: Support, a coffee for the maker. */
    val Coffee by lazy {
        line("Coffee", "M10,2 v2", "M14,2 v2", "M6,2 v2",
            "M16,8 a1,1 0 0 1 1,1 v8 a4,4 0 0 1 -4,4 H7 a4,4 0 0 1 -4,-4 V9 a1,1 0 0 1 1,-1 h14 a4,4 0 1 1 0,8 h-1")
    }
    /** Lucide's file-text: the changelog. */
    val Changelog by lazy {
        line("Changelog", "M15,2 H6 a2,2 0 0 0 -2,2 v16 a2,2 0 0 0 2,2 h12 a2,2 0 0 0 2,-2 V7 Z", "M14,2 v4 a2,2 0 0 0 2,2 h4",
            "M10,9 H8", "M16,13 H8", "M16,17 H8")
    }
    /** Lucide's message-circle: the chat room. */
    val Chat by lazy { line("Chat", "M2.992,16.342 a2,2 0 0 1 0.094,1.167 l-1.065,3.29 a1,1 0 0 0 1.236,1.168 l3.413,-0.998 a2,2 0 0 1 1.099,0.092 a10,10 0 1 0 -4.777,-4.719") }
    /** Lucide's shopping-bag: the shop. */
    val Shop by lazy { line("Shop", "M6,2 L3,6 v14 a2,2 0 0 0 2,2 h14 a2,2 0 0 0 2,-2 V6 l-3,-4 Z", "M3,6 h18", "M16,10 a4,4 0 0 1 -8,0") }
    /** Lucide's github: the project's page there. */
    val Github by lazy {
        line("Github", "M15,22 v-4 a4.8,4.8 0 0 0 -1,-3.5 c3,0 6,-2 6,-5.5 c0.08,-1.25 -0.27,-2.48 -1,-3.5 c0.28,-1.15 0.28,-2.35 0,-3.5 c0,0 -1,0 -3,1.5 c-2.64,-0.5 -5.36,-0.5 -8,0 C6,2 5,2 5,2 c-0.3,1.15 -0.3,2.35 0,3.5 A5.4,5.4 0 0 0 4,9 c0,3.5 3,5.5 6,5.5 c-0.39,0.49 -0.68,1.05 -0.85,1.65 c-0.17,0.6 -0.22,1.23 -0.15,1.85 v4", "M9,18 c-4.51,2 -5,-2 -7,-2")
    }
    /** Lucide's layers: one picture coming in over another. */
    val Transitions by lazy {
        line("Transitions", "M12.83,2.18 a2,2 0 0 0 -1.66,0 L2.6,6.08 a1,1 0 0 0 0,1.83 l8.58,3.91 a2,2 0 0 0 1.66,0 l8.58,-3.9 a1,1 0 0 0 0,-1.83 Z", "M2,12 l9.17,4.17 a2,2 0 0 0 1.66,0 L22,12", "M2,17 l9.17,4.17 a2,2 0 0 0 1.66,0 L22,17")
    }
    /** Lucide's refresh-cw: do it again. */
    val Retry by lazy { line("Retry", "M3,12 a9,9 0 0 1 9,-9 a9.75,9.75 0 0 1 6.74,2.74 L21,8", "M21,3 v5 h-5", "M21,12 a9,9 0 0 1 -9,9 a9.75,9.75 0 0 1 -6.74,-2.74 L3,16", "M8,16 H3 v5") }
    /** Lucide's x: closes a card. */
    val Close by lazy { line("Close", "M18,6 L6,18", "M6,6 L18,18") }
    /** A file going up into a tray: "bring your own" for the button's glyph. */
    val Upload by lazy { line("Upload", "M12,15 V4", "M8,8 l4,-4 l4,4", "M4,15 v4 a1,1 0 0 0 1,1 h14 a1,1 0 0 0 1,-1 v-4") }
    /** A bin: deleting an uploaded font or a wallpaper. */
    val Delete by lazy { line("Delete", "M3,6 h18", "M19,6 v14 a2,2 0 0 1 -2,2 H7 a2,2 0 0 1 -2,-2 V6", "M8,6 V4 a2,2 0 0 1 2,-2 h4 a2,2 0 0 1 2,2 v2", "M10,11 v6", "M14,11 v6") }
    /** Lucide's rectangle-vertical and rectangle-horizontal: the shape is the choice. */
    val Portrait by lazy { line("Portrait", "M8,2 h8 a2,2 0 0 1 2,2 v16 a2,2 0 0 1 -2,2 H8 a2,2 0 0 1 -2,-2 V4 a2,2 0 0 1 2,-2 Z") }
    val Landscape by lazy { line("Landscape", "M4,6 h16 a2,2 0 0 1 2,2 v8 a2,2 0 0 1 -2,2 H4 a2,2 0 0 1 -2,-2 V8 a2,2 0 0 1 2,-2 Z") }
    val Play by lazy { line("Play", "M7,4 L19,12 L7,20 Z") }
    val Home by lazy { line("Home", "M3,10.5 L12,3 L21,10.5 V20 a1,1 0 0 1 -1,1 h-5 v-6 H9 v6 H4 a1,1 0 0 1 -1,-1 Z") }
    val Wallpaper by lazy {
        line("Wallpaper", "M5,4 h14 a2,2 0 0 1 2,2 v12 a2,2 0 0 1 -2,2 H5 a2,2 0 0 1 -2,-2 V6 a2,2 0 0 1 2,-2 Z", "M21,16 l-5,-5 l-9,9", "M9,8 a2,2 0 1 0 0.01,0 Z")
    }
    val Widgets by lazy {
        line("Widgets", "M4,3 h6 a1,1 0 0 1 1,1 v6 a1,1 0 0 1 -1,1 H4 a1,1 0 0 1 -1,-1 V4 a1,1 0 0 1 1,-1 Z", "M14,3 h6 a1,1 0 0 1 1,1 v6 a1,1 0 0 1 -1,1 h-6 a1,1 0 0 1 -1,-1 V4 a1,1 0 0 1 1,-1 Z", "M4,13 h6 a1,1 0 0 1 1,1 v6 a1,1 0 0 1 -1,1 H4 a1,1 0 0 1 -1,-1 v-6 a1,1 0 0 1 1,-1 Z", "M14,13 h6 a1,1 0 0 1 1,1 v6 a1,1 0 0 1 -1,1 h-6 a1,1 0 0 1 -1,-1 v-6 a1,1 0 0 1 1,-1 Z")
    }

    /** A capsule with the camera in it: a pill alone would read as a button. */
    val Island by lazy { line("Island", "M6,8 h12 a4,4 0 0 1 0,8 H6 a4,4 0 0 1 0,-8 Z", "M17,10.4 a1.6,1.6 0 1 0 0.01,0 Z") }
    val Palette by lazy {
        line("Palette", "M12,3 a9,9 0 1 0 0,18 c1.1,0 1.6,-0.8 1.6,-1.6 c0,-0.5 -0.2,-0.9 -0.5,-1.2 c-0.3,-0.3 -0.5,-0.7 -0.5,-1.2 c0,-0.9 0.7,-1.6 1.6,-1.6 H16 a5,5 0 0 0 5,-5 c0,-4 -4,-7.4 -9,-7.4 Z", "M7.5,10 a1,1 0 1 0 0.01,0 Z", "M10,6.5 a1,1 0 1 0 0.01,0 Z", "M14.5,6.5 a1,1 0 1 0 0.01,0 Z")
    }
    val Drawer by lazy { line("Drawer", "M4,4 h4 v4 H4 Z M10,4 h4 v4 h-4 Z M16,4 h4 v4 h-4 Z M4,10 h4 v4 H4 Z M10,10 h4 v4 h-4 Z M16,10 h4 v4 h-4 Z", "M8,19 l4,-3 l4,3") }
    /** A phone: Android's own settings, outside the launcher. */
    val System by lazy { line("System", "M8,2 h8 a2,2 0 0 1 2,2 v16 a2,2 0 0 1 -2,2 h-8 a2,2 0 0 1 -2,-2 v-16 a2,2 0 0 1 2,-2 Z", "M11,18 h2") }
    val Search by lazy { line("Search", "M11,4 a7,7 0 1 0 0.01,0 Z", "M20,20 l-4,-4") }
    val Gestures by lazy {
        line("Gestures", "M9,11 V5.5 a1.5,1.5 0 0 1 3,0 V10 m0,-1.5 a1.5,1.5 0 0 1 3,0 V11 m0,-1 a1.5,1.5 0 0 1 3,0 v4.5 A6.5,6.5 0 0 1 11.5,21 h-0.6 a6,6 0 0 1 -4.6,-2.2 l-2.7,-3.3 a1.5,1.5 0 0 1 2.3,-1.9 L9,16")
    }
    val Droplet by lazy { line("Colours", "M12,3 c0,0 6,6.5 6,11 a6,6 0 0 1 -12,0 c0,-4.5 6,-11 6,-11 Z") }
    val Shape by lazy { line("Shape", "M9,4 h6 a5,5 0 0 1 5,5 v6 a5,5 0 0 1 -5,5 H9 a5,5 0 0 1 -5,-5 V9 a5,5 0 0 1 5,-5 Z") }
    val Layout by lazy { line("Layout", "M5,3 h14 a2,2 0 0 1 2,2 v14 a2,2 0 0 1 -2,2 H5 a2,2 0 0 1 -2,-2 V5 a2,2 0 0 1 2,-2 Z", "M15,3 v18", "M3,12 h12") }
    val Rail by lazy { line("Rail", "M17,4 h2 v3 h-2 Z M17,10.5 h2 v3 h-2 Z M17,17 h2 v3 h-2 Z", "M4,4 h9 v7 H4 Z M4,14 h9 v6 H4 Z") }
    val Panels by lazy { line("Panels", "M5,3 h14 a2,2 0 0 1 2,2 v14 a2,2 0 0 1 -2,2 H5 a2,2 0 0 1 -2,-2 V5 a2,2 0 0 1 2,-2 Z", "M7,7 h10 v5 H7 Z") }
    val Tune by lazy { line("Controls", "M4,6 h9 M17,6 h3 M4,12 h3 M11,12 h9 M4,18 h11 M19,18 h1", "M15,4 v4 M9,10 v4 M17,16 v4") }
    val Target by lazy { line("Applies to", "M12,3 a9,9 0 1 0 0.01,0 Z", "M12,8 a4,4 0 1 0 0.01,0 Z") }
    val Depth by lazy { line("Depth effect", "M3,7 h12 v12 H3 Z", "M9,3 h12 v12 h-6") }
    val Slideshow by lazy { line("Slideshow", "M12,3 a9,9 0 1 0 0.01,0 Z", "M10,8.5 v7 l6,-3.5 Z") }
    val Clock by lazy { line("Clock", "M12,3 a9,9 0 1 0 0.01,0 Z", "M12,7 v5 l3,2") }
    /** The launcher's own widgets, for the picker (Lucide's cloud-sun, calendar, timer, alarm-clock, battery, hourglass). */
    val Weather by lazy { line("Weather", "M12,2 v2", "M4.93,4.93 l1.41,1.41", "M20,12 h2", "M19.07,4.93 l-1.41,1.41", "M15.947,12.65 a4,4 0 0 0 -5.925,-4.128", "M13,22 H7 a5,5 0 1 1 4.9,-6 H13 a3,3 0 0 1 0,6 Z") }
    val Agenda by lazy { line("Agenda", "M5,4 h14 a2,2 0 0 1 2,2 v14 a2,2 0 0 1 -2,2 H5 a2,2 0 0 1 -2,-2 V6 a2,2 0 0 1 2,-2 Z", "M8,2 v4", "M16,2 v4", "M3,10 h18") }
    val Timer by lazy { line("Timer", "M10,2 h4", "M12,14 l3,-3", "M12,6 a8,8 0 1 0 0.01,0 Z") }
    val Alarm by lazy { line("Alarm", "M12,5 a8,8 0 1 0 0.01,0 Z", "M12,9 v4 l2,2", "M5,3 L2,6", "M22,6 l-3,-3") }
    val Battery by lazy { line("Battery", "M4,7 h12 a2,2 0 0 1 2,2 v6 a2,2 0 0 1 -2,2 H4 a2,2 0 0 1 -2,-2 V9 a2,2 0 0 1 2,-2 Z", "M22,11 v2") }
    val Countdown by lazy { line("Countdown", "M5,22 h14", "M5,2 h14", "M17,22 v-4.2 a2,2 0 0 0 -0.6,-1.4 L12,12 l-4.4,4.4 a2,2 0 0 0 -0.6,1.4 V22", "M7,2 v4.2 a2,2 0 0 0 0.6,1.4 L12,12 l4.4,-4.4 a2,2 0 0 0 0.6,-1.4 V2") }
    val Typeface by lazy { line("Typeface", "M4,19 L9,5 L14,19 M6,14 h6", "M17,19 v-5 a2.5,2.5 0 0 0 -5,0", "M20,19 v-6") }
    val Tap by lazy { line("Tap", "M12,3 v2 M6.5,5.5 l1.4,1.4 M17.5,5.5 l-1.4,1.4", "M12,9 a3,3 0 0 1 3,3 v6 a3,3 0 0 1 -6,0 v-6 a3,3 0 0 1 3,-3 Z") }
    val Calendar by lazy { line("Date", "M5,5 h14 a2,2 0 0 1 2,2 v12 a2,2 0 0 1 -2,2 H5 a2,2 0 0 1 -2,-2 V7 a2,2 0 0 1 2,-2 Z", "M3,10 h18 M8,3 v4 M16,3 v4") }
    val Artwork by lazy { line("Artwork", "M5,3 h14 a2,2 0 0 1 2,2 v14 a2,2 0 0 1 -2,2 H5 a2,2 0 0 1 -2,-2 V5 a2,2 0 0 1 2,-2 Z", "M10,9 v6 a2,2 0 1 1 -2,-2 h2 M10,9 l6,-2 v6 a2,2 0 1 1 -2,-2 h2") }
    val Eye by lazy { line("Shows", "M2,12 c2.5,-4.5 6,-7 10,-7 s7.5,2.5 10,7 c-2.5,4.5 -6,7 -10,7 s-7.5,-2.5 -10,-7 Z", "M12,9 a3,3 0 1 0 0.01,0 Z") }
    val Ruler by lazy { line("Size", "M3,15 L15,3 l6,6 L9,21 Z", "M7,11 l2,2 M10,8 l2,2 M13,5 l2,2") }
    val Globe by lazy { line("Web", "M12,3 a9,9 0 1 0 0.01,0 Z", "M3,12 h18", "M12,3 c2.5,2.5 3.5,5.5 3.5,9 s-1,6.5 -3.5,9 c-2.5,-2.5 -3.5,-5.5 -3.5,-9 s1,-6.5 3.5,-9 Z") }

    // Phone actions (Lucide's flashlight, sun, volume-2, bell-ring, skip-forward, skip-back, lock).
    val Torch by lazy { line("Torch", "M18,6 c0,2 -2,2 -2,4 v10 a2,2 0 0 1 -2,2 h-4 a2,2 0 0 1 -2,-2 V10 c0,-2 -2,-2 -2,-4 V2 h12 Z", "M6,6 h12", "M12,12 v0.01") }
    val Brightness by lazy {
        line("Torch brightness", "M12,8 a4,4 0 1 0 0.01,0 Z", "M12,2 v2 M12,20 v2 M4.93,4.93 l1.41,1.41 M17.66,17.66 l1.41,1.41 M2,12 h2 M20,12 h2 M6.34,17.66 l-1.41,1.41 M19.07,4.93 l-1.41,1.41")
    }
    val Volume by lazy {
        line("Volume", "M11,4.7 a0.7,0.7 0 0 0 -1.2,-0.5 L6.4,7.6 A1.4,1.4 0 0 1 5.4,8 H3 a1,1 0 0 0 -1,1 v6 a1,1 0 0 0 1,1 h2.4 a1.4,1.4 0 0 1 1,0.4 l3.4,3.4 A0.7,0.7 0 0 0 11,19.3 Z", "M16,9 a5,5 0 0 1 0,6", "M19.4,18.4 a9,9 0 0 0 0,-12.8")
    }
    val Ringer by lazy {
        line("Ring or vibrate", "M10.3,21 a2,2 0 0 0 3.4,0", "M22,8 c0,-2.3 -0.8,-4.3 -2,-6", "M4,2 C2.8,3.7 2,5.7 2,8", "M3.3,15.3 A1,1 0 0 0 4,17 h16 a1,1 0 0 0 0.7,-1.7 C19.4,14 18,12.5 18,8 A6,6 0 0 0 6,8 c0,4.5 -1.4,6 -2.7,7.3 Z")
    }
    val PlayPause by lazy { line("Play or pause", "M4,5 L11,12 L4,19 Z", "M15,5 v14", "M20,5 v14") }
    val NextTrack by lazy { line("Next track", "M5,4 L15,12 L5,20 Z", "M19,5 v14") }
    val PreviousTrack by lazy { line("Previous track", "M19,20 L9,12 L19,4 Z", "M5,19 V5") }
    val Lock by lazy { line("Lock", "M5,11 h14 a2,2 0 0 1 2,2 v7 a2,2 0 0 1 -2,2 H5 a2,2 0 0 1 -2,-2 v-7 a2,2 0 0 1 2,-2 Z", "M7,11 V7 a5,5 0 0 1 10,0 v4") }

    /** Six dots: the handle a row is dragged by. */
    val Grip by lazy {
        line("Drag", "M9,6 h0.01 M15,6 h0.01 M9,12 h0.01 M15,12 h0.01 M9,18 h0.01 M15,18 h0.01")
    }
    val Info by lazy { line("About", "M12,3 a9,9 0 1 0 0.01,0 Z", "M12,11 v6", "M12,7.5 v0.5") }
    val Export by lazy { line("Export", "M12,4 v11", "M8,11 l4,4 l4,-4", "M4,15 v4 a1,1 0 0 0 1,1 h14 a1,1 0 0 0 1,-1 v-4") }
    val Reset by lazy { line("Reset", "M4,12 a8,8 0 1 0 2.4,-5.7", "M4,4 v4.5 h4.5") }
    val Heart by lazy {
        line("Support", "M12,20 C5,15.5 3,12 3,9 a4.5,4.5 0 0 1 9,-2 a4.5,4.5 0 0 1 9,2 c0,3 -2,6.5 -9,11 Z")
    }
    val Shuffle by lazy {
        line("Random wallpaper", "M18,14 l4,4 l-4,4", "M18,2 l4,4 l-4,4", "M2,18 h1.973 a4,4 0 0 0 3.3,-1.7 l5.454,-8.6 a4,4 0 0 1 3.3,-1.7 H22", "M2,6 h1.972 a4,4 0 0 1 3.6,2.2", "M22,18 h-6.041 a4,4 0 0 1 -3.3,-1.8 l-0.359,-0.45")
    }
    val Experimental by lazy {
        line("Experimental", "M14,2 v6 a2,2 0 0 0 0.245,0.96 l5.51,10.08 A2,2 0 0 1 18,22 H6 a2,2 0 0 1 -1.755,-2.96 l5.51,-10.08 A2,2 0 0 0 10,8 V2", "M6.453,15 h11.094", "M8.5,2 h7")
    }
    val Layers by lazy { line("Icons", "M12,3 l9,5 l-9,5 l-9,-5 Z", "M3,13 l9,5 l9,-5") }
}

internal fun line(name: String, vararg paths: String): ImageVector {
    val builder = ImageVector.Builder(
        name = name,
        defaultWidth = SIZE,
        defaultHeight = SIZE,
        viewportWidth = VIEWPORT,
        viewportHeight = VIEWPORT,
    )
    for (path in paths) {
        builder.addPath(
            pathData = addPathNodes(path),
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = STROKE,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
    return builder.build()
}

private val SIZE = 24.dp
private const val VIEWPORT = 24f
private const val STROKE = 1.8f
