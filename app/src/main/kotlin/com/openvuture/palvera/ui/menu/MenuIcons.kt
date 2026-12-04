package com.openvuture.palvera.ui.menu

import androidx.compose.ui.graphics.vector.ImageVector
import com.openvuture.palvera.data.MenuFunction
import com.openvuture.palvera.ui.settings.SettingsIcons
import com.openvuture.palvera.ui.settings.line

/** The corner menu's line art, drawn with the settings icons' builder so they read as one set. */
internal object MenuIcons {
    val Dots by lazy {
        line("Dots", "M5,11 a1,1 0 1 0 0.01,0 Z", "M12,11 a1,1 0 1 0 0.01,0 Z", "M19,11 a1,1 0 1 0 0.01,0 Z")
    }
    val Grid by lazy {
        line("Grid", "M4,4 h6 v6 H4 Z", "M14,4 h6 v6 h-6 Z", "M4,14 h6 v6 H4 Z", "M14,14 h6 v6 h-6 Z")
    }
    val Plus by lazy { line("Plus", "M12,5 v14", "M5,12 h14") }
    val Lines by lazy { line("Lines", "M4,7 h16", "M4,12 h16", "M4,17 h16") }
    val Star by lazy {
        line("Star", "M12,3 l2.6,5.6 l6.1,0.7 l-4.5,4.2 l1.2,6 L12,16.6 L6.6,19.5 l1.2,-6 L3.3,9.3 l6.1,-0.7 Z")
    }
    val Close by lazy { line("Close", "M6,6 l12,12", "M18,6 L6,18") }
    val Pencil by lazy { line("Edit", "M4,20 h4 L19,9 l-4,-4 L4,16 Z") }

    /** Lucide's "settings" gear (ISC, `app/src/main/assets/licences/ISC-lucide.txt`). */
    val Gear by lazy {
        line(
            "Settings",
            "M9.671 4.136a2.34 2.34 0 0 1 4.659 0 2.34 2.34 0 0 0 3.319 1.915 2.34 2.34 0 0 1 2.33 4.033 " +
                "2.34 2.34 0 0 0 0 3.831 2.34 2.34 0 0 1-2.33 4.033 2.34 2.34 0 0 0-3.319 1.915 2.34 2.34 0 0 1-4.659 0 " +
                "2.34 2.34 0 0 0-3.32-1.915 2.34 2.34 0 0 1-2.33-4.033 2.34 2.34 0 0 0 0-3.831A2.34 2.34 0 0 1 6.35 6.051 " +
                "2.34 2.34 0 0 0 3.319-1.915",
            "M12,9 a3,3 0 1 0 0.01,0 Z",
        )
    }
}

internal fun MenuFunction.icon(): ImageVector = when (this) {
    MenuFunction.Settings -> MenuIcons.Gear
    MenuFunction.Wallpaper -> SettingsIcons.Wallpaper
    MenuFunction.EditHome -> MenuIcons.Pencil
    MenuFunction.AppsAndSearch -> SettingsIcons.Search
}
