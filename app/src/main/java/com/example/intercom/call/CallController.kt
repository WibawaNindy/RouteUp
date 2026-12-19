package com.example.intercom.call

import android.bluetooth.BluetoothManager
import android.content.Context
import com.example.intercom.audio.*
import com.example.intercom.data.Peer
import com.example.intercom.data.Volumes
import com.example.intercom.music.MusicController
import com.example.intercom.transport.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

enum class Phase { IDLE, CONNECTING, ACTIVE, RECONNECTING }

data class CallUiState(
    val phase: Phase = Phase.IDLE,
    val peerName: String = "",
    val muted: Boolean = false,
    val route: Route = Route.TWS,
    val seconds: Int = 0,
    val latencyMs: Int = 0,
    val lossPct: Float = 0f,
    val bitrateKbps: Int = 0,
    val signal: String = "-",
    val transportName: String = "Bluetooth RFCOMM",
    val effects: EffectsStatus = EffectsStatus(),
    val routeApplied: Boolean = true,
    val musicOnly: Boolean = false,
)

/** Pemilik panggilan. Dipakai CallService (hidup-mati) dan ViewModel (observe). */
class CallController(private val ctx: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow(CallUiState())
    val state: StateFlow<CallUiState> = _state
    private val _level = MutableStateFlow(0f)
    val level: StateFlow<Float> = _level

    /** Fitur musik bersama. Host = HP yang menekan "Mulai Panggilan". */
    val music = MusicController(ctx, scope)

    /** Volume mic dan suara teman. Bertahan antar panggilan; disimpan oleh ViewModel. */
    private val _vol = MutableStateFlow(Volumes())
    val volumes: StateFlow<Volumes> = _vol

    private val log = ArrayDeque<String>()
    private var transport: Transport? = null
    private var engine: AudioEngine? = null
    private var router: AudioRouter? = null
    private var jobs = listOf<Job>()
    @Volatile private var rttMs = 0.0
    private var connectedOnce = false

    fun start(peer: Peer, server: Boolean, musicOnly: Boolean = false) {
        if (_state.value.phase != Phase.IDLE) return
        val adapter = (ctx.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter ?: return
        val device = adapter.getRemoteDevice(peer.address)
        synchronized(log) { log.clear() }
        connectedOnce = false
        _state.value = CallUiState(phase = Phase.CONNECTING, peerName = peer.name, musicOnly = musicOnly)

        val t = BluetoothRfcommTransport(adapter, device, server).also { transport = it }
        t.onReceive = ::onPacket
        music.attach(t, host = !server)

        if (musicOnly) {
            // Musik bareng: tanpa mic, tanpa SCO, tanpa mode komunikasi. TWS tetap di jalur musik (A2DP).
            jobs = listOf(
                scope.launch { t.connect() },
                scope.launch { t.state.collect(::onLink) },
                scope.launch { pingLoop(t) },
            )
            return
        }

        val r = AudioRouter(ctx).also { router = it }
        val e = AudioEngine(scope).also { engine = it }
        e.micGain = _vol.value.mic / 100f
        e.voiceGain = _vol.value.voice / 100f
        jobs = listOf(
            scope.launch {
                // RAWAN: SCO butuh waktu naik. Tunggu maksimal 3 dtk, lalu fallback ke apa pun yang ada.
                val ok = r.apply(Route.TWS)
                var waited = 0
                while (!r.hasBtVoiceDevice() && waited < 3000) { delay(200); waited += 200 }
                e.start(t, r.inputFor(Route.TWS), r.outputFor(Route.TWS))
                _state.update { it.copy(routeApplied = ok, effects = e.effects.value) }
                t.connect()
            },
            scope.launch { e.level.collect { _level.value = it } },
            scope.launch { t.state.collect(::onLink) },
            scope.launch { statsLoop(t, e) },
        )
    }

    private fun onLink(s: LinkState) {
        music.setLinked(s == LinkState.CONNECTED)
        when (s) {
            LinkState.CONNECTED -> { connectedOnce = true; engine?.jitter?.reset(); _state.update { it.copy(phase = Phase.ACTIVE) } }
            LinkState.RECONNECTING -> _state.update { it.copy(phase = Phase.RECONNECTING) }
            LinkState.CONNECTING -> if (!connectedOnce) _state.update { it.copy(phase = Phase.CONNECTING) }
            else -> {}
        }
    }

    private fun onPacket(p: ByteArray) {
        when (p[0]) {
            Packet.AUDIO -> if (p.size > 3) engine?.jitter?.put(Packet.seqOf(p), Packet.opusOf(p))
            Packet.PING -> scope.launch { transport?.send(Packet.pong(Packet.tsOf(p))) }
            Packet.PONG -> rttMs = (System.nanoTime() - Packet.tsOf(p)) / 1_000_000.0
            Packet.MUSIC -> music.onMusicPacket(p)
            Packet.CONTROL -> music.onControl(p)
        }
    }

    /** Tiap 1 dtk: kirim ping, hitung bitrate/loss/latensi, tulis log nyata. */
    private suspend fun statsLoop(t: Transport, e: AudioEngine) {
        var sec = 0
        var lastBytes = 0L; var lastRecv = 0L; var lastLost = 0L
        while (currentCoroutineContext().isActive) {
            delay(1000)
            if (t.state.value == LinkState.CONNECTED) { sec++; t.send(Packet.ping(System.nanoTime())) }
            val j = e.jitter
            val dRecv = j.received - lastRecv; val dLost = j.lost - lastLost
            lastRecv = j.received; lastLost = j.lost
            val loss = if (dRecv + dLost > 0) dLost * 100f / (dRecv + dLost) else 0f
            val kbps = ((e.bytesSent - lastBytes) * 8 / 1000).toInt(); lastBytes = e.bytesSent
            // Latensi satu arah ~ RTT/2 + jitter buffer. Tidak termasuk delay internal TWS.
            val lat = (rttMs / 2 + j.targetMs).toInt()
            val sig = when { rttMs < 80 && loss < 2 -> "Bagus"; rttMs < 200 && loss < 8 -> "Sedang"; else -> "Buruk" }
            _state.update { it.copy(seconds = sec, latencyMs = lat, lossPct = loss, bitrateKbps = kbps, signal = sig) }
            addLog("t=${sec}s rtt=${"%.0f".format(rttMs)}ms lat=${lat}ms loss=${"%.1f".format(loss)}% " +
                "br=${kbps}kbps recv=${j.received} lost=${j.lost} underrun=${j.underruns} link=${t.state.value}")
        }
    }

    /** Menjaga link tetap terpantau saat musik bareng (tanpa suara panggilan). */
    private suspend fun pingLoop(t: Transport) {
        while (currentCoroutineContext().isActive) {
            delay(1000)
            if (t.state.value == LinkState.CONNECTED) t.send(Packet.ping(System.nanoTime()))
        }
    }

    private fun addLog(line: String) = synchronized(log) { log.addLast(line); if (log.size > 1800) log.removeFirst() }
    fun logText(): String = synchronized(log) { log.joinToString("\n") }

    fun setMuted(m: Boolean) { engine?.muted = m; _state.update { it.copy(muted = m) } }

    fun setMicVolume(v: Int) { val x = v.coerceIn(0, 100); engine?.micGain = x / 100f; _vol.update { it.copy(mic = x) } }
    fun setVoiceVolume(v: Int) { val x = v.coerceIn(0, 100); engine?.voiceGain = x / 100f; _vol.update { it.copy(voice = x) } }

    fun setRoute(route: Route) {
        val r = router ?: return
        val ok = r.apply(route)
        engine?.setDevices(r.inputFor(route), r.outputFor(route))
        _state.update { it.copy(route = route, routeApplied = ok) }
    }

    fun hangup() {
        jobs.forEach { it.cancel() }; jobs = emptyList()
        music.detach()
        engine?.stop(); transport?.close(); router?.release()
        engine = null; transport = null; router = null
        _level.value = 0f
        _state.value = CallUiState()
    }
}
