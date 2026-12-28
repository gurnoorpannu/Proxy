package com.proxy.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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

    val clear = TextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
    )
    val question = stringResource(R.string.request_label)
    Text(question, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.headlineLarge)
    Panel(padding = 8.dp) {
        TextField(
            value = request,
            onValueChange = {
                request = it
                sayFirst = "" // It was written for the old request.
            },
            placeholder = { Text(stringResource(R.string.request_example), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal)) },
            textStyle = MaterialTheme.typography.titleLarge,
            minLines = 2,
            colors = clear,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = question },
        )
        SpeakButton(
            onUnderstood = {
                request = it.request
                sayFirst = it.sayFirst
                language = it.language
            },
        )
    }
    Panel(padding = 8.dp) {
        TextField(
            value = number,
            onValueChange = onNumberChange,
            label = { Text(stringResource(R.string.number_label)) },
            singleLine = true,
            textStyle = MaterialTheme.typography.headlineSmall.steady(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            colors = clear,
            modifier = Modifier.fillMaxWidth(),
        )
        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Box(Modifier.padding(horizontal = 16.dp)) {
            LanguagePicker(stringResource(R.string.call_language), language, onChoose = { language = it })
        }
    }
    MainButton(
        text = stringResource(R.string.call_with_proxy),
        onClick = { call(withProxy = true) },
        modifier = Modifier.fillMaxWidth(),
        icon = R.drawable.ic_phone,
        minHeight = 68.dp,
    )
    problem?.let { Problem(stringResource(it)) }
    Row(Modifier.padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val quiet = MaterialTheme.colorScheme.onSurfaceVariant
        Icon(painterResource(R.drawable.ic_lock), contentDescription = null, Modifier.size(20.dp), tint = quiet)
        Text(stringResource(R.string.audio_notice), style = MaterialTheme.typography.bodyMedium, color = quiet)
    }
    TextButton(onClick = { call(withProxy = false) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Text(stringResource(R.string.call_without_proxy), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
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
    Panel {
        Text(stringResource(R.string.practice_title), style = MaterialTheme.typography.headlineSmall)
        Text(
            stringResource(R.string.practice_detail),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        QuietButton(stringResource(R.string.practice_start), onStart, Modifier.fillMaxWidth())
    }
}
