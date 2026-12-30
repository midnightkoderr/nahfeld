package com.nahfeld.scan

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.nahfeld.R

private const val RINGS = 3

/** Rings that grow from the centre and fade out while the app waits for a tag. */
@Composable
fun RadarPulse(modifier: Modifier = Modifier) {
    val phase by rememberInfiniteTransition().animateFloat(
        0f,
        1f,
        infiniteRepeatable(tween(durationMillis = 3000, easing = LinearEasing)),
    )
    val color = MaterialTheme.colorScheme.primary
    Box(modifier, Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val start = 32.dp.toPx()
            val end = size.minDimension / 2
            repeat(RINGS) { ring ->
                val progress = (phase + ring.toFloat() / RINGS) % 1f
                val radius = start + (end - start) * progress
                drawCircle(color, radius, alpha = 0.12f * (1f - progress))
                drawCircle(color, radius, alpha = 1f - progress, style = Stroke(2.dp.toPx()))
            }
            drawCircle(color, start)
        }
        Icon(
            painterResource(R.drawable.ic_scan),
            contentDescription = null,
            Modifier.size(32.dp),
            tint = MaterialTheme.colorScheme.onPrimary,
        )
    }
}
