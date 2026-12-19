package com.example.intercom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.intercom.audio.Route
import com.example.intercom.call.CallUiState
import com.example.intercom.call.Phase
import com.example.intercom.ui.theme.*

@Composable
fun CallScreen(
    s: CallUiState, level: Float,
    onMute: () -> Unit, onRoute: (Route) -> Unit, onDiag: () -> Unit, onHangup: () -> Unit,
    onMusic: () -> Unit, onSound: () -> Unit,
) {
    // Layar tetap menyala selama panggilan (setara FLAG_KEEP_SCREEN_ON).
    val view = LocalView.current
    DisposableEffect(Unit) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }

    var routeMenu by remember { mutableStateOf(false) }
    val bars = remember { mutableStateListOf<Float>().apply { repeat(24) { add(0f) } } }
    LaunchedEffect(level) { bars.add(level); if (bars.size > 24) bars.removeAt(0) }
    val ok = s.phase == Phase.ACTIVE

    ScreenBackdrop(circle = Bg3, cx = 195.dp, cy = 325.dp, r = 205.dp) {
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth()) { RoadUpWordmark(20.sp) }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.background(CardBg, RoundedCornerShape(50)).padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusDot(ok); Spacer(Modifier.width(10.dp))
                Text(
                    when (s.phase) { Phase.ACTIVE -> "Offline · Bluetooth"; Phase.CONNECTING -> "Menyambung..."
                        Phase.RECONNECTING -> "Terputus, menyambung ulang..."; Phase.IDLE -> "" },
                    color = TextP, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.weight(1f))
            Box(contentAlignment = Alignment.Center) {
                Box(Modifier.size(140.dp).background(RingColor, CircleShape))
                Avatar(s.peerName.ifEmpty { "?" }, size = 112)
            }
            Spacer(Modifier.height(20.dp))
            Text(s.peerName, color = TextP, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("%02d:%02d".format(s.seconds / 60, s.seconds % 60), color = TextS, fontSize = 22.sp)
            Spacer(Modifier.height(20.dp))

            // Visualizer dari amplitudo mic lokal.
            Row(Modifier.height(48.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                bars.forEach { Box(Modifier.width(4.dp).height((6 + 40 * it).dp).background(Accent, RoundedCornerShape(2.dp))) }
            }
            Spacer(Modifier.height(10.dp))
            Text("≈ ${s.latencyMs} ms · sinyal ${s.signal}", color = TextS, fontSize = 13.sp)
            if (!s.routeApplied) Text("Headset BT tidak ditemukan, rute belum terpasang", color = Pink, fontSize = 13.sp)
            Spacer(Modifier.weight(1f))

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    RoundAction(if (s.muted) Icons.Filled.MicOff else Icons.Filled.Mic, if (s.muted) "Bisu aktif" else "Bisukan", onMute, active = s.muted)
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    RoundAction(Icons.Filled.Headset, if (s.route == Route.TWS) "Headset" else "Speaker", { routeMenu = true })
                    DropdownMenu(routeMenu, { routeMenu = false }) {
                        DropdownMenuItem({ Text("TWS (Bluetooth)", color = TextP) }, { onRoute(Route.TWS); routeMenu = false },
                            modifier = Modifier.heightIn(min = 48.dp))
                        DropdownMenuItem({ Text("Speaker HP", color = TextP) }, { onRoute(Route.SPEAKER); routeMenu = false },
                            modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { RoundAction(Icons.Filled.MusicNote, "Musik", onMusic) }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { RoundAction(Icons.Filled.VolumeUp, "Suara", onSound) }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { RoundAction(Icons.Filled.Analytics, "Diagnostik", onDiag) }
            }
            Spacer(Modifier.height(24.dp))
            Button(onHangup, Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = Danger, contentColor = OnDanger)) {
                Text("Akhiri Panggilan", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF14173F, widthDp = 390, heightDp = 844)
@Composable
private fun CallPreview() = IntercomTheme {
    CallScreen(CallUiState(Phase.ACTIVE, "Galaxy A04e", seconds = 83, latencyMs = 112, signal = "Bagus"), 0.5f, {}, {}, {}, {}, {}, {})
}

@Preview(showBackground = true, backgroundColor = 0xFF14173F, widthDp = 390, heightDp = 844)
@Composable
private fun CallReconnectPreview() = IntercomTheme {
    CallScreen(CallUiState(Phase.RECONNECTING, "Galaxy A04e", seconds = 90, signal = "Buruk"), 0f, {}, {}, {}, {}, {}, {})
}
