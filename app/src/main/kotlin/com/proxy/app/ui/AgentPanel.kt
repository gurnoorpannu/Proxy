package com.proxy.app.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.proxy.app.R
import com.proxy.app.agent.CallAgentService
import com.proxy.core.agent.CallAgent
import com.proxy.core.agent.CallState
import com.proxy.core.clock

@Composable
fun AgentPanel(agent: CallAgent, isMuted: Boolean) {
    val view by agent.view.collectAsStateWithLifecycle()
    val session = view.session
    Card(Modifier.fillMaxWidth().height(PANEL_HEIGHT)) {
        Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val waited = if (session.state == CallState.HOLD) "  ${clock(session.proxyMillis)}" else ""
            Text(stringResource(title(session.state)) + waited, style = MaterialTheme.typography.headlineSmall)
            session.needsUser?.let {
                val hint = if (session.isPrivate) "" else " ${stringResource(R.string.press_hint)}"
                Text(words(it) + hint, color = MaterialTheme.colorScheme.error)
            }
            if (session.isPrivate) {
                Button(onClick = agent::handBack, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
                    Text(stringResource(R.string.private_done), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge)
                }
            }
            if (session.isListening) {
                if (isMuted) Text(stringResource(R.string.unmute_hint), color = MaterialTheme.colorScheme.error)
                Button(onClick = agent::takeOver, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
                    Text(stringResource(R.string.take_over), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge)
                }
            }
            if (session.state == CallState.HUMAN) {
                SayFirst()
                OutlinedButton(onClick = agent::handBack, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
                    Text(stringResource(R.string.hand_back), textAlign = TextAlign.Center)
                }
            }
            if (view.partial.isNotEmpty()) Text(view.partial, color = MaterialTheme.colorScheme.secondary)
            session.log.takeLast(SHOWN_NOTES).asReversed().forEach {
                Text(words(it.note), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** A sentence the user can open with, so that they do not have to think of one while a person waits. */
@Composable
fun SayFirst() {
    val sentence by CallAgentService.sayFirst.collectAsStateWithLifecycle()
    if (sentence.isEmpty()) return
    Text(stringResource(R.string.say_first), style = MaterialTheme.typography.titleMedium)
    Text(sentence, style = MaterialTheme.typography.headlineSmall)
}

private const val SHOWN_NOTES = 6

/** Fixed, so that the keys and End call below never move under a finger. */
private val PANEL_HEIGHT = 260.dp

@StringRes
private fun title(state: CallState): Int = when (state) {
    CallState.IDLE, CallState.DIALING -> R.string.phase_dialing
    CallState.MENU -> R.string.state_menu
    CallState.HOLD -> R.string.state_hold
    CallState.HUMAN -> R.string.state_human
    CallState.NEEDS_USER -> R.string.state_needs_user
    CallState.ENDED -> R.string.state_ended
}
