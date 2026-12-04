package com.openvuture.palvera.ui

import android.app.Activity
import android.appwidget.AppWidgetHostView
import android.content.Context
import android.view.View
import com.openvuture.palvera.data.NativeWidget
import com.openvuture.palvera.data.WidgetKind
import com.openvuture.palvera.data.WidgetLook
import com.openvuture.palvera.launcher.LauncherWidgetHost
import com.openvuture.palvera.launcher.WidgetChoice
import com.openvuture.palvera.launcher.WidgetGroup
import com.openvuture.palvera.launcher.home.ScreenForm
import com.openvuture.palvera.launcher.home.WidgetBounds
import com.openvuture.palvera.ui.components.WidgetViewHost
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Hosted and native widgets: forwards to [widgetHost] or [home]; owns only the pending Undo. */
class WidgetController(
    private val widgetHost: LauncherWidgetHost,
    private val home: HomeLayoutController,
) {
    /** Starts listening while the home screen is on screen, and stops when it is not. */
    fun startWidgets() = widgetHost.startListening()

    fun stopWidgets() = widgetHost.stopListening()

    val widgetViewHost: WidgetViewHost = object : WidgetViewHost {
        override fun createView(context: Context, appWidgetId: Int) =
            widgetHost.createView(context, appWidgetId)

        override fun resize(view: View, widthDp: Int, heightDp: Int) {
            (view as? AppWidgetHostView)?.let {
                widgetHost.resize(it, widthDp, heightDp)
            }
        }
    }

    /** An IPC per call, so the picker asks for this off the main thread. */
    fun widgetGroups(): List<WidgetGroup> = widgetHost.availableByApp()

    fun widgetPreview(choice: WidgetChoice, sizePx: Int) = widgetHost.previewOf(choice, sizePx)

    fun widgetAppIcon(packageName: String, sizePx: Int) =
        widgetHost.appIconOf(packageName, sizePx)

    fun allocateWidgetId(): Int = widgetHost.allocateId()

    fun bindWidget(appWidgetId: Int, choice: WidgetChoice): Boolean =
        widgetHost.bind(appWidgetId, choice)

    fun widgetConsentIntent(appWidgetId: Int, choice: WidgetChoice) =
        widgetHost.consentIntent(appWidgetId, choice)

    fun widgetNeedsConfiguration(appWidgetId: Int): Boolean =
        widgetHost.infoFor(appWidgetId)?.configure != null

    fun startWidgetConfiguration(
        activity: Activity,
        appWidgetId: Int,
        requestCode: Int,
    ): Boolean = widgetHost.startConfigure(activity, appWidgetId, requestCode)

    /** Hands an abandoned id back, so a cancelled add leaves nothing behind in the host. */
    fun releaseWidget(appWidgetId: Int) = widgetHost.release(appWidgetId)

    fun placeWidget(appWidgetId: Int) = home.placeWidget(appWidgetId)

    fun placeNativeWidget(widget: NativeWidget) = home.placeNativeWidget(widget)

    fun removeWidget(kind: WidgetKind) = home.removeWidget(kind)

    private val _pendingUndo = MutableStateFlow<RemovedWidget?>(null)

    /** Held here, not in composition: a wallpaper change relaunches the activity and lost the Undo. */
    val pendingUndo: StateFlow<RemovedWidget?> = _pendingUndo.asStateFlow()

    /** Removes from the editor's [form]; Undo is then offered until [settleUndo]. */
    fun removeFromEditor(kind: WidgetKind, form: ScreenForm) {
        _pendingUndo.value?.let(home::settleRemoval)
        home.removeWidget(kind, form) { _pendingUndo.value = it }
    }

    fun undoRemoval() {
        val removed = _pendingUndo.value ?: return
        _pendingUndo.value = null
        home.restoreWidget(removed)
    }

    /** The Undo window closed without Undo. */
    fun settleUndo() {
        val removed = _pendingUndo.value ?: return
        _pendingUndo.value = null
        home.settleRemoval(removed)
    }

    fun resizeWidget(form: ScreenForm, kind: WidgetKind, bounds: WidgetBounds) =
        home.resizeWidget(form, kind, bounds)

    fun minimumCells(kind: WidgetKind): WidgetCells = home.minimumCells(kind)

    fun decorateWidget(kind: WidgetKind, background: Boolean, border: Boolean) =
        home.decorateWidget(kind, background, border)

    fun setWidgetOpacity(kind: WidgetKind, opacity: Float) = home.setWidgetOpacity(kind, opacity)

    /** A native widget's face, fonts or colours, on this wallpaper in this orientation. */
    fun restyleLook(form: ScreenForm, kind: WidgetKind, transform: (WidgetLook) -> WidgetLook) =
        home.restyle(form, kind) { widget -> widget.copy(look = transform(widget.look ?: WidgetLook())) }
}
