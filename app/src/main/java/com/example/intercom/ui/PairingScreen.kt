package com.example.intercom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.intercom.data.Peer
import com.example.intercom.ui.theme.*

/** Kartu status ringkas. Jika belum siap, seluruh kartu bisa diketuk untuk memperbaikinya. */
@Composable
private fun StatusCard(
    label: String, value: String, ok: Boolean, hint: String?, onClick: () -> Unit, modifier: Modifier = Modifier,
) = Column(
    modifier.clip(RoundedCornerShape(22.dp)).background(CardBg)
        .clickable(enabled = !ok && hint != null, onClick = onClick).padding(16.dp)
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        StatusDot(ok); Spacer(Modifier.width(8.dp))
        Text(label, color = TextS, fontSize = 13.sp)
    }
    Spacer(Modifier.height(6.dp))
    Text(value, color = TextP, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    if (!ok && hint != null) Text(hint, color = Accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun ModeSwitch(mode: Mode, onMode: (Mode) -> Unit) =
    Row(Modifier.fillMaxWidth().height(52.dp).background(Pill, RoundedCornerShape(50)).padding(4.dp)) {
        listOf(Mode.AUTO to "Otomatis", Mode.OFFLINE to "Offline", Mode.ONLINE to "Online · Segera").forEach { (m, label) ->
            val sel = mode == m
            val enabled = m != Mode.ONLINE
            Box(
                Modifier.weight(if (m == Mode.ONLINE) 1.4f else 1f).fillMaxHeight()
                    .background(if (sel) Accent else Color.Transparent, RoundedCornerShape(50))
                    .clickable(enabled = enabled) { onMode(m) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, fontSize = 13.sp, maxLines = 1, softWrap = false, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                    color = when { sel -> Bg; enabled -> TextP; else -> Muted2 })
            }
        }
    }

@Composable
fun PairingScreen(
    s: PairingState,
    onEnableBt: () -> Unit, onAskPerms: () -> Unit, onOpenBtSettings: () -> Unit,
    onChoosePeer: (Peer) -> Unit, onMode: (Mode) -> Unit,
    onStartCall: () -> Unit, onWaitCall: () -> Unit, onMusic: () -> Unit,
    onSound: () -> Unit, onGo: () -> Unit, goEnabled: Boolean,
) {
    var picker by remember { mutableStateOf(false) }
    ScreenBackdrop {
      Column(Modifier.fillMaxSize()) {
        // Isi bisa digulir DI ATAS bilah bawah. Bilah tidak lagi menimpa tombol.
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoadUpLogo(37.dp); Spacer(Modifier.width(10.dp)); RoadUpWordmark(26.sp)
                Spacer(Modifier.weight(1f))
                Text("MODE OFFLINE SIAP", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            }
            Spacer(Modifier.height(8.dp))
            Text("Siap berangkat?", color = TextP, style = MaterialTheme.typography.headlineMedium, fontSize = 30.sp)
            Text("Touring bareng, tetap terhubung.", color = TextS, fontSize = 15.sp)
            Spacer(Modifier.height(4.dp))

            // Dua kartu selalu sama tinggi, walau teks salah satunya membungkus.
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatusCard("Bluetooth", if (s.btOn) "Menyala" else "Mati", s.btOn, "Ketuk: nyalakan", onEnableBt, Modifier.weight(1f).fillMaxHeight())
                StatusCard("Headset TWS", s.twsName ?: "Belum terhubung", s.twsName != null, "Ketuk: pengaturan", onOpenBtSettings, Modifier.weight(1f).fillMaxHeight())
            }
            StatusCard("Izin", if (s.permsOk) "Izin diberikan" else "Izin diperlukan", s.permsOk, "Ketuk: beri izin", onAskPerms, Modifier.fillMaxWidth())

            Text("PASANGAN TERSIMPAN", color = TextS, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp, modifier = Modifier.padding(top = 8.dp))
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (s.peer == null) {
                        Column(Modifier.weight(1f)) {
                            Text("Belum ada pasangan", color = TextP, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Text("Pilih dari perangkat yang sudah dipasangkan.", color = TextS, fontSize = 13.sp)
                        }
                        TextButton({ picker = true }, Modifier.heightIn(min = 48.dp), enabled = s.permsOk) {
                            Text("Pilih pasangan", color = if (s.permsOk) Accent else Muted2, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Avatar(s.peer.name, 44); Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.peer.name, color = TextP, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text(s.peer.model, color = TextS, fontSize = 14.sp)
                        }
                        TextButton({ picker = true }, Modifier.heightIn(min = 48.dp)) {
                            Text("Ganti", color = Accent, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            ModeSwitch(s.mode, onMode)
            Spacer(Modifier.height(2.dp))
            PrimaryButton("Mulai Panggilan", enabled = s.ready, onClick = onStartCall)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SecondaryButton("Tunggu Panggilan", enabled = s.ready, modifier = Modifier.weight(1f), onClick = onWaitCall)
                SecondaryButton("Putar Musik", modifier = Modifier.weight(1f), onClick = onMusic)
            }
        }
        BottomBar(onHome = {}, onGo = onGo, onSound = onSound, goEnabled = goEnabled)
      }
    }

    if (picker) AlertDialog(
        onDismissRequest = { picker = false },
        containerColor = CardBg,
        title = { Text("Pilih pasangan", color = TextP) },
        text = {
            if (s.bonded.isEmpty()) Text("Belum ada perangkat terpasang. Pair dulu di pengaturan Bluetooth.", color = TextS)
            else Column { s.bonded.forEach { p ->
                TextButton({ onChoosePeer(p); picker = false }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("${p.name} · ${p.model}", color = TextP, modifier = Modifier.fillMaxWidth())
                }
            } }
        },
        confirmButton = { TextButton({ picker = false }) { Text("Tutup", color = Accent) } },
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF14173F, widthDp = 390, heightDp = 844)
@Composable
private fun PairingPreview() = IntercomTheme {
    PairingScreen(
        PairingState(btOn = true, permsOk = true, twsName = null, peer = Peer("Galaxy A04e", "00:11", "Ponsel")),
        {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, true)
}
