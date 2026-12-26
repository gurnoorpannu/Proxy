package com.proxy.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.proxy.app.R
import com.proxy.app.agent.ApiKeyStore
import com.proxy.sarvam.checkApiKey
import kotlinx.coroutines.launch

/** Asks Sarvam about the key before saving it, so that a typing mistake shows up here and not in the middle of a call. */
@Composable
fun ApiKeyStep() {
    val store = ApiKeyStore(LocalContext.current)
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var isEditing by remember { mutableStateOf(store.read().isEmpty()) }
    var isChecking by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }

    val canSave = typed.isNotBlank() && !isChecking

    fun checkAndSave() {
        focus.clearFocus() // Closes the keyboard, which would cover the answer.
        isChecking = true
        scope.launch {
            val apiKey = typed.trim()
            problem = checkApiKey(apiKey)
            if (problem == null) {
                store.save(apiKey)
                typed = ""
                isEditing = false
            }
            isChecking = false
        }
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.setup_key), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.setup_key_detail))
            if (!isEditing) {
                Text(stringResource(R.string.setup_done), color = MaterialTheme.colorScheme.primary)
                TextButton(onClick = { isEditing = true }) { Text(stringResource(R.string.setup_key_change)) }
                return@Column
            }
            OutlinedTextField(
                value = typed,
                onValueChange = { typed = it },
                label = { Text(stringResource(R.string.setup_key_label)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (canSave) checkAndSave() }),
                modifier = Modifier.fillMaxWidth(),
            )
            problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(onClick = ::checkAndSave, enabled = canSave) {
                Text(stringResource(if (isChecking) R.string.setup_key_checking else R.string.setup_key_save))
            }
        }
    }
}
