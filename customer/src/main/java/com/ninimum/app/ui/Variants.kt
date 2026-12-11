package com.ninimum.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.ninimum.shared.Product

/** Same colour list as the web admin picker: name → dot colour. */
private val COLOURS = mapOf(
    "oq" to 0xFFFFFFFF, "qora" to 0xFF222222, "kulrang" to 0xFF9E9E9E, "qizil" to 0xFFE53935, "pushti" to 0xFFF06292,
    "binafsha" to 0xFF8E24AA, "ko'k" to 0xFF1E88E5, "moviy" to 0xFF4FC3F7, "yashil" to 0xFF43A047, "sariq" to 0xFFFDD835,
    "to'q sariq" to 0xFFFB8C00, "jigarrang" to 0xFF6D4C41, "bej" to 0xFFD7C4A3,
)
fun colourOf(label: String?): Color? = label?.trim()?.lowercase()?.replace(Regex("[‘’ʻʼ`´]"), "'")?.let { COLOURS[it] }?.let { Color(it) }

/** Product page: "Rang: Moviy" + one button per colour / size; sold-out ones are crossed out and can't be chosen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VariantButtons(product: Product, onPick: (Long) -> Unit) {
    val list = product.variants
    if (list.size < 2) return
    val colours = list.all { colourOf(it.variantLabel) != null }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(buildAnnotatedString {
            append(if (colours) l("Rang", "Цвет", "Colour") else l("Variant", "Вариант", "Variant")); append(": ")
            withStyle(SpanStyle(color = MauiColor.Title, fontFamily = MauiFont.SfBold)) { append(product.variantLabel.orEmpty()) }
        }, color = MauiColor.Gray, fontSize = 15.sp, fontFamily = MauiFont.SfRegular)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            list.forEach { v ->
                val on = v.id == product.id
                val soldOut = (v.stockQuantity ?: 0) <= 0
                Row(Modifier.clip(RoundedCornerShape(10.dp))
                    .background(if (soldOut && !on) Color(0xFFF7F7F7) else Color.White)
                    .border(2.dp, if (on) MauiColor.Red else Color(0xFFE5E7EB), RoundedCornerShape(10.dp))
                    .clickable(enabled = !on && !soldOut) { Haptics.click(); onPick(v.id) }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    colourOf(v.variantLabel)?.let { dot ->
                        Box(Modifier.size(16.dp).alpha(if (soldOut) 0.4f else 1f).clip(CircleShape).background(dot).border(1.dp, Color(0x33000000), CircleShape))
                    }
                    Text(v.variantLabel.orEmpty(), fontSize = 14.sp,
                        fontFamily = if (on) MauiFont.SfBold else MauiFont.SfRegular,
                        color = if (soldOut && !on) Color(0xFF9CA3AF) else MauiColor.Title,
                        textDecoration = if (soldOut && !on) TextDecoration.LineThrough else null)
                }
            }
        }
    }
}
