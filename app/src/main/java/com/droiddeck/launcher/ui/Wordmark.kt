package com.droiddeck.launcher.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp

@Composable
internal fun Wordmark(height: Dp, modifier: Modifier = Modifier, ink: Color = MaterialTheme.colorScheme.onBackground, ball: Color = LocalPalette.current.signal) {
    val size = with(LocalDensity.current) { (height * 0.8f).toSp() }
    val or = LocalPalette.current.azeroth
    Text(
        buildAnnotatedString {
            withStyle(if (or) SpanStyle(brush = TitreAzeroth.brush) else SpanStyle(color = ball)) { append("Azeroth") }
            append(" Pocket")
        },
        color = ink, fontSize = size, fontWeight = FontWeight.Black, fontFamily = if (or) androidx.compose.ui.text.font.FontFamily.Serif else null, maxLines = 1, softWrap = false, modifier = modifier,
    )
}
