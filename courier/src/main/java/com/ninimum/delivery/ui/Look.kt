package com.ninimum.delivery.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Colours of the MAUI courier app (Resources/Styles/Colors.xaml). */
object Palette {
    val Primary = Color(0xFFFF4545)
    val PrimarySoft = Color(0xFFFFF1F1)
    val Text = Color(0xFF242424)
    val Muted = Color(0xFF8F8F8F)
    val Surface = Color(0xFFF7F8FA)
    val Border = Color(0xFFECECEC)
    val Success = Color(0xFF31A354)
    val Warning = Color(0xFFFFB020)

    /** Labels without their own colour are drawn in Android's default grey in the MAUI app. */
    val DefaultText = Color(0xFF757575)
    val TabUnselected = Color(0xFF8D8D8D)
}

/** MAUI default text size on Android. */
val BodySize: TextUnit = 14.sp

/** Styles.xaml: PageTitle (28 bold), SectionTitle (20 bold), MutedLabel (14 grey). */
object TextStyles {
    val PageTitle = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Palette.Text)
    val SectionTitle = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Palette.Text)
    val Muted = TextStyle(fontSize = 14.sp, color = Palette.Muted)
}

/** Styles.xaml PrimaryButton: red, white bold text, radius 14, 54 high. */
@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    MauiButton(text, modifier, Palette.Primary, Color.White, 54.dp, enabled, onClick)
}

/** Styles.xaml SecondaryButton: pale red, red bold text, radius 14, 50 high. */
@Composable
fun SecondaryButton(
    text: String,
    modifier: Modifier = Modifier,
    textColor: Color = Palette.Primary,
    height: Dp = 50.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp),
    onClick: () -> Unit,
) {
    MauiButton(text, modifier, Palette.PrimarySoft, textColor, height, true, onClick, contentPadding)
}

@Composable
private fun MauiButton(
    text: String,
    modifier: Modifier,
    background: Color,
    textColor: Color,
    height: Dp,
    enabled: Boolean,
    onClick: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp),
) {
    Box(
        modifier
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .background(if (enabled) background else background.copy(alpha = 0.5f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = textColor, fontSize = BodySize, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2)
    }
}

/** A rounded box with a thin grey border (MAUI Border Stroke=BorderColor). */
fun Modifier.outlinedCard(radius: Dp = 18.dp, background: Color = Color.White): Modifier = this
    .clip(RoundedCornerShape(radius))
    .background(background)
    .border(1.dp, Palette.Border, RoundedCornerShape(radius))

/** A rounded filled box without a border (MAUI Border StrokeThickness=0). */
fun Modifier.filledCard(color: Color, radius: Dp = 18.dp): Modifier = this
    .clip(RoundedCornerShape(radius))
    .background(color)

/**
 * MAUI LoadingView: a light veil over the page that also swallows taps, and a white rounded box with the red spinner.
 */
@Composable
fun LoadingOverlay(visible: Boolean) {
    if (!visible) return
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x66FFFFFF))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.outlinedCard(radius = 18.dp).padding(20.dp)) {
            CircularProgressIndicator(color = Palette.Primary, modifier = Modifier.size(36.dp), strokeWidth = 3.dp)
        }
    }
}

/** The 1 dp light-grey line above the tab bar (MAUI pages end with it). */
@Composable
fun TopLine() = Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFD3D3D3)))
