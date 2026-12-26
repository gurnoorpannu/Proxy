package com.proxy.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.proxy.app.R
import com.proxy.core.agent.CallSession
import com.proxy.core.agent.Note
import com.proxy.core.clock

/** What Proxy did on the last call and the time it saved, then the whole log. */
@Composable
fun LastCall(session: CallSession) {
    val start = session.log.firstOrNull()?.atMillis ?: return
    val keys = session.log.mapNotNull { (it.note as? Note.Pressed)?.key?.char }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.last_call), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.last_call_saved, clock(session.proxyMillis)),
                style = MaterialTheme.typography.headlineSmall,
            )
            if (keys.isNotEmpty()) Text(stringResource(R.string.last_call_keys, keys.joinToString()))
        }
    }
    session.log.forEach { Text("${clock(it.atMillis - start)}  ${words(it.note)}", style = MaterialTheme.typography.bodyLarge) }
}
