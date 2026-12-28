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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.proxy.app.R
import com.proxy.app.agent.ApiKeyStore
import com.proxy.app.agent.ProxyAccessibilityService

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

    Text(stringResource(R.string.setup_intro), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.headlineMedium)
    AppLanguage()
    Step(1, stringResource(R.string.setup_dialer), stringResource(R.string.setup_dialer_detail), isDialer) {
        SetUpButton { askRole.launch(roles.createRequestRoleIntent(RoleManager.ROLE_DIALER)) }
    }
    Step(2, stringResource(R.string.setup_permissions), stringResource(R.string.setup_permissions_detail), hasPermissions) {
        SetUpButton { askPermissions.launch(permissions.toTypedArray()) }
    }
    Step(3, stringResource(R.string.setup_listening), stringResource(R.string.setup_listening_detail), accessibilityOn) {
        SetUpButton { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        Text(
            stringResource(R.string.setup_greyed_out),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = { context.startActivity(context.appInfoIntent()) }) {
            Text(stringResource(R.string.setup_app_info), style = MaterialTheme.typography.titleMedium)
        }
    }
    ApiKeyStep()
}

@Composable
private fun SetUpButton(onClick: () -> Unit) =
    MainButton(stringResource(R.string.setup_do), onClick, Modifier.fillMaxWidth(), minHeight = 54.dp, style = MaterialTheme.typography.titleMedium)

/** A step shows how to do it only until it is done. */
@Composable
fun Step(number: Int, title: String, detail: String, done: Boolean, afterwards: @Composable () -> Unit = {}, todo: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Panel {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = CircleShape,
                color = if (done) colors.primaryContainer else colors.surfaceContainerHigh,
                contentColor = if (done) colors.onPrimaryContainer else colors.onSurface,
            ) {
                Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                    if (done) Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(22.dp))
                    else Text(number.toString(), style = MaterialTheme.typography.titleMedium)
                }
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (done) Text(stringResource(R.string.setup_done), style = MaterialTheme.typography.labelLarge, color = colors.primary)
            }
            if (done) afterwards()
        }
        if (!done) {
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            todo()
        }
    }
}

/** Whether a call can go ahead. Accessibility is left out, because Android connects it a moment after the app opens. */
fun isSetUp(context: Context): Boolean = permissions.all(context::isGranted) &&
    context.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_DIALER) &&
    ApiKeyStore(context).read().isNotEmpty()

private fun Context.isGranted(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

private fun Context.appInfoIntent(): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
