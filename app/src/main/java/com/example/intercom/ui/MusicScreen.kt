package com.example.intercom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.intercom.call.Phase
import com.example.intercom.music.MusicUiState
import com.example.intercom.ui.theme.*

private fun fmt(ms: Long) = "%d:%02d".format(ms / 60000, (ms / 1000) % 60)

/** Status lagu. Lagu selesai (tanpa lagu berikutnya) = berhenti, sama seperti tombol stop. */
private fun songStatus(s: MusicUiState) = when {
    s.title.isEmpty() -> ""
    s.playing -> "Memutar"
    s.positionMs > 0 -> "Dijeda"
    s.isHost -> "Berhenti. Tekan putar untuk mulai dari awal."
    else -> "Berhenti"
}

@Composable
fun MusicScreen(
    s: MusicUiState, phase: Phase, musicOnly: Boolean, canLink: Boolean,
    onAdd: () -> Unit, onPlayIndex: (Int) -> Unit, onToggle: () -> Unit,
    onNext: () -> Unit, onPrev: () -> Unit, onVolume: (Int) -> Unit,
    onStartTogether: () -> Unit, onJoinTogether: () -> Unit, onStopTogether: () -> Unit, onBack: () -> Unit,
) {
    val host = s.isHost
    ScreenBackdrop {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("MUSIK BERSAMA", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Text(if (host) "Kamu host" else "Host mengatur musik", color = TextP, style = MaterialTheme.typography.headlineMedium)
            Text(
                when {
                    phase == Phase.CONNECTING -> "Menyambung..."
                    phase == Phase.RECONNECTING -> "Terputus, menyambung ulang..."
                    phase == Phase.IDLE -> "Belum terhubung. Lagu hanya terdengar di HP ini."
                    host -> "Terhubung. Teman ikut mendengar."
                    else -> "Hanya host yang bisa memutar dan mengatur volume."
                }, color = TextS, fontSize = 15.sp
            )

            // Musik bareng tanpa telepon: tanpa mic, TWS tetap kualitas musik.
            if (phase == Phase.IDLE) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SecondaryButton("Mulai bareng", enabled = canLink, modifier = Modifier.weight(1f), onClick = onStartTogether)
                    SecondaryButton("Gabung bareng", enabled = canLink, modifier = Modifier.weight(1f), onClick = onJoinTogether)
                }
                Text(
                    if (canLink) "Bareng = tanpa panggilan, tanpa mic. Satu HP Mulai (host), satu HP Gabung."
                    else "Nyalakan Bluetooth, beri izin, dan pilih pasangan di layar awal dulu.",
                    color = TextS, fontSize = 12.sp
                )
            } else if (musicOnly) {
                SecondaryButton(if (phase == Phase.ACTIVE) "Putus musik bareng" else "Batal", onClick = onStopTogether)
            }

            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).background(Accent, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.MusicNote, contentDescription = null, tint = Bg)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            s.title.ifEmpty { if (host) "Belum ada lagu dipilih" else "Menunggu host memutar lagu" },
                            color = TextP, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                        val st = songStatus(s)
                        if (st.isNotEmpty()) Text(st, color = TextS, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(14.dp))
                LinearProgressIndicator(
                    progress = { if (s.durationMs > 0) (s.positionMs.toFloat() / s.durationMs).coerceIn(0f, 1f) else 0f },
                    modifier = Modifier.fillMaxWidth(), color = Accent, trackColor = Track,
                )
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(fmt(s.positionMs), color = TextS, fontSize = 12.sp)
                    Text(fmt(s.durationMs), color = TextS, fontSize = 12.sp)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onPrev, Modifier.size(56.dp), enabled = host) {
                        Icon(Icons.Filled.SkipPrevious, contentDescription = "Lagu sebelumnya", tint = if (host) TextP else Muted2)
                    }
                    FilledIconButton(
                        onToggle, Modifier.size(72.dp), enabled = host,
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = Accent, contentColor = Bg,
                            disabledContainerColor = Track, disabledContentColor = TextS),
                    ) {
                        Icon(if (s.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (s.playing) "Jeda" else "Putar", modifier = Modifier.size(36.dp))
                    }
                    IconButton(onNext, Modifier.size(56.dp), enabled = host) {
                        Icon(Icons.Filled.SkipNext, contentDescription = "Lagu berikutnya", tint = if (host) TextP else Muted2)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.VolumeUp, contentDescription = "Volume", tint = TextS)
                    Slider(
                        value = s.volume / 100f, onValueChange = { onVolume((it * 100).toInt()) }, enabled = host,
                        modifier = Modifier.weight(1f).padding(start = 8.dp), colors = appSliderColors(),
                    )
                    Text("${s.volume}%", color = TextS, fontSize = 13.sp, modifier = Modifier.width(44.dp))
                }
            }

            if (s.error != null) Text(s.error, color = Pink, fontSize = 13.sp)

            if (host) {
                if (s.playlist.isEmpty()) {
                    Text("Tambah lagu dari HP kamu. Format mp3, m4a, ogg, flac, wav.", color = TextS, fontSize = 15.sp,
                        modifier = Modifier.weight(1f))
                } else {
                    LazyColumn(Modifier.weight(1f)) {
                        itemsIndexed(s.playlist) { i, name ->
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onPlayIndex(i) },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("${i + 1}", color = TextS, modifier = Modifier.width(28.dp))
                                Text(name, color = if (i == s.index) Accent else TextP, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    fontWeight = if (i == s.index) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                }
                PrimaryButton("Tambah lagu", onClick = onAdd)
            } else {
                Spacer(Modifier.weight(1f))
            }
            SecondaryButton("Kembali", onClick = onBack)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF14173F, widthDp = 390, heightDp = 844)
@Composable
private fun MusicHostPreview() = IntercomTheme {
    MusicScreen(
        MusicUiState(isHost = true, linked = true, playlist = listOf("Sheila On 7 - Dan", "Dewa 19 - Pupus", "Noah - Separuh Aku"),
            index = 1, title = "Dewa 19 - Pupus", playing = true, volume = 70, positionMs = 83000, durationMs = 245000),
        Phase.ACTIVE, true, true, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
}

@Preview(showBackground = true, backgroundColor = 0xFF14173F, widthDp = 390, heightDp = 844)
@Composable
private fun MusicGuestPreview() = IntercomTheme {
    MusicScreen(
        MusicUiState(isHost = false, linked = true, title = "Dewa 19 - Pupus", playing = true, volume = 70,
            positionMs = 83000, durationMs = 245000),
        Phase.ACTIVE, true, true, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
}

@Preview(showBackground = true, backgroundColor = 0xFF14173F, widthDp = 390, heightDp = 844)
@Composable
private fun MusicIdlePreview() = IntercomTheme {
    MusicScreen(MusicUiState(), Phase.IDLE, false, true, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
}
