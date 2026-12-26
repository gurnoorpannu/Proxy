package com.proxy.app.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.proxy.app.call.placeCall
import com.proxy.core.DialNumber

@Composable
fun DialScreen(number: String, onNumberChange: (String) -> Unit) {
    val context = LocalContext.current
    var problem by remember { mutableStateOf<String?>(null) }

    OutlinedTextField(
        value = number,
        onValueChange = onNumberChange,
        label = { Text("Phone number") },
        singleLine = true,
        textStyle = MaterialTheme.typography.headlineSmall,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        trailingIcon = { TextButton(onClick = { onNumberChange(number.dropLast(1)) }) { Text("Delete") } },
        modifier = Modifier.fillMaxWidth(),
    )
    KeyPad(onKey = { onNumberChange(number + it.char) })
    Button(
        onClick = {
            val parsed = DialNumber.parse(number)
            problem = if (parsed == null) "Enter a valid phone number." else context.placeCall(parsed)
        },
        modifier = Modifier.fillMaxWidth().height(64.dp),
    ) { Text("Call") }
    problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
}
