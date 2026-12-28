package com.proxy.app.ui

import android.app.LocaleManager
import android.os.Build
import android.os.LocaleList
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.proxy.app.R

/** Before Android 13 an app cannot have its own language, so there Proxy follows the phone. */
@Composable
fun AppLanguage() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    Panel {
        LanguagePicker(stringResource(R.string.setup_language), languageOf(LocalConfiguration.current.locales[0])) {
            context.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList(it.locale)
        }
    }
}
