package com.proxy.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.proxy.core.DtmfKey

/** [lit] is the key that Proxy has just pressed. */
@Composable
fun KeyPad(onKey: (DtmfKey) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, lit: DtmfKey? = null) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.alpha(if (enabled) 1f else 0.45f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        DtmfKey.entries.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { key ->
                    val container by animateColorAsState(if (key == lit) colors.primaryContainer else colors.surfaceContainer, label = "key")
                    Surface(
                        onClick = { onKey(key) },
                        enabled = enabled,
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.medium,
                        color = container,
                        contentColor = if (key == lit) colors.onPrimaryContainer else colors.onSurface,
                    ) {
                        Box(Modifier.heightIn(min = 52.dp), contentAlignment = Alignment.Center) {
                            Text(key.char.toString(), style = MaterialTheme.typography.headlineSmall)
                        }
                    }
                }
            }
        }
    }
}
