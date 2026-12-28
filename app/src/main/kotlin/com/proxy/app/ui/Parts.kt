package com.proxy.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.proxy.app.R
import com.proxy.core.Language

/** A group of things that belong together. Text fields bring their own space, so a panel around them uses less [padding]. */
@Composable
fun Panel(modifier: Modifier = Modifier, padding: Dp = 20.dp, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(padding), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

/** The one thing to do next on a screen. */
@Composable
fun MainButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    content: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    minHeight: Dp = 60.dp,
    style: TextStyle = MaterialTheme.typography.titleLarge,
    iconTurn: Float = 0f,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = minHeight),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        icon?.let { Icon(painterResource(it), contentDescription = null, Modifier.padding(end = 10.dp).rotate(iconTurn)) }
        Text(text, textAlign = TextAlign.Center, style = style)
    }
}

/** Anything the user may do but does not have to. */
@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null) = MainButton(
    text = text,
    onClick = onClick,
    modifier = modifier,
    icon = icon,
    container = MaterialTheme.colorScheme.surfaceContainerHigh,
    content = MaterialTheme.colorScheme.onSurface,
    minHeight = 54.dp,
    style = MaterialTheme.typography.titleMedium,
)

@Composable
fun EndButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) = MainButton(
    text = text,
    onClick = onClick,
    modifier = modifier,
    icon = R.drawable.ic_phone,
    container = EndRed,
    content = Color.White,
    iconTurn = 135f,
)

/** Shows the chosen language on one line. A tap opens the others. */
@Composable
fun LanguagePicker(label: String, chosen: Language, onChoose: (Language) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    Column {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { isOpen = !isOpen }.heightIn(min = 52.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(chosen.ownName, style = MaterialTheme.typography.titleLarge)
            }
            Icon(painterResource(R.drawable.ic_chevron), contentDescription = null, Modifier.rotate(if (isOpen) 180f else 0f))
        }
        AnimatedVisibility(isOpen) {
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Language.entries.forEach {
                    FilterChip(
                        selected = it == chosen,
                        onClick = {
                            isOpen = false
                            onChoose(it)
                        },
                        label = { Text(it.ownName, Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.titleMedium) },
                        shape = MaterialTheme.shapes.small,
                        border = null,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
fun Problem(text: String) = Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleMedium)

/** Digits of one width, so that a running clock does not shake. */
fun TextStyle.steady(): TextStyle = copy(fontFeatureSettings = "tnum")
