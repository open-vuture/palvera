package com.openvuture.palvera.ui.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R

/** What each setup card does when it is answered. Each callback moves the flow on itself. */
class SetupActions(
    val onStart: () -> Unit,
    /** Leaves the questions; the tour still follows. */
    val onSkipSetup: () -> Unit,
    val onNotNow: () -> Unit,
    val onRequestHomeRole: () -> Unit,
    val onTurnOnLiveWallpaper: () -> Unit,
    val onAllowContacts: () -> Unit,
    val onAllowNotifications: () -> Unit,
    val onAllowNetwork: () -> Unit,
    val choices: SetupChoices,
)

@Composable
fun FirstStartSetup(screen: FirstStartScreen.Setup, actions: SetupActions) {
    val notNow = stringResource(R.string.first_start_not_now)
    val count: (@Composable () -> Unit)? = screen.permissionSteps.indexOf(screen.step)
        .takeIf { it >= 0 }
        ?.let { index -> { StepCount(index + 1, screen.permissionSteps.size) } }

    when (screen.step) {
        SetupStep.Welcome -> FirstStartCard(
            title = stringResource(R.string.first_start_welcome_title),
            paragraphs = paragraphs(R.string.first_start_welcome_text),
            actions = CardActions(
                stringResource(R.string.first_start_skip_setup), actions.onSkipSetup,
                stringResource(R.string.first_start_start), actions.onStart,
            ),
        )
        SetupStep.Theme -> ThemeCard(actions.choices)
        SetupStep.Icons -> IconsCard(actions.choices)
        SetupStep.Hand -> HandCard(actions.choices)
        SetupStep.HomeRole -> FirstStartCard(
            title = stringResource(R.string.first_start_home_title),
            paragraphs = paragraphs(R.string.first_start_home_text),
            actions = CardActions(notNow, actions.onNotNow, stringResource(R.string.first_start_home_set), actions.onRequestHomeRole),
            titleEnd = count,
        )
        SetupStep.LiveWallpaper -> FirstStartCard(
            title = stringResource(R.string.first_start_live_title),
            paragraphs = paragraphs(R.string.first_start_live_text),
            actions = CardActions(notNow, actions.onNotNow, stringResource(R.string.first_start_turn_on), actions.onTurnOnLiveWallpaper),
            titleEnd = count,
        )
        SetupStep.Contacts -> FirstStartCard(
            title = stringResource(R.string.first_start_contacts_title),
            paragraphs = paragraphs(R.string.first_start_contacts_text),
            actions = CardActions(notNow, actions.onNotNow, stringResource(R.string.first_start_allow), actions.onAllowContacts),
            titleEnd = count,
        )
        SetupStep.Notifications -> FirstStartCard(
            title = stringResource(R.string.first_start_notifications_title),
            paragraphs = paragraphs(R.string.first_start_notifications_text),
            actions = CardActions(notNow, actions.onNotNow, stringResource(R.string.first_start_allow), actions.onAllowNotifications),
            titleEnd = count,
        )
        SetupStep.Network -> FirstStartCard(
            title = stringResource(R.string.first_start_network_title),
            paragraphs = paragraphs(R.string.first_start_network_text, R.string.first_start_network_where),
            actions = CardActions(notNow, actions.onNotNow, stringResource(R.string.first_start_open_settings), actions.onAllowNetwork),
            titleEnd = count,
        )
    }
}
