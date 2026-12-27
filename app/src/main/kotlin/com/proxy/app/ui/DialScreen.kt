package com.proxy.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.proxy.app.R
import com.proxy.app.agent.CallAgentService
import com.proxy.app.agent.PracticeCall
import com.proxy.app.call.isEmergency
import com.proxy.app.call.placeCall
import com.proxy.core.DialNumber
import com.proxy.core.Language
import com.proxy.core.agent.Goal

@Composable
fun DialScreen(number: String, onNumberChange: (String) -> Unit) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val appLanguage = languageOf(LocalConfiguration.current.locales[0])
    var request by rememberSaveable { mutableStateOf("") }
    var sayFirst by rememberSaveable { mutableStateOf("") }
    var language by rememberSaveable { mutableStateOf(appLanguage) }
    val practiceRequest = stringResource(R.string.practice_request)
    var problem by remember { mutableStateOf<Int?>(null) }

    fun call(withProxy: Boolean) {
        focus.clearFocus() // Closes the keyboard, which would cover a problem.
        val parsed = DialNumber.parse(number)
        problem = when {
            parsed == null -> R.string.error_number
            context.isEmergency(parsed) -> context.placeCall(parsed) // Opens the system dialer.
            withProxy && request.isBlank() -> R.string.error_request
            else -> {
                val cannotListen =
                    if (withProxy) CallAgentService.start(context, Goal(request.trim(), language), sayFirst) else null
                cannotListen ?: context.placeCall(parsed)?.also { CallAgentService.stop(context) }
            }
        }
    }

    OutlinedTextField(
        value = number,
        onValueChange = onNumberChange,
        label = { Text(stringResource(R.string.number_label)) },
        singleLine = true,
        textStyle = MaterialTheme.typography.headlineSmall,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = request,
        onValueChange = {
            request = it
            sayFirst = "" // It was written for the old request.
        },
        label = { Text(stringResource(R.string.request_label)) },
        placeholder = { Text(stringResource(R.string.request_example)) },
        textStyle = MaterialTheme.typography.titleLarge,
        modifier = Modifier.fillMaxWidth(),
    )
    SpeakButton(
        onUnderstood = {
            request = it.request
            sayFirst = it.sayFirst
            language = it.language
        },
    )
    Text(stringResource(R.string.call_language), style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Language.entries.forEach {
            FilterChip(
                selected = language == it,
                onClick = { language = it },
                label = { Text(it.ownName, style = MaterialTheme.typography.titleMedium) },
            )
        }
    }
    Button(onClick = { call(withProxy = true) }, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
        Text(stringResource(R.string.call_with_proxy), textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineSmall)
    }
    problem?.let {
        Text(stringResource(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleMedium)
    }
    Text(stringResource(R.string.audio_notice), style = MaterialTheme.typography.bodyMedium)
    OutlinedButton(onClick = { call(withProxy = false) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Text(stringResource(R.string.call_without_proxy), textAlign = TextAlign.Center)
    }
    PracticeCard(
        onStart = {
            val goal = Goal(request.trim().ifEmpty { practiceRequest }, language)
            problem = PracticeCall.start(context, goal, if (request.isBlank()) "" else sayFirst)
        },
    )
    val lastCall by CallAgentService.lastCall.collectAsStateWithLifecycle()
    lastCall?.let { LastCall(it) }
}

@Composable
private fun PracticeCard(onStart: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.practice_title), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.practice_detail))
            FilledTonalButton(onClick = onStart, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text(stringResource(R.string.practice_start), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
