package com.openvuture.palvera

import android.app.Activity
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.openvuture.palvera.launcher.WidgetChoice
import com.openvuture.palvera.ui.PalveraViewModel

/** A field of HomeActivity because result launchers must register before the activity starts. */
class WidgetBindingFlow(
    private val activity: ComponentActivity,
    private val viewModel: () -> PalveraViewModel,
) {
    private var pendingWidgetId: Int? = null

    private val widgetConsent = activity.registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val id = pendingWidgetId ?: return@registerForActivityResult
        if (result.resultCode == Activity.RESULT_OK) finishAddingWidget(id) else abandonWidget(id)
    }

    fun onActivityResult(requestCode: Int, resultCode: Int) {
        if (requestCode != REQUEST_CONFIGURE_WIDGET) return

        val id = pendingWidgetId ?: return
        if (resultCode == Activity.RESULT_OK) {
            viewModel().widgets.placeWidget(id)
            pendingWidgetId = null
        } else {
            abandonWidget(id)
        }
    }

    /** Every path not ending on the home screen frees the id; an abandoned id stays in the host forever. */
    fun addWidget(choice: WidgetChoice) {
        val id = viewModel().widgets.allocateWidgetId()
        pendingWidgetId = id

        if (viewModel().widgets.bindWidget(id, choice)) {
            finishAddingWidget(id)
            return
        }

        val consent = viewModel().widgets.widgetConsentIntent(id, choice)
        if (consent == null) {
            abandonWidget(id)
            return
        }
        widgetConsent.launch(consent)
    }

    private fun finishAddingWidget(appWidgetId: Int) {
        if (!viewModel().widgets.widgetNeedsConfiguration(appWidgetId)) {
            viewModel().widgets.placeWidget(appWidgetId)
            pendingWidgetId = null
            return
        }
        if (!viewModel().widgets.startWidgetConfiguration(activity, appWidgetId, REQUEST_CONFIGURE_WIDGET)) {
            // Its setup screen refused to open, so the widget would arrive unconfigured.
            abandonWidget(appWidgetId)
        }
    }

    private fun abandonWidget(appWidgetId: Int) {
        viewModel().widgets.releaseWidget(appWidgetId)
        pendingWidgetId = null
    }

    private companion object {
        const val REQUEST_CONFIGURE_WIDGET = 1
    }
}
