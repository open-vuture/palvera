package com.openvuture.palvera

import android.Manifest
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import com.openvuture.palvera.launcher.AppListEntry
import com.openvuture.palvera.launcher.NetworkAccess
import com.openvuture.palvera.launcher.canPostNotifications
import com.openvuture.palvera.ui.Overlay
import com.openvuture.palvera.ui.PalveraViewModel
import com.openvuture.palvera.ui.onboarding.FirstStartFacts
import com.openvuture.palvera.ui.onboarding.SetupActions
import com.openvuture.palvera.ui.onboarding.SetupChoices
import com.openvuture.palvera.ui.onboarding.TourActions
import com.openvuture.palvera.ui.onboarding.UpdateNoteActions
import com.openvuture.palvera.ui.settings.SettingsSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Result launchers must be registered before the activity starts, hence an activity field. */
class FirstStartLaunchers(
    private val activity: ComponentActivity,
    private val viewModel: () -> PalveraViewModel,
) {
    private val flow get() = viewModel().firstStart

    private val askedAndroid = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        flow.onAnswered(facts())
    }

    private val askedContacts = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel().updateSettings { it.copy(search = it.search.copy(searchContacts = granted)) }
        flow.onAnswered(facts())
    }

    /** Refused only means no progress notice and a silent timer; the flow moves on either way. */
    private val askedNotifications = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        flow.onAnswered(facts())
    }

    /** First call per process decides what opens, after settings load, so user choices apply. */
    fun onLauncherStarted() {
        activity.lifecycleScope.launch {
            viewModel().uiState.first { !it.loading }
            // Before resumed, background limits (data saver, standby) can still report the network as blocked.
            activity.withResumed {}
            flow.onLauncherStarted(isFreshInstall(), facts())
        }
    }

    val setup = SetupActions(
        onStart = { flow.nextSetupCard(facts()) },
        onSkipSetup = { flow.skipSetup(facts()) },
        onNotNow = { flow.nextSetupCard(facts()) },
        onRequestHomeRole = { if (flow.startAsking()) ask(homeRoleIntent()) },
        onTurnOnLiveWallpaper = { if (flow.startAsking()) ask(viewModel().wallpaper.liveWallpaperIntent()) },
        onAllowContacts = { if (flow.startAsking()) askedContacts.launch(Manifest.permission.READ_CONTACTS) },
        // No dialog exists for it: the switch is on Palvera's page in the system settings.
        onAllowNetwork = { if (flow.startAsking()) ask(appDetailsIntent()) },
        onAllowNotifications = {
            // The card only shows on Android 13 and up, where the permission exists.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && flow.startAsking()) {
                askedNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        choices = SetupChoices(
            theme = { viewModel().uiState.value.settings.appearance.theme },
            iconLook = { viewModel().icons.iconLook() },
            hand = { viewModel().uiState.value.settings.homeScreen.hand },
            // Read late: this object is built before the activity can reach its view model.
            iconColors = { viewModel().icons.iconColors },
            iconSamples = { look, edge -> withContext(Dispatchers.Default) { viewModel().icons.iconLookSamples(look, edge) } },
            // Each writes only a change: an unchanged Next must not redraw every icon.
            onTheme = { theme ->
                if (theme != viewModel().uiState.value.settings.appearance.theme) {
                    viewModel().updateSettings { it.copy(appearance = it.appearance.copy(theme = theme)) }
                }
                flow.nextSetupCard(facts())
            },
            onIconLook = { look ->
                viewModel().icons.setIconLook(look)
                flow.nextSetupCard(facts())
            },
            onHand = { hand ->
                if (hand != viewModel().uiState.value.settings.homeScreen.hand) {
                    viewModel().updateSettings { it.copy(homeScreen = it.homeScreen.copy(hand = hand)) }
                }
                flow.nextSetupCard(facts())
            },
            onBack = { flow.previousSetupCard(facts()) },
        ),
    )

    val tour = TourActions(
        onNext = { flow.nextTourCard(facts()) },
        onSkip = { flow.finish() },
        onTurnOnAlphabet = {
            viewModel().updateSettings { it.copy(alphabet = it.alphabet.copy(enabled = true)) }
            flow.nextTourCard(facts())
        },
        onOpenGestures = {
            flow.finish()
            viewModel().showOverlay(Overlay.Settings(SettingsSection.Gestures))
        },
        onDone = { flow.finish() },
    )

    fun updateNote(onOpenPage: (String) -> Unit, supportUrl: String) = UpdateNoteActions(
        versionName = BuildConfig.VERSION_NAME,
        onClose = { flow.closeUpdateNote() },
        // The note stays open behind the page; only its X leads on to the support note.
        onWhatsNew = { onOpenPage(CHANGELOG_URL) },
        onGithub = { onOpenPage(GITHUB_URL) },
        onSupportClose = { flow.closeSupportNote(facts()) },
        onSupport = {
            flow.closeSupportNote(facts())
            onOpenPage(supportUrl)
        },
        onShop = {
            flow.closeSupportNote(facts())
            onOpenPage(SHOP_URL)
        },
        onNetworkNotNow = { flow.closeNetworkNote() },
        onNetworkSettings = {
            flow.closeNetworkNote()
            ask(appDetailsIntent())
        },
    )

    fun startAgain() {
        viewModel().showOverlay(Overlay.None)
        flow.startAgain(facts())
    }

    fun facts(): FirstStartFacts {
        val settings = viewModel().uiState.value.settings
        return FirstStartFacts(
            isHomeApp = isHomeApp(),
            isLiveWallpaperOn = viewModel().wallpaper.liveActive.value,
            hasContactsAccess = viewModel().hasContactPermission(),
            canNotify = canPostNotifications(activity),
            hasNetwork = !NetworkAccess.isBlocked(activity),
            isUpdateCheckOn = viewModel().update.isEnabled.value,
            isAlphabetOn = settings.alphabet.enabled,
            hasCornerButton = !settings.menu.hideButton,
        )
    }

    /** The role itself where there is one: the resolved default says nothing while none is chosen. */
    private fun isHomeApp(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roles = activity.getSystemService(RoleManager::class.java)
            if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_HOME)) return roles.isRoleHeld(RoleManager.ROLE_HOME)
        }
        return AppListEntry.isPalveraTheHome(activity)
    }

    /** Android 10 and up ask in a dialog of their own; before, only the home settings page can. */
    private fun homeRoleIntent(): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roles = activity.getSystemService(RoleManager::class.java)
            if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_HOME)) {
                return roles.createRequestRoleIntent(RoleManager.ROLE_HOME)
            }
        }
        return Intent(Settings.ACTION_HOME_SETTINGS)
    }

    private fun appDetailsIntent() =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", activity.packageName, null))

    private fun ask(intent: Intent) {
        try {
            askedAndroid.launch(intent)
        } catch (e: ActivityNotFoundException) {
            // A phone without the screen has nothing to ask; the card moves on rather than sticking.
            Log.w(TAG, "first start: nothing answers ${intent.action}", e)
            flow.onAnswered(facts())
        }
    }

    /** Installed and never updated since: an update keeps its first install time. */
    private fun isFreshInstall(): Boolean = try {
        val info = activity.packageManager.getPackageInfo(activity.packageName, 0)
        info.firstInstallTime == info.lastUpdateTime
    } catch (e: PackageManager.NameNotFoundException) {
        Log.w(TAG, "first start: own package not found", e)
        false
    }

    private companion object {
        const val TAG = "FirstStart"
        const val CHANGELOG_URL = "https://openvuture.com/en/projects/palvera/changelog/"
        const val GITHUB_URL = "https://github.com/open-vuture/palvera"
        const val SHOP_URL = "https://openvuture.com/en/shop/"
    }
}
