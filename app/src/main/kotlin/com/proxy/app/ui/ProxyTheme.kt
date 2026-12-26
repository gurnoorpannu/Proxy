package com.proxy.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val light = lightColorScheme(primary = Color(0xFF0B5D51), secondary = Color(0xFF4B635C))
private val dark = darkColorScheme(primary = Color(0xFF84D6C5), secondary = Color(0xFFB2CCC3))

@Composable
fun ProxyTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) dark else light, content = content)
}
