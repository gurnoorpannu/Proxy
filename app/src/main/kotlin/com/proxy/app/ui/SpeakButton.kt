package com.proxy.app.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.proxy.app.R
import com.proxy.app.agent.ApiKeyStore
import com.proxy.app.agent.VoiceResult
import com.proxy.app.agent.recordRequest
import com.proxy.app.agent.understand
import com.proxy.sarvam.CallPlan
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

private enum class Speaking { NO, RECORDING, WRITING_DOWN }

/** One tap starts recording and the next tap ends it. */
@Composable
fun SpeakButton(onUnderstood: (CallPlan) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isRecording = remember { MutableStateFlow(false) }
    var speaking by remember { mutableStateOf(Speaking.NO) }
    var problem by remember { mutableStateOf<Int?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }

    fun start() {
        val apiKey = ApiKeyStore(context).read()
        failure = null
        problem = when {
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
                PackageManager.PERMISSION_GRANTED -> R.string.error_microphone
            apiKey.isEmpty() -> R.string.error_key
            else -> null
        }
        if (problem != null) return
        isRecording.value = true
        speaking = Speaking.RECORDING
        scope.launch {
            val clip = recordRequest(isRecording)
            speaking = Speaking.WRITING_DOWN
            when (val result = clip?.let { understand(it, apiKey) } ?: VoiceResult.NoMicrophone) {
                is VoiceResult.Understood -> onUnderstood(result.plan)
                is VoiceResult.Failed -> failure = result.message
                VoiceResult.NothingHeard -> problem = R.string.speak_nothing
                VoiceResult.NoMicrophone -> problem = R.string.speak_no_microphone
            }
            speaking = Speaking.NO
        }
    }

    val size = Modifier.fillMaxWidth().heightIn(min = 64.dp)
    when (speaking) {
        Speaking.NO -> FilledTonalButton(onClick = ::start, modifier = size) { Label(R.string.speak) }
        Speaking.RECORDING -> Button(
            onClick = { isRecording.value = false },
            modifier = size,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
            ),
        ) { Label(R.string.speak_stop) }
        Speaking.WRITING_DOWN -> FilledTonalButton(onClick = {}, enabled = false, modifier = size) { Label(R.string.speak_working) }
    }
    (problem?.let { stringResource(it) } ?: failure)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
}

@Composable
private fun Label(text: Int) = Text(stringResource(text), style = MaterialTheme.typography.titleLarge)
