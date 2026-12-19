package com.example.intercom.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.intercom.audio.EffectsStatus
import com.example.intercom.audio.Route
import com.example.intercom.call.CallUiState
import com.example.intercom.call.Phase
import com.example.intercom.ui.theme.*

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier) = AppCard(modifier) {
    Text(label, color = TextS, fontSize = 13.sp)
    Text(value, color = TextP, fontSize = 26.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun InfoRow(k: String, v: String) = Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(k, color = TextS, modifier = Modifier.weight(1f)); Text(v, color = TextP, fontWeight = FontWeight.SemiBold)
}

@Composable
fun DiagnosticsScreen(s: CallUiState, onCopyLog: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Diagnostik", color = TextP, style = MaterialTheme.typography.headlineMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Latensi (ms)", "${s.latencyMs}", Modifier.weight(1f))
            StatCard("Paket hilang", "%.1f%%".format(s.lossPct), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Bitrate Opus", "${s.bitrateKbps} kbps", Modifier.weight(1f))
            StatCard("Sinyal BT", s.signal, Modifier.weight(1f))
        }
        AppCard {
            InfoRow("Transport", s.transportName)
            InfoRow("Jalur audio", if (s.route == Route.TWS) "TWS / HFP" else "Speaker HP")
            InfoRow("Echo cancellation", if (s.effects.aec) "Aktif" else "Tidak tersedia")
            InfoRow("Noise suppression", if (s.effects.ns) "Aktif" else "Tidak tersedia")
        }
        PrimaryButton("Salin Log Tes", onClick = onCopyLog)
        SecondaryButton("Kembali ke Panggilan", onClick = onBack)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF14173F)
@Composable
private fun DiagPreview() = IntercomTheme {
    DiagnosticsScreen(CallUiState(Phase.ACTIVE, "Budi", latencyMs = 112, lossPct = 1.2f, bitrateKbps = 21,
        signal = "Bagus", effects = EffectsStatus(true, true, false)), {}, {})
}
