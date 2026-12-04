package com.openvuture.palvera.ui

import com.openvuture.palvera.data.WidgetKind
import com.openvuture.palvera.ui.settings.SettingsSection

/** Which panel is up; in the view model because a wallpaper change relaunches the activity. */
sealed interface Overlay {
    data object None : Overlay
    data object Search : Overlay

    /** Settings plus the section in view, kept here so a wallpaper relaunch does not reset it. */
    data class Settings(val section: SettingsSection? = null) : Overlay

    /** One widget's own editor, over the home screen, which stays composed underneath. */
    data class WidgetEditor(val kind: WidgetKind) : Overlay

    data object WallpaperDeck : Overlay

    data object PickWidget : Overlay
    data class ContextMenu(val componentKey: String) : Overlay
    data class Rename(val componentKey: String) : Overlay
    data class ChangeIcon(val componentKey: String) : Overlay
    data class EditTags(val componentKey: String) : Overlay
}
