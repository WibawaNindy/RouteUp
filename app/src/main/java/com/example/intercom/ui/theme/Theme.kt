package com.example.intercom.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.intercom.R

// Palet diambil dari desain RoadUp (roadup_ui_v1.pdf).
val Bg = Color(0xFF14173F)
val Bg2 = Color(0xFF1A1D4F)          // lingkaran dekor beranda dan musik
val Bg3 = Color(0xFF161946)          // lingkaran dekor layar panggilan
val Pill = Color(0xFF0E1030)         // bilah bawah dan latar segmented
val CardBg = Color(0xFF232766)
val Track = Color(0xFF3E43A0)        // jalur slider, garis tepi tombol sekunder
val TextP = Color(0xFFFFFFFF)
val TextS = Color(0xFFA9ADE0)        // 6,3:1 di atas kartu
val Muted2 = Color(0xFF7F84C4)       // teks nonaktif ("Segera")
val Accent = Color(0xFFFF9F0A)
val OkGreen = Color(0xFF2EE6C8)
val Pink = Color(0xFFFF3B5C)         // titik status gagal dan teks error (4,9:1 di atas latar)
val RingColor = Color(0xFF503A36)
// Kontras: putih di atas #FF2D4A cuma 3,7:1. Merah ini sedikit lebih gelap supaya lolos 4,5:1.
val Danger = Color(0xFFE5173F)
val OnDanger = Color(0xFFFFFFFF)

val Inter = FontFamily(Font(R.font.inter))

private val scheme = darkColorScheme(
    primary = Accent, onPrimary = Bg, background = Bg, onBackground = TextP,
    surface = CardBg, onSurface = TextP, onSurfaceVariant = TextS, outline = Track,
    error = Danger, onError = OnDanger,
    secondaryContainer = CardBg, onSecondaryContainer = TextP,
    surfaceVariant = CardBg, surfaceContainer = CardBg, surfaceContainerHigh = CardBg,
)

private val type = Typography().run {
    fun TextStyle.inter() = copy(fontFamily = Inter)
    copy(
        headlineMedium = headlineMedium.inter().copy(fontWeight = FontWeight.Bold, fontSize = 32.sp),
        titleMedium = titleMedium.inter(), bodyLarge = bodyLarge.inter(), bodyMedium = bodyMedium.inter(),
        labelLarge = labelLarge.inter(), labelSmall = labelSmall.inter(), bodySmall = bodySmall.inter(),
        displaySmall = displaySmall.inter().copy(fontSize = 34.sp),
    )
}

@Composable
fun IntercomTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = scheme, typography = type, content = content)
