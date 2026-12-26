package com.proxy.app.ui

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.proxy.app.capture.ProxyAccessibilityService

private val permissions = buildList {
    add(Manifest.permission.RECORD_AUDIO)
    add(Manifest.permission.CALL_PHONE)
    add(Manifest.permission.READ_PHONE_STATE)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
}

@Composable
fun SetupScreen() {
    val context = LocalContext.current
    val roles = remember { context.getSystemService(RoleManager::class.java) }
    var isDialer by remember { mutableStateOf(false) }
    var hasPermissions by remember { mutableStateOf(false) }
    val accessibilityOn by ProxyAccessibilityService.isConnected.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        isDialer = roles.isRoleHeld(RoleManager.ROLE_DIALER)
        hasPermissions = permissions.all(context::isGranted)
        onPauseOrDispose {}
    }
    val askRole = rememberLauncherForActivityResult(StartActivityForResult()) {}
    val askPermissions = rememberLauncherForActivityResult(RequestMultiplePermissions()) {}

    Text("Do these before you place a test call.", style = MaterialTheme.typography.titleMedium)
    Step("1. Make Proxy the phone app", "It can then place calls and press keys.", isDialer) {
        askRole.launch(roles.createRequestRoleIntent(RoleManager.ROLE_DIALER))
    }
    Step("2. Allow microphone, phone and notifications", "Needed to record and show calls.", hasPermissions) {
        askPermissions.launch(permissions.toTypedArray())
    }
    Step(
        "3. Turn on Proxy call listening",
        "Open Accessibility, find Proxy and turn it on. Proxy does not read your screen.",
        accessibilityOn,
    ) {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }
    if (!accessibilityOn) {
        Text("Switch greyed out? Open app info, tap the three dots, then Allow restricted settings.")
        TextButton(onClick = { context.startActivity(context.appInfoIntent()) }) { Text("Open app info") }
    }
    CapturePanel(startLabel = "Check the microphone without a call")
}

@Composable
private fun Step(title: String, detail: String, done: Boolean, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail)
            if (done) {
                Text("Done", color = MaterialTheme.colorScheme.primary)
            } else {
                Button(onClick = onClick) { Text("Set up") }
            }
        }
    }
}

private fun Context.isGranted(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

private fun Context.appInfoIntent(): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
