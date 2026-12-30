package com.nahfeld.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** True when cards are black with a grey outline instead of filled. */
val LocalOutlinedCards = staticCompositionLocalOf { false }

/** The card that groups a section of a screen. */
@Composable
fun SectionCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val outlined = LocalOutlinedCards.current
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        colors = if (outlined) {
            CardDefaults.cardColors(containerColor = Color.Black)
        } else {
            CardDefaults.cardColors()
        },
        border = if (outlined) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
        content = content,
    )
}
