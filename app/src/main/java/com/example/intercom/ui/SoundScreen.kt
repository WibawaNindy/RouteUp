package com.example.intercom.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.intercom.ui.theme.*

/** Nilai volume untuk layar Suara. Mic dan suara teman: lokal tiap HP. Lagu: diatur host. */
data class SoundState(
    val mic: Int = 100,
    val voice: Int = 100,
    val music: Int = 80,
    val musicEditable: Boolean = true,     // false = kamu tamu, volume lagu diatur host
    val callActive: Boolean = false,
)

@Composable
private fun SectionTitle(icon: ImageVector, text: String) = Row(verticalAlignment = Alignment.CenterVertically) {
    Icon(icon, contentDescription = null, tint = Accent)
    Spacer(Modifier.width(10.dp))
    Text(text, color = TextP, fontSize = 18.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun VolumeRow(label: String, value: Int, onChange: (Int) -> Unit, enabled: Boolean = true) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = TextP, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Text("$value%", color = TextS, fontSize = 14.sp)
    }
    Slider(value / 100f, { onChange((it * 100).toInt()) }, enabled = enabled, colors = appSliderColors())
}

@Composable
fun SoundScreen(s: SoundState, onMic: (Int) -> Unit, onVoice: (Int) -> Unit, onMusic: (Int) -> Unit, onBack: () -> Unit) =
    ScreenBackdrop {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("SUARA", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Text("Volume suara", color = TextP, style = MaterialTheme.typography.headlineMedium)
            Text("Atur suara panggilan dan lagu.", color = TextS, fontSize = 15.sp)

            AppCard {
                SectionTitle(Icons.Filled.Call, "Panggilan")
                VolumeRow("Mic saya", s.mic, onMic)
                Text("Kecilkan kalau suaramu terlalu keras di HP teman.", color = TextS, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                VolumeRow("Suara teman", s.voice, onVoice)
                Text(
                    if (s.callActive) "Kecilkan kalau suara teman terlalu keras."
                    else "Tersimpan, berlaku saat panggilan berikutnya.",
                    color = TextS, fontSize = 12.sp
                )
            }
            AppCard {
                SectionTitle(Icons.Filled.MusicNote, "Lagu")
                VolumeRow("Volume lagu", s.music, onMusic, enabled = s.musicEditable)
                Text(
                    if (s.musicEditable) "Berlaku untukmu dan teman yang ikut mendengar."
                    else "Volume lagu diatur oleh host.",
                    color = TextS, fontSize = 12.sp
                )
            }
            Spacer(Modifier.weight(1f))
            SecondaryButton("Kembali", onClick = onBack)
        }
    }

@Preview(showBackground = true, backgroundColor = 0xFF14173F, widthDp = 390, heightDp = 844)
@Composable
private fun SoundPreview() = IntercomTheme { SoundScreen(SoundState(mic = 70, voice = 90, music = 60, callActive = true), {}, {}, {}, {}) }

@Preview(showBackground = true, backgroundColor = 0xFF14173F, widthDp = 390, heightDp = 844)
@Composable
private fun SoundGuestPreview() = IntercomTheme { SoundScreen(SoundState(music = 60, musicEditable = false), {}, {}, {}, {}) }
