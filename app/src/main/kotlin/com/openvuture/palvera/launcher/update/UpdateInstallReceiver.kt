package com.openvuture.palvera.launcher.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate

/** Answers the install session: hands Android's confirmation to the home screen and reports how it ended. */
class UpdateInstallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                // Started by HomeActivity while it is in front; from here it would be a blocked background start.
                confirm?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                lastConfirmation = confirm
                pendingConfirmation.value = confirm
            }
            // A self-update never gets here: Android stops the old Palvera before it could.
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                lastConfirmation = null
                pendingConfirmation.value = null
                outcomes.tryEmit(InstallOutcome.Cancelled)
            }
            else -> {
                lastConfirmation = null
                pendingConfirmation.value = null
                Log.w(TAG, "install: status $status, ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}")
                outcomes.tryEmit(InstallOutcome.Refused)
            }
        }
    }

    companion object {
        private const val TAG = "PalveraUpdate"
        private val outcomes = MutableSharedFlow<InstallOutcome>(extraBufferCapacity = 1)
        private val pendingConfirmation = MutableStateFlow<Intent?>(null)

        val installOutcomes: SharedFlow<InstallOutcome> = outcomes.asSharedFlow()

        /** Android's install dialog, not shown yet; the home screen calls [takeConfirmation] when it opens it. */
        val confirmation: StateFlow<Intent?> = pendingConfirmation.asStateFlow()

        /** The open session's dialog, for Install when the user left it unanswered. */
        @Volatile
        var lastConfirmation: Intent? = null
            private set

        fun takeConfirmation(): Intent? = pendingConfirmation.getAndUpdate { null }
    }
}

/** How a session ended when it did not end in the new version running. */
enum class InstallOutcome { Cancelled, Refused }
