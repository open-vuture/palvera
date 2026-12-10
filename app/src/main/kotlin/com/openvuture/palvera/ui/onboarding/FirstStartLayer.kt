package com.openvuture.palvera.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable

/** What the update note does: close it, or open the changelog or support page; then the network note, if needed. */
class UpdateNoteActions(
    val versionName: String,
    val onClose: () -> Unit,
    val onWhatsNew: () -> Unit,
    val onSupport: () -> Unit,
    val onNetworkNotNow: () -> Unit,
    val onNetworkSettings: () -> Unit,
)

/** Back does nothing while a card is up, or the setup would be left half-asked. */
@Composable
fun FirstStartLayer(
    screen: FirstStartScreen,
    setup: SetupActions,
    scene: TourScene,
    tour: TourActions,
    update: UpdateNoteActions,
) {
    // System back does what the card's own Back does on a choice card, and nothing elsewhere.
    BackHandler(enabled = screen != FirstStartScreen.None) {
        if ((screen as? FirstStartScreen.Setup)?.step?.isChoice() == true) setup.choices.onBack()
    }
    when (screen) {
        FirstStartScreen.None -> Unit
        is FirstStartScreen.Setup -> FirstStartSetup(screen, setup)
        is FirstStartScreen.Tour -> FirstStartTour(screen.step, scene, tour)
        FirstStartScreen.UpdateNote -> UpdateNote(update.versionName, update.onClose, update.onWhatsNew, update.onSupport)
        FirstStartScreen.NetworkNote -> NetworkNote(update.onNetworkNotNow, update.onNetworkSettings)
    }
}
