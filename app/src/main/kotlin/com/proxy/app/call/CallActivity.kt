package com.proxy.app.call

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.proxy.app.R
import com.proxy.app.agent.CallAgentService
import com.proxy.app.ui.AgentPanel
import com.proxy.app.ui.KeyPad
import com.proxy.app.ui.PersonAnswered
import com.proxy.app.ui.ProxyTheme
import com.proxy.core.clock
import kotlinx.coroutines.delay

class CallActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ProxyTheme {
                val call by CallRepository.call.collectAsStateWithLifecycle()
                val controls = CallRepository.controls
                val snapshot = call
                if (snapshot == null || controls == null) {
                    LaunchedEffect(Unit) { finishAndRemoveTask() }
                } else {
                    val agent by CallAgentService.agent.collectAsStateWithLifecycle()
                    val isPersonWaiting by CallAgentService.isPersonWaiting.collectAsStateWithLifecycle()
                    agent?.takeIf { isPersonWaiting }?.let { PersonAnswered(it, snapshot) } ?: CallScreen(snapshot, controls)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        isOnScreen = true
    }

    override fun onStop() {
        isOnScreen = false
        super.onStop()
    }

    companion object {
        /** Whether the user can already see the call, so that no banner has to cover it. */
        var isOnScreen = false
            private set

        fun intent(context: Context): Intent =
            Intent(context, CallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}

@Composable
private fun CallScreen(call: CallSnapshot, controls: CallControls) {
    Scaffold { insets ->
        Column(
            Modifier.padding(insets).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(call.number, style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(title(call.phase)), style = MaterialTheme.typography.titleMedium)
            when (call.phase) {
                CallPhase.INCOMING -> IncomingButtons(controls)
                CallPhase.CHOOSE_SIM -> SimButtons(call.sims, controls)
                CallPhase.DIALING, CallPhase.ACTIVE, CallPhase.ON_HOLD -> LiveCall(call, controls)
                CallPhase.ENDING -> Unit
            }
        }
    }
}

@Composable
private fun IncomingButtons(controls: CallControls) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        EndButton(stringResource(R.string.decline), controls, Modifier.weight(1f))
        Button(onClick = controls::answer, modifier = Modifier.weight(1f).heightIn(min = 64.dp)) { Text(stringResource(R.string.answer)) }
    }
}

@Composable
private fun SimButtons(sims: List<SimChoice>, controls: CallControls) {
    sims.forEach { sim ->
        Button(
            onClick = { controls.chooseSim(sim.handle) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
        ) { Text(sim.label) }
    }
    EndButton(stringResource(R.string.cancel), controls, Modifier.fillMaxWidth())
}

@Composable
private fun LiveCall(call: CallSnapshot, controls: CallControls) {
    call.connectedAtMillis?.let { CallTimer(it) }
    if (!call.isPractice) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FilterChip(
            selected = call.isSpeakerOn,
            onClick = { controls.setSpeaker(!call.isSpeakerOn) },
            label = { Text(stringResource(R.string.loudspeaker)) },
        )
        FilterChip(
            selected = call.isMuted,
            onClick = { controls.setMuted(!call.isMuted) },
            label = { Text(stringResource(R.string.mute)) },
        )
    }
    val agent by CallAgentService.agent.collectAsStateWithLifecycle()
    agent?.let { AgentPanel(it, call.isMuted) }
    KeyPad(onKey = { key -> agent?.press(key) ?: controls.press(key) }, enabled = call.phase == CallPhase.ACTIVE)
    EndButton(stringResource(R.string.end_call), controls, Modifier.fillMaxWidth())
}

@Composable
private fun CallTimer(connectedAtMillis: Long) {
    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(connectedAtMillis) {
        while (true) {
            elapsed = (System.currentTimeMillis() - connectedAtMillis).coerceAtLeast(0)
            delay(500)
        }
    }
    Text(clock(elapsed), style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun EndButton(label: String, controls: CallControls, modifier: Modifier) {
    Button(
        onClick = controls::end,
        modifier = modifier.heightIn(min = 64.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
        ),
    ) { Text(label) }
}

@StringRes
private fun title(phase: CallPhase): Int = when (phase) {
    CallPhase.INCOMING -> R.string.phase_incoming
    CallPhase.CHOOSE_SIM -> R.string.phase_choose_sim
    CallPhase.DIALING -> R.string.phase_dialing
    CallPhase.ACTIVE -> R.string.phase_active
    CallPhase.ON_HOLD -> R.string.phase_on_hold
    CallPhase.ENDING -> R.string.phase_ending
}
