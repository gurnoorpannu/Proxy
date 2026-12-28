package com.proxy.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.proxy.app.R
import com.proxy.core.agent.CallSession
import com.proxy.core.agent.LogEntry
import com.proxy.core.agent.Note
import com.proxy.core.clock

/** What Proxy did on the last call and the time it saved, then the whole log. */
@Composable
fun LastCall(session: CallSession) {
    val start = session.log.firstOrNull()?.atMillis ?: return
    val keys = session.log.mapNotNull { (it.note as? Note.Pressed)?.key?.char }
    Panel {
        Text(stringResource(R.string.last_call), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.last_call_saved, clock(session.proxyMillis)), style = MaterialTheme.typography.headlineSmall)
        if (keys.isNotEmpty()) Text(stringResource(R.string.last_call_keys, keys.joinToString()), style = MaterialTheme.typography.titleMedium)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        session.log.forEach { Moment(it, start) }
    }
}

@Composable
private fun Moment(entry: LogEntry, start: Long) {
    val colors = MaterialTheme.colorScheme
    val dot = when (entry.note) {
        is Note.Pressed, is Note.UserPressed -> colors.primary
        Note.PersonAnswered, is Note.NeedsUser -> colors.tertiaryContainer
        else -> colors.outlineVariant
    }
    val isWords = entry.note is Note.Heard
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            clock(entry.atMillis - start),
            Modifier.widthIn(min = 40.dp),
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium.steady(),
        )
        Box(Modifier.padding(top = 7.dp).size(10.dp).background(dot, CircleShape))
        Text(
            words(entry.note),
            color = if (isWords) colors.onSurfaceVariant else colors.onSurface,
            fontWeight = if (isWords) null else FontWeight.SemiBold,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
