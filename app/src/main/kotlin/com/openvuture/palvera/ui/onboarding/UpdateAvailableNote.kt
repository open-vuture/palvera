package com.openvuture.palvera.ui.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.ui.UpdateStep

/** The same card as [UpdateNote], one step earlier: the version is out but not installed yet. */
@Composable
fun UpdateAvailableNote(
    versionName: String,
    step: UpdateStep,
    canDownload: Boolean,
    onLater: () -> Unit,
    onCancel: () -> Unit,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onOpenPage: () -> Unit,
) {
    val later = stringResource(R.string.update_available_later)
    val isDownloaded = step is UpdateStep.Ready || step is UpdateStep.Installing
    val first = if (isDownloaded) R.string.update_available_downloaded else R.string.update_available_version
    val second = when (step) {
        UpdateStep.DownloadFailed -> R.string.update_download_failed
        UpdateStep.InstallFailed -> R.string.update_install_failed
        else -> R.string.update_available_keeps
    }
    // The buttons change in place; the card itself never moves while the APK comes in.
    val actions = when (step) {
        is UpdateStep.Downloading ->
            CardActions(stringResource(R.string.update_cancel), onCancel, stringResource(R.string.update_progress, step.percent), onMain = {})
        is UpdateStep.Ready, is UpdateStep.Installing ->
            CardActions(later, onLater, stringResource(R.string.update_install), onInstall)
        UpdateStep.DownloadFailed -> CardActions(later, onLater, stringResource(R.string.update_try_again), onDownload)
        UpdateStep.InstallFailed -> CardActions(later, onLater, stringResource(R.string.update_open_page), onOpenPage)
        UpdateStep.Offered -> if (canDownload) {
            CardActions(later, onLater, stringResource(R.string.update_available_download), onDownload)
        } else {
            CardActions(later, onLater, stringResource(R.string.update_available_download), onOpenPage)
        }
    }
    FirstStartCard(
        title = stringResource(R.string.update_available_title),
        paragraphs = listOf(stringResource(first, versionName), stringResource(second)),
        actions = actions,
    )
}
