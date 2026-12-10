package com.openvuture.palvera.launcher

import android.Manifest
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkInfo
import android.util.Log

/** Whether Palvera itself may go online; the phone being online says nothing about one app. */
object NetworkAccess {

    private const val TAG = "NetworkAccess"

    fun isBlocked(context: Context): Boolean = !hasInternetPermission(context) || isBlockedBySystem(context)

    /** GrapheneOS answers checkSelfPermission(INTERNET) with "granted" even when its Network toggle is off; the flags tell the truth. */
    private fun hasInternetPermission(context: Context): Boolean = try {
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val index = info.requestedPermissions?.indexOf(Manifest.permission.INTERNET) ?: -1
        val flags = info.requestedPermissionsFlags
        index < 0 || flags == null || flags[index] and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0
    } catch (e: PackageManager.NameNotFoundException) {
        Log.w(TAG, "network access: own package not found", e)
        true
    }

    // A firewall block leaves the permission alone; deprecated, but no other call tells an app synchronously that its own traffic is blocked.
    @Suppress("DEPRECATION")
    private fun isBlockedBySystem(context: Context): Boolean {
        val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return false
        return connectivity.activeNetworkInfo?.detailedState == NetworkInfo.DetailedState.BLOCKED
    }
}
