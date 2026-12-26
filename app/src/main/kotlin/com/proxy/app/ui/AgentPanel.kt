package com.proxy.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.proxy.core.agent.CallAgent
import com.proxy.core.agent.CallSession
import com.proxy.core.agent.CallState
import com.proxy.core.clock

@Composable
fun AgentPanel(agent: CallAgent, isMuted: Boolean) {
    val view by agent.view.collectAsStateWithLifecycle()
    val session = view.session
    Card(Modifier.fillMaxWidth().height(PANEL_HEIGHT)) {
        Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title(session.state), style = MaterialTheme.typography.headlineSmall)
            session.needsUserReason?.let {
                Text("$it Press a key below and Proxy carries on.", color = MaterialTheme.colorScheme.error)
            }
            if (session.state in listening) {
                if (isMuted) Text("Unmute the call so Proxy can hear it.", color = MaterialTheme.colorScheme.error)
                Button(onClick = agent::takeOver, modifier = Modifier.fillMaxWidth().height(64.dp)) {
                    Text("Take over", style = MaterialTheme.typography.titleLarge)
                }
            }
            if (session.state == CallState.HUMAN) {
                OutlinedButton(onClick = agent::handBack, modifier = Modifier.fillMaxWidth().height(64.dp)) {
                    Text("Not a person? Hand back to Proxy")
                }
            }
            if (view.partial.isNotEmpty()) Text(view.partial, color = MaterialTheme.colorScheme.secondary)
            session.log.takeLast(SHOWN_LINES).asReversed().forEach {
                Text(it.text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** The whole log of the last call, with times. */
@Composable
fun LastCall(session: CallSession) {
    val start = session.log.firstOrNull()?.atMillis ?: return
    Text("Last call", style = MaterialTheme.typography.titleLarge)
    session.log.forEach { Text("${clock(it.atMillis - start)}  ${it.text}", style = MaterialTheme.typography.bodyMedium) }
}

private val listening = setOf(CallState.MENU, CallState.HOLD, CallState.NEEDS_USER)

private const val SHOWN_LINES = 6

/** Fixed, so that the keys and End call below never move under a finger. */
private val PANEL_HEIGHT = 240.dp

private fun title(state: CallState): String = when (state) {
    CallState.IDLE, CallState.DIALING -> "Calling"
    CallState.MENU -> "Listening to the menu"
    CallState.HOLD -> "Waiting on hold"
    CallState.HUMAN -> "Your turn to talk"
    CallState.NEEDS_USER -> "Proxy needs you"
    CallState.ENDED -> "Call ended"
}
