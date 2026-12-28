package com.proxy.app.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.proxy.app.R
import com.proxy.app.agent.CallAgentService
import com.proxy.app.call.CallSnapshot
import com.proxy.core.agent.CallAgent
import com.proxy.core.agent.Note
import kotlin.math.hypot

/** The bright dot grows until it fills the screen, so that it can be seen from across a room. */
@Composable
fun PersonAnswered(agent: CallAgent, call: CallSnapshot) {
    val view by agent.view.collectAsStateWithLifecycle()
    val heard = view.session.log.mapNotNull { (it.note as? Note.Heard)?.text }.lastOrNull()
    val bright = MaterialTheme.colorScheme.tertiaryContainer
    val ink = MaterialTheme.colorScheme.onTertiaryContainer
    val growth = remember { Animatable(0f) }
    LaunchedEffect(Unit) { growth.animateTo(1f, tween(450, easing = FastOutSlowInEasing)) }
    DarkStatusIcons()
    CompositionLocalProvider(LocalContentColor provides ink) {
        Box(
            Modifier.fillMaxSize().drawBehind {
                val centre = Offset(size.width / 2, size.height / 3)
                drawCircle(bright, hypot(size.width, size.height) * growth.value, centre)
            },
        ) {
            Column(
                Modifier.graphicsLayer { alpha = growth.value }.safeDrawingPadding().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    if (call.isPractice) Text(call.number, style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.person_title), style = MaterialTheme.typography.displayMedium)
                    heard?.let { Text("“$it”", style = MaterialTheme.typography.bodyLarge) }
                    SayFirst()
                }
                MainButton(
                    text = stringResource(R.string.person_here),
                    onClick = CallAgentService::userIsHere,
                    modifier = Modifier.fillMaxWidth(),
                    container = ink,
                    content = bright,
                    minHeight = 104.dp,
                    style = MaterialTheme.typography.headlineLarge,
                )
                TextButton(
                    onClick = {
                        CallAgentService.userIsHere()
                        agent.handBack()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = ink),
                ) { Text(stringResource(R.string.hand_back), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}

/** White icons would be lost on marigold when the phone is in dark mode. */
@Composable
private fun DarkStatusIcons() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        val before = bars.isAppearanceLightStatusBars
        bars.isAppearanceLightStatusBars = true
        onDispose { bars.isAppearanceLightStatusBars = before }
    }
}
