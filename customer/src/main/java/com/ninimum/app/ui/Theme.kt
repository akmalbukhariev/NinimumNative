package com.ninimum.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Ninimum brand colours, same as the MAUI app (PrimaryColor #FD473C, input background #ECECEF). */
object Brand {
    val Red = Color(0xFFFD473C)
    val RedSoft = Color(0xFFFFECEA)
    val Ink = Color(0xFF26313B)
    val Input = Color(0xFFECECEF)
    val Hint = Color(0xFF9B9BA1)
    val Gray = Color(0xFF8E8E93)
    val Badge = Color(0xFF486BFF)
}

@Composable
fun NinimumTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Brand.Red, onPrimary = Color.White, primaryContainer = Brand.RedSoft,
            secondary = Brand.Ink, background = Color.White, surface = Color.White, onSurface = Brand.Ink,
            surfaceVariant = Brand.Input, outline = Color(0xFFDADCE0),
        ),
        content = content,
    )
}
