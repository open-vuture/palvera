package com.openvuture.palvera.launcher

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/** Whether Palvera may post notifications; below Android 13 that needs no permission. */
fun canPostNotifications(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
