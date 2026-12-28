package com.proxy.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class Queue { RESTING, LISTENING, WAITING }

/** The app icon, alive. Three people wait in line, and the bright dot is the one who can help. */
@Composable
fun QueueDots(queue: Queue, height: Dp, person: Color = MaterialTheme.colorScheme.tertiaryContainer) {
    if (queue == Queue.RESTING) {
        Dots(queue, height, person) { 0f }
        return
    }
    val turn by rememberInfiniteTransition(label = "queue").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(if (queue == Queue.LISTENING) 1_100 else 2_000, easing = LinearEasing)),
        label = "turn",
    )
    Dots(queue, height, person) { turn }
}

/** [turn] is read while drawing, so that the animation never runs the layout again. */
@Composable
private fun Dots(queue: Queue, height: Dp, person: Color, turn: () -> Float) {
    val waiting = LocalContentColor.current
    Canvas(Modifier.size(width = height * WIDTH, height = height)) {
        val small = size.height * 0.3f
        val step = size.height * 0.56f
        repeat(WAITING_DOTS) { i ->
            val wave = 2 * PI * (turn() - i / 4f)
            val tall = if (queue == Queue.LISTENING) small + (size.height * 0.9f - small) * ((1 + sin(wave)) / 2).toFloat() else small
            val alpha = if (queue == Queue.WAITING) 0.25f + 0.75f * ((1 + cos(wave)) / 2).toFloat() else 1f
            drawRoundRect(
                color = waiting.copy(alpha = alpha),
                topLeft = Offset(i * step, (size.height - tall) / 2),
                size = Size(small, tall),
                cornerRadius = CornerRadius(small / 2),
            )
        }
        val radius = size.height * 0.31f
        drawCircle(person, radius, Offset(size.width - radius, size.height / 2))
    }
}

private const val WAITING_DOTS = 3
private const val WIDTH = 2.3f
