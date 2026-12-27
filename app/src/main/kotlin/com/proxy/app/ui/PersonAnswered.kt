package com.proxy.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.proxy.app.R
import com.proxy.app.agent.CallAgentService
import com.proxy.app.call.CallSnapshot
import com.proxy.core.agent.CallAgent
import com.proxy.core.agent.Note

/** Fills the screen, so that it can be read from across a room. */
@Composable
fun PersonAnswered(agent: CallAgent, call: CallSnapshot) {
    val view by agent.view.collectAsStateWithLifecycle()
    val heard = view.session.log.mapNotNull { (it.note as? Note.Heard)?.text }.lastOrNull()
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxSize(), color = colors.primary, contentColor = colors.onPrimary) {
        Column(Modifier.safeDrawingPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (call.isPractice) Text(call.number, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.person_title), style = MaterialTheme.typography.displayMedium)
                heard?.let { Text("“$it”", style = MaterialTheme.typography.titleLarge) }
                SayFirst()
            }
            Button(
                onClick = CallAgentService::userIsHere,
                modifier = Modifier.fillMaxWidth().heightIn(min = 112.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.onPrimary, contentColor = colors.primary),
            ) { Text(stringResource(R.string.person_here), textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineLarge) }
            TextButton(
                onClick = {
                    CallAgentService.userIsHere()
                    agent.handBack()
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = colors.onPrimary),
            ) { Text(stringResource(R.string.hand_back), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium) }
        }
    }
}
