package com.novaera.focusia.ui.components

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/** Android 17 (API 37) runtime permission for traffic to local network addresses (e.g. 10.0.2.2). */
private const val ACCESS_LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"

/**
 * Asks for local network access before showing [content], so the first API calls don't time out.
 *
 * Only does anything when the permission is declared in the manifest, which is the case in debug
 * builds only (src/debug/AndroidManifest.xml, for the dev API on the host). Content is shown
 * whatever the answer; if denied, requests fail with the normal offline error.
 */
@Composable
fun LocalNetworkPermissionGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var resolved by rememberSaveable { mutableStateOf(!needsLocalNetworkPermission(context)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        resolved = true
    }
    LaunchedEffect(Unit) {
        if (!resolved) launcher.launch(ACCESS_LOCAL_NETWORK)
    }
    if (resolved) content()
}

private fun needsLocalNetworkPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < 37) return false
    if (ContextCompat.checkSelfPermission(context, ACCESS_LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED) {
        return false
    }
    val requested = runCatching {
        context.packageManager
            .getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions
    }.getOrNull().orEmpty()
    return ACCESS_LOCAL_NETWORK in requested
}
