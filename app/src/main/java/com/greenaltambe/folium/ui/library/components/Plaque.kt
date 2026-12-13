package com.greenaltambe.folium.ui.library.components

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val CREAM = Color(0xFFF3E3BF)
private val BROWN = Color(0xFF3A2416)
private val BRASS = Color(0xFFB8955A)

/** Whose shelf this is: a small brass-edged nameplate on the wall above the books. */
/** A small plate for the edge of a board, saying how many stand above it. */
@Composable
internal fun CountPlate(count: Int, modifier: Modifier = Modifier) {
    val plate = RoundedCornerShape(4.dp)
    Text(
        text = "$count books",
        style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.SemiBold,
        ),
        color = CREAM,
        maxLines = 1,
        modifier = modifier
            .background(BROWN, plate)
            .border(1.dp, BRASS, plate)
            .padding(horizontal = 6.dp)
            .clearAndSetSemantics {}, // the series itself says it
    )
}

@Composable
internal fun Plaque(text: String, modifier: Modifier = Modifier) {
    val plate = RoundedCornerShape(6.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 26.dp, vertical = 5.dp), // room for its shadow
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
            ),
            color = CREAM,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .shadow(3.dp, plate)
                .background(BROWN, plate)
                .border(1.dp, BRASS, plate)
                .padding(horizontal = 14.dp, vertical = 2.dp)
                .semantics { heading() },
        )
    }
}
