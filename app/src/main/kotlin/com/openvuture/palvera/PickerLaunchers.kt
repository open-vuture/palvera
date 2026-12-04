package com.openvuture.palvera

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.openvuture.palvera.data.WallpaperOrientation
import com.openvuture.palvera.data.WidgetFontRole
import com.openvuture.palvera.data.WidgetKind
import com.openvuture.palvera.launcher.canPostNotifications
import com.openvuture.palvera.launcher.home.ScreenForm
import com.openvuture.palvera.ui.FontTarget
import com.openvuture.palvera.ui.PalveraViewModel

/** System pickers; a field of HomeActivity because result launchers must register before start. */
class PickerLaunchers(
    private val activity: ComponentActivity,
    private val viewModel: () -> PalveraViewModel,
) {
    private val contactsRequest = activity.registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel().updateSettings { it.copy(search = it.search.copy(searchContacts = granted)) }
    }

    private val notificationsRequest = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    /** Photo picker grants are short-lived, so every picked picture is copied into the app. */
    private val wallpaperPicker = activity.registerForActivityResult(
        // No cap of our own: the picker's default is the platform's own limit.
        ActivityResultContracts.PickMultipleVisualMedia(),
    ) { uris ->
        // From a gallery the orientation is known; from the deck each file is sorted in a dialog.
        val orientation = pickingFor
        pickingFor = null
        if (orientation != null) viewModel().wallpaper.addFor(uris, orientation) else viewModel().wallpaper.sort(uris)
    }

    /** Plain field: lost on recreation, after which the sort dialog asks instead. */
    private var pickingFor: WallpaperOrientation? = null

    /** Any SVG file as the corner button's glyph. A document, not a photo: SVG is text. */
    private val glyphPicker = activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel().menuGlyph::import)
    }

    /** Providers report font MIME types inconsistently, so any file is offered and its signature checked. */
    private val fontPicker = activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val target = pendingFontTarget
        val forWidget = pendingFontWidget
        pendingFontTarget = null
        pendingFontWidget = null
        if (uri == null) return@registerForActivityResult
        val fields = forWidget?.split(WIDGET_FONT_SEPARATOR, limit = 3)
        val role = fields?.getOrNull(0)?.let { name -> WidgetFontRole.entries.firstOrNull { it.name == name } }
        val form = fields?.getOrNull(1)?.let { name -> ScreenForm.entries.firstOrNull { it.name == name } }
        val kind = fields?.getOrNull(2)?.let(WidgetKind::decode)
        viewModel().fonts.import(uri, target) { font ->
            if (role != null && form != null && kind != null) viewModel().widgets.restyleLook(form, kind) { it.withFont(role, font) }
        }
    }

    /** Where a font being picked goes; saved across recreation, since the picker can outlive this activity. */
    private var pendingFontTarget: FontTarget? = null

    /** `role|form|kind` of the widget a font is being picked for; saved like the target. */
    private var pendingFontWidget: String? = null

    fun requestContacts() = contactsRequest.launch(Manifest.permission.READ_CONTACTS)

    /** Refused changes nothing but the notification; preparing runs either way. */
    fun requestNotificationsIfMissing() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !canPostNotifications(activity)) {
            notificationsRequest.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun pickMenuGlyph() = glyphPicker.launch(arrayOf("image/svg+xml"))

    fun pickFont(target: FontTarget) {
        pendingFontTarget = target
        pendingFontWidget = null
        fontPicker.launch(FONT_MIME_TYPES)
    }

    /** An upload from a widget's editor goes into that widget's [role] once it is in. */
    fun pickWidgetFont(form: ScreenForm, kind: WidgetKind, role: WidgetFontRole) {
        pendingFontTarget = null
        // The shape too: the phone may turn while the picker is open.
        pendingFontWidget = listOf(role.name, form.name, kind.encode()).joinToString(WIDGET_FONT_SEPARATOR)
        fontPicker.launch(FONT_MIME_TYPES)
    }

    fun pickWallpapers(orientation: WallpaperOrientation? = null) {
        pickingFor = orientation
        wallpaperPicker.launch(
            // Videos too: they play through Palvera's live wallpaper.
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
        )
    }

    fun saveState(outState: Bundle) {
        pendingFontTarget?.let { outState.putString(STATE_FONT_TARGET, it.name) }
        pendingFontWidget?.let { outState.putString(STATE_FONT_WIDGET, it) }
    }

    fun restoreState(savedInstanceState: Bundle?) {
        pendingFontTarget = savedInstanceState?.getString(STATE_FONT_TARGET)
            ?.let { name -> FontTarget.entries.firstOrNull { it.name == name } }
        pendingFontWidget = savedInstanceState?.getString(STATE_FONT_WIDGET)
    }

    private companion object {
        const val STATE_FONT_TARGET = "pending_font_target"
        const val STATE_FONT_WIDGET = "pending_font_widget"

        const val WIDGET_FONT_SEPARATOR = "|"

        val FONT_MIME_TYPES = arrayOf("*/*")
    }
}
