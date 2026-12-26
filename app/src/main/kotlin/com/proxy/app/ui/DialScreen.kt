package com.proxy.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.proxy.app.agent.CallAgentService
import com.proxy.app.call.isEmergency
import com.proxy.app.call.placeCall
import com.proxy.core.DialNumber
import com.proxy.core.agent.Goal

private val languages = listOf("Hindi", "English", "Punjabi")

@Composable
fun DialScreen(number: String, onNumberChange: (String) -> Unit) {
    val context = LocalContext.current
    var request by rememberSaveable { mutableStateOf("") }
    var language by rememberSaveable { mutableStateOf(languages.first()) }
    var problem by remember { mutableStateOf<String?>(null) }

    fun call(withProxy: Boolean) {
        val parsed = DialNumber.parse(number)
        problem = when {
            parsed == null -> "Enter a valid phone number."
            context.isEmergency(parsed) -> context.placeCall(parsed) // Opens the system dialer.
            withProxy && request.isBlank() -> "Say what you need, so Proxy can choose the right option."
            else -> {
                val cannotListen = if (withProxy) CallAgentService.start(context, Goal(request.trim(), language)) else null
                cannotListen ?: context.placeCall(parsed)?.also { CallAgentService.stop(context) }
            }
        }
    }

    OutlinedTextField(
        value = number,
        onValueChange = onNumberChange,
        label = { Text("Helpline number") },
        singleLine = true,
        textStyle = MaterialTheme.typography.headlineSmall,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = request,
        onValueChange = { request = it },
        label = { Text("What do you need?") },
        placeholder = { Text("Example: SIM recharge problem") },
        modifier = Modifier.fillMaxWidth(),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        languages.forEach {
            FilterChip(selected = language == it, onClick = { language = it }, label = { Text(it) })
        }
    }
    Button(onClick = { call(withProxy = true) }, modifier = Modifier.fillMaxWidth().height(64.dp)) {
        Text("Call with Proxy", style = MaterialTheme.typography.titleLarge)
    }
    Text(
        "Proxy sends the call audio to Sarvam AI to turn it into text. The audio is not saved.",
        style = MaterialTheme.typography.bodySmall,
    )
    problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    OutlinedButton(onClick = { call(withProxy = false) }, modifier = Modifier.fillMaxWidth()) { Text("Call without Proxy") }
    KeyPad(onKey = { onNumberChange(number + it.char) })
    val lastCall by CallAgentService.lastCall.collectAsStateWithLifecycle()
    lastCall?.let { LastCall(it) }
}
