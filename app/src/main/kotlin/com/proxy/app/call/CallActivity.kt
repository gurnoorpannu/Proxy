package com.proxy.app.call

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.proxy.app.R
import com.proxy.app.agent.CallAgentService
import com.proxy.app.ui.AgentPanel
import com.proxy.app.ui.EndButton
import com.proxy.app.ui.KeyPad
import com.proxy.app.ui.MainButton
import com.proxy.app.ui.PersonAnswered
import com.proxy.app.ui.ProxyTheme
import com.proxy.app.ui.Queue
import com.proxy.app.ui.QueueDots
import com.proxy.app.ui.steady
import com.proxy.core.DtmfKey
import com.proxy.core.agent.CallAgent
import com.proxy.core.agent.Note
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
        Box(Modifier.padding(insets).padding(horizontal = 16.dp, vertical = 12.dp)) {
            when (call.phase) {
                CallPhase.DIALING, CallPhase.ACTIVE, CallPhase.ON_HOLD -> LiveCall(call, controls)
                CallPhase.INCOMING -> Waiting(call) { IncomingButtons(controls) }
                CallPhase.CHOOSE_SIM -> Waiting(call) { SimButtons(call.sims, controls) }
                CallPhase.ENDING -> Waiting(call) {}
            }
        }
    }
}

/** The number in the middle of the screen, and what the user can do at the bottom. */
@Composable
private fun Waiting(call: CallSnapshot, buttons: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 72.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            QueueDots(if (call.phase == CallPhase.INCOMING) Queue.WAITING else Queue.RESTING, 32.dp)
            Text(call.number, textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineLarge)
            Text(stringResource(title(call.phase)), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleMedium)
        }
        buttons()
    }
}

@Composable
private fun IncomingButtons(controls: CallControls) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        EndButton(stringResource(R.string.decline), controls::end, Modifier.weight(1f))
        MainButton(stringResource(R.string.answer), controls::answer, Modifier.weight(1f), icon = R.drawable.ic_phone)
    }
}

@Composable
private fun SimButtons(sims: List<SimChoice>, controls: CallControls) {
    sims.forEach { sim -> MainButton(sim.label, onClick = { controls.chooseSim(sim.handle) }, Modifier.fillMaxWidth()) }
    EndButton(stringResource(R.string.cancel), controls::end, Modifier.fillMaxWidth())
}

/** End call is always in sight. The panel takes what the keys leave, and on a small screen or with large text the rest scrolls. */
@Composable
private fun LiveCall(call: CallSnapshot, controls: CallControls) {
    val agent by CallAgentService.agent.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BoxWithConstraints(Modifier.weight(1f)) {
            val fits = maxHeight >= 570.dp && LocalDensity.current.fontScale <= 1.3f
            Column(
                if (fits) Modifier.fillMaxSize() else Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Header(call, controls)
                val space = if (fits) Modifier.weight(1f) else Modifier.height(340.dp)
                agent?.let { AgentPanel(it, call.isMuted, space) } ?: Spacer(if (fits) Modifier.weight(1f) else Modifier)
                KeyPad(
                    onKey = { key -> agent?.press(key) ?: controls.press(key) },
                    enabled = call.phase == CallPhase.ACTIVE,
                    lit = agent?.let { justPressed(it) },
                )
            }
        }
        EndButton(stringResource(R.string.end_call), controls::end, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Header(call: CallSnapshot, controls: CallControls) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Text(call.number, style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val quiet = MaterialTheme.colorScheme.onSurfaceVariant
                Text(stringResource(title(call.phase)), color = quiet, style = MaterialTheme.typography.labelLarge)
                call.connectedAtMillis?.let { CallTimer(it) }
            }
        }
        if (!call.isPractice) {
            Switch(R.drawable.ic_speaker, R.string.loudspeaker, call.isSpeakerOn, controls::setSpeaker)
            Switch(R.drawable.ic_mic_off, R.string.mute, call.isMuted, controls::setMuted)
        }
    }
}

@Composable
private fun Switch(@DrawableRes icon: Int, @StringRes label: Int, isOn: Boolean, onChange: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        checked = isOn,
        onCheckedChange = onChange,
        shape = CircleShape,
        color = if (isOn) colors.onSurface else colors.surfaceContainer,
        contentColor = if (isOn) colors.surface else colors.onSurface,
    ) {
        Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) { Icon(painterResource(icon), stringResource(label)) }
    }
}

/** The key Proxy pressed, for as long as it takes to notice it. */
@Composable
private fun justPressed(agent: CallAgent): DtmfKey? {
    val session = agent.view.collectAsStateWithLifecycle().value.session
    val last = session.log.lastOrNull { it.note is Note.Pressed } ?: return null
    return (last.note as Note.Pressed).key.takeIf { session.updatedAtMillis - last.atMillis < LIT_MILLIS }
}

private const val LIT_MILLIS = 2_500L

@Composable
private fun CallTimer(connectedAtMillis: Long) {
    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(connectedAtMillis) {
        while (true) {
            elapsed = (System.currentTimeMillis() - connectedAtMillis).coerceAtLeast(0)
            delay(500)
        }
    }
    Text(clock(elapsed), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge.steady())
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
