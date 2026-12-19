package com.example.intercom.music

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import android.os.SystemClock
import android.provider.OpenableColumns
import com.example.intercom.audio.*
import com.example.intercom.transport.Packet
import com.example.intercom.transport.Transport
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.nio.ByteBuffer
import java.util.concurrent.CopyOnWriteArrayList

data class MusicUiState(
    val isHost: Boolean = true,
    val linked: Boolean = false,
    val playlist: List<String> = emptyList(),
    val index: Int = -1,
    val title: String = "",
    val playing: Boolean = false,
    val volume: Int = 80,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val error: String? = null,
)

/**
 * Host: baca file -> PCM -> (volume) -> Opus -> Transport, dan putar sendiri (ditunda sedikit biar sejajar).
 * Tamu: terima Opus -> jitter buffer 200 ms -> putar. Tamu tidak punya kontrol; ia hanya menerima status dari host.
 * Tanpa panggilan, host tetap bisa memutar lagu hanya di HP sendiri.
 */
class MusicController(private val ctx: Context, private val scope: CoroutineScope) {
    private companion object {
        const val CMD_STATE: Byte = 1
    }

    private class Track(val uri: Uri, val title: String)

    private val _state = MutableStateFlow(MusicUiState())
    val state: StateFlow<MusicUiState> = _state

    private val tracks = CopyOnWriteArrayList<Track>()
    @Volatile private var transport: Transport? = null
    @Volatile private var linkUp = false
    @Volatile private var dec: MusicDecoder? = null
    private var job: Job? = null
    private var lastBroadcast = 0L
    @Volatile private var musicSeq = 0      // BERLANJUT antar jeda/lagu. Jika di-reset, tamu membuang paket sebagai 'terlambat'
    private var volJob: Job? = null

    // ---------- dipanggil CallController ----------

    fun attach(t: Transport, host: Boolean) {
        transport = t
        if (host) {
            _state.update { it.copy(isHost = true) }
        } else {
            stopHost()
            tracks.clear()
            jitter.reset()
            _state.value = MusicUiState(isHost = false)
        }
    }

    fun setLinked(up: Boolean) {
        linkUp = up
        _state.update { it.copy(linked = up) }
        if (up) broadcast(force = true)      // tamu langsung tahu judul/volume terakhir
    }

    fun detach() {
        transport = null
        linkUp = false
        guestJob?.cancel(); guestJob = null
        if (!_state.value.isHost) _state.value = MusicUiState()      // tamu: bersihkan
        else _state.update { it.copy(linked = false) }               // host: lagu tetap jalan lokal
    }

    // ---------- kontrol host ----------

    fun addTracks(uris: List<Uri>) {
        if (!_state.value.isHost) return
        for (u in uris) tracks.add(Track(u, nameOf(u)))
        _state.update { it.copy(playlist = tracks.map { t -> t.title }) }
    }

    fun playIndex(i: Int) {
        if (!_state.value.isHost || i !in tracks.indices) return
        startJob {
            dec?.close(); dec = null
            val tr = tracks[i]
            val d = try {
                MusicDecoder(ctx, tr.uri)
            } catch (e: Exception) {
                _state.update { it.copy(error = "Format lagu tidak didukung: ${tr.title}", playing = false) }
                broadcast(force = true)
                return@startJob
            }
            dec = d
            _state.update { it.copy(index = i, title = tr.title, durationMs = d.durationMs, positionMs = 0, error = null) }
            playLoop()
        }
    }

    fun togglePlay() {
        val s = _state.value
        if (!s.isHost) return
        when {
            s.playing -> pause()
            dec != null -> startJob { playLoop() }
            tracks.isNotEmpty() -> playIndex(maxOf(s.index, 0))
        }
    }

    fun next() = playIndex(_state.value.index + 1)
    fun prev() = playIndex(maxOf(_state.value.index - 1, 0))

    fun setVolume(v: Int) {
        if (!_state.value.isHost) return
        _state.update { it.copy(volume = v.coerceIn(0, 100)) }
        broadcast()
        volJob?.cancel()                           // kirim nilai akhir setelah slider berhenti digeser
        volJob = scope.launch { delay(120); broadcast(force = true) }
    }

    private fun pause() {
        job?.cancel()
        _state.update { it.copy(playing = false) }
        broadcast(force = true)
    }

    private fun stopHost() {
        val old = job
        job = null
        scope.launch(Dispatchers.IO) {
            old?.cancelAndJoin()
            dec?.close(); dec = null
        }
    }

    @Synchronized
    private fun startJob(block: suspend () -> Unit) {
        val old = job
        job = scope.launch(Dispatchers.IO) {
            try {
                old?.cancelAndJoin()
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = "Gagal memutar: ${e.message}", playing = false) }
                broadcast(force = true)
            }
        }
    }

    private suspend fun playLoop() {
        val d = dec ?: return
        _state.update { it.copy(playing = true, error = null) }
        broadcast(force = true)

        val enc = MusicEnc()
        val track = buildTrack()
        val frame = ShortArray(MUSIC_FRAME * 2)
        val opus = ByteArray(1275)
        val delayQ = ArrayDeque<ShortArray>()
        var n = 0
        var finished = false
        track.play()
        try {
            while (currentCoroutineContext().isActive) {
                if (!d.read(frame)) { finished = true; break }
                val t = transport
                if (t != null && linkUp) {
                    val len = enc.encode(frame, opus)
                    t.send(Packet.music(musicSeq, opus, len))
                    musicSeq = (musicSeq + 1) and 0xFFFF
                }

                // RAWAN: suara lokal ditunda supaya tidak mendahului tamu. Atur LOCAL_SYNC_DELAY_FRAMES.
                val local = frame.copyOf()
                applyGain(local, _state.value.volume)     // volume hanya untuk telinga host; yang dikirim tetap penuh
                delayQ.addLast(local)
                if (delayQ.size > LOCAL_SYNC_DELAY_FRAMES) {
                    track.write(delayQ.removeFirst(), 0, frame.size, AudioTrack.WRITE_BLOCKING)
                }
                if (++n % 50 == 0) {                       // tiap ~1 detik
                    _state.update { it.copy(positionMs = d.positionMs) }
                    broadcast()
                }
            }
            if (finished) {
                while (delayQ.isNotEmpty()) track.write(delayQ.removeFirst(), 0, frame.size, AudioTrack.WRITE_BLOCKING)
                delay(150)
            }
        } finally {
            runCatching { if (finished) track.stop() else { track.pause(); track.flush() } }
            track.release()
        }
        if (finished) onTrackEnded()
    }

    private fun onTrackEnded() {
        val next = _state.value.index + 1
        if (next < tracks.size) {
            playIndex(next)
        } else {
            dec?.close(); dec = null
            _state.update { it.copy(playing = false, positionMs = 0) }
            broadcast(force = true)
        }
    }

    private fun applyGain(buf: ShortArray, vol: Int) {
        if (vol >= 100) return
        val g = vol / 100f                          // linear: 50% masih terdengar jelas
        for (i in buf.indices) buf[i] = (buf[i] * g).toInt().toShort()
    }

    // ---------- status ke tamu ----------

    private fun broadcast(force: Boolean = false) {
        val t = transport ?: return
        val s = _state.value
        if (!linkUp || !s.isHost) return
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastBroadcast < 150) return
        lastBroadcast = now
        val title = s.title.take(80).toByteArray(Charsets.UTF_8)
        val pkt = ByteBuffer.allocate(12 + title.size)
            .put(Packet.CONTROL).put(CMD_STATE)
            .put((if (s.playing) 1 else 0).toByte()).put(s.volume.toByte())
            .putInt(s.positionMs.toInt()).putInt(s.durationMs.toInt())
            .put(title).array()
        scope.launch { t.send(pkt) }
    }

    fun onControl(p: ByteArray) {
        if (_state.value.isHost || p.size < 12 || p[1] != CMD_STATE) return
        val bb = ByteBuffer.wrap(p)
        bb.position(2)
        val playing = bb.get() == 1.toByte()
        val vol = bb.get().toInt()
        val pos = bb.int
        val dur = bb.int
        val title = String(p, 12, p.size - 12, Charsets.UTF_8)
        guestVol = vol.coerceIn(0, 100)
        _state.update {
            it.copy(playing = playing, volume = vol, positionMs = pos.toLong(), durationMs = dur.toLong(), title = title)
        }
    }

    // ---------- sisi tamu ----------

    private val jitter = JitterBuffer(MUSIC_JITTER_FRAMES, 40)
    @Volatile private var guestVol = 80
    private var guestJob: Job? = null

    fun onMusicPacket(p: ByteArray) {
        if (_state.value.isHost || p.size <= 3) return
        jitter.put(Packet.seqOf(p), Packet.opusOf(p))
        if (guestJob == null) {
            guestJob = scope.launch(Dispatchers.IO) {
                try {
                    guestLoop()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    guestJob = null          // paket berikutnya memulai ulang
                }
            }
        }
    }

    private suspend fun guestLoop() {
        val dec = MusicDec()
        val track = buildTrack()
        val pcm = ShortArray(MUSIC_FRAME * 2)
        track.play()
        try {
            while (currentCoroutineContext().isActive) {
                when (val p = jitter.poll()) {
                    is Pull.Frame -> dec.decode(p.data, pcm)
                    Pull.Lost -> dec.conceal(pcm)
                    Pull.Empty -> java.util.Arrays.fill(pcm, 0)
                }
                applyGain(pcm, guestVol)          // volume host diterapkan di sini, setelah decode
                // Blocking write memberi ritme 20 ms.
                track.write(pcm, 0, pcm.size, AudioTrack.WRITE_BLOCKING)
            }
        } finally {
            runCatching { track.stop() }
            track.release()
        }
    }

    // ---------- bantu ----------

    private fun buildTrack(): AudioTrack {
        val min = AudioTrack.getMinBufferSize(MUSIC_RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
            )
            .setAudioFormat(
                AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(MUSIC_RATE).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()
            )
            .setBufferSizeInBytes(maxOf(min, MUSIC_FRAME * 2 * 2 * 4))   // 4 frame = 80 ms
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }

    private fun nameOf(u: Uri): String {
        val n = runCatching {
            ctx.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }.getOrNull()
        return (n ?: u.lastPathSegment ?: "Lagu").substringBeforeLast('.')
    }
}
