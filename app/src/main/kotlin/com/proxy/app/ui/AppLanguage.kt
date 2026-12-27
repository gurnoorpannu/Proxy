package com.proxy.app.ui

import android.app.LocaleManager
import android.os.Build
import android.os.LocaleList
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.proxy.app.R
import com.proxy.core.Language

/** Before Android 13 an app cannot have its own language, so there Proxy follows the phone. */
@Composable
fun AppLanguage() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val current = languageOf(LocalConfiguration.current.locales[0])
    Text(stringResource(R.string.setup_language), style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Language.entries.forEach {
            FilterChip(
                selected = it == current,
                onClick = {
                    context.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList(it.locale)
                },
                label = { Text(it.ownName, style = MaterialTheme.typography.titleMedium) },
            )
        }
    }
}
