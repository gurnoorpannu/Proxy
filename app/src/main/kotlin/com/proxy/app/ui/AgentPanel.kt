package com.proxy.app.ui

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.proxy.app.R
import com.proxy.app.agent.CallAgentService
import com.proxy.core.agent.AgentView
import com.proxy.core.agent.CallAgent
import com.proxy.core.agent.CallState
import com.proxy.core.agent.Note

/** What Proxy is doing, what it heard, and one button. The button stays at the bottom, so it never moves under a finger. */
@Composable
fun AgentPanel(agent: CallAgent, isMuted: Boolean, modifier: Modifier = Modifier) {
    val view by agent.view.collectAsStateWithLifecycle()
    val session = view.session
    val colors = MaterialTheme.colorScheme
    val isUsersTurn = session.state == CallState.HUMAN || session.state == CallState.NEEDS_USER
    val container by animateColorAsState(if (isUsersTurn) colors.tertiaryContainer else colors.surfaceContainer, label = "panel")
    val ink = if (isUsersTurn) colors.onTertiaryContainer else colors.onSurface
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = container, contentColor = ink) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            QueueDots(queue(session.state), 26.dp, if (isUsersTurn) ink else colors.tertiaryContainer)
            Text(stringResource(title(session.state)), style = MaterialTheme.typography.headlineSmall)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                session.needsUser?.let {
                    val hint = if (session.isPrivate) "" else " ${stringResource(R.string.press_hint)}"
                    Text(words(it) + hint, style = MaterialTheme.typography.titleMedium)
                }
                if (session.isListening && isMuted) Text(stringResource(R.string.unmute_hint), color = if (isUsersTurn) ink else colors.error, style = MaterialTheme.typography.titleMedium)
                if (session.state == CallState.HUMAN) SayFirst()
                Heard(view)
            }
            val fill = Modifier.fillMaxWidth()
            when {
                session.isPrivate -> InkButton(R.string.private_done, agent::handBack)
                session.isListening && !isUsersTurn -> QuietButton(stringResource(R.string.take_over), agent::takeOver, fill)
                session.isListening -> InkButton(R.string.take_over, agent::takeOver)
                session.state == CallState.HUMAN -> InkButton(R.string.hand_back, agent::handBack)
            }
        }
    }
}

/** For the marigold panel, where the quiet button would be hard to see. */
@Composable
private fun InkButton(@StringRes text: Int, onClick: () -> Unit) = MainButton(
    text = stringResource(text),
    onClick = onClick,
    modifier = Modifier.fillMaxWidth(),
    container = MaterialTheme.colorScheme.onTertiaryContainer,
    content = MaterialTheme.colorScheme.tertiaryContainer,
    minHeight = 54.dp,
    style = MaterialTheme.typography.titleMedium,
)

/** Newest first, without the reason that already stands above. The keys Proxy pressed stand out from the words it heard. */
@Composable
private fun Heard(view: AgentView) {
    val quiet = LocalContentColor.current.copy(alpha = 0.72f)
    if (view.partial.isNotEmpty()) Text(view.partial, color = quiet, style = MaterialTheme.typography.bodyLarge)
    val notes = view.session.log.filterNot { it.note == view.session.needsUser?.let(Note::NeedsUser) }
    notes.takeLast(SHOWN_NOTES).asReversed().forEach {
        val isWords = it.note is Note.Heard
        Text(
            words(it.note),
            color = if (isWords) quiet else LocalContentColor.current,
            fontWeight = if (isWords) null else FontWeight.SemiBold,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

/** A sentence the user can open with, so that they do not have to think of one while a person waits. */
@Composable
fun SayFirst() {
    val sentence by CallAgentService.sayFirst.collectAsStateWithLifecycle()
    if (sentence.isEmpty()) return
    Text(stringResource(R.string.say_first), style = MaterialTheme.typography.labelLarge)
    Text(sentence, style = MaterialTheme.typography.headlineSmall)
}

private const val SHOWN_NOTES = 6

private fun queue(state: CallState): Queue = when (state) {
    CallState.MENU -> Queue.LISTENING
    CallState.IDLE, CallState.DIALING, CallState.HOLD -> Queue.WAITING
    CallState.HUMAN, CallState.NEEDS_USER, CallState.ENDED -> Queue.RESTING
}

@StringRes
private fun title(state: CallState): Int = when (state) {
    CallState.IDLE, CallState.DIALING -> R.string.phase_dialing
    CallState.MENU -> R.string.state_menu
    CallState.HOLD -> R.string.state_hold
    CallState.HUMAN -> R.string.state_human
    CallState.NEEDS_USER -> R.string.state_needs_user
    CallState.ENDED -> R.string.state_ended
}
