package com.example.intercom.audio

import android.annotation.SuppressLint
import android.media.*
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import com.example.intercom.transport.Packet
import com.example.intercom.transport.Transport
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.abs
import kotlin.math.max

data class EffectsStatus(val aec: Boolean = false, val ns: Boolean = false, val agc: Boolean = false)

/** Tidak tahu Bluetooth. Hanya: mic -> opus -> transport.send, dan jitter -> decode -> speaker. */
class AudioEngine(private val scope: CoroutineScope) {
    val level = MutableStateFlow(0f)
    val effects = MutableStateFlow(EffectsStatus())
    @Volatile var muted = false
    @Volatile var micGain = 1f      // volume mic keluar (0..1)
    @Volatile var voiceGain = 1f    // volume suara teman masuk (0..1)
    val jitter = JitterBuffer(targetFrames = 3)
    @Volatile var bytesSent = 0L; private set

    private var rec: AudioRecord? = null
    private var track: AudioTrack? = null
    private var aec: AcousticEchoCanceler? = null
    private var ns: NoiseSuppressor? = null
    private var agc: AutomaticGainControl? = null
    private var jobs = listOf<Job>()

    @SuppressLint("MissingPermission")
    fun start(transport: Transport, input: AudioDeviceInfo?, output: AudioDeviceInfo?) {
        val fmtIn = AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE).setChannelMask(AudioFormat.CHANNEL_IN_MONO).build()
        val fmtOut = AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
        val minIn = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val minOut = AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)

        // RAWAN: buffer kecil = latensi rendah, tapi terlalu kecil = glitch. 4 frame = 80 ms batas bawah aman.
        val r = AudioRecord.Builder().setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
            .setAudioFormat(fmtIn).setBufferSizeInBytes(max(minIn, FRAME_BYTES * 4)).build()
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(fmtOut).setBufferSizeInBytes(max(minOut, FRAME_BYTES * 4))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY).build()
        input?.let { r.preferredDevice = it }
        output?.let { t.preferredDevice = it }
        rec = r; track = t

        val id = r.audioSessionId
        aec = if (AcousticEchoCanceler.isAvailable()) AcousticEchoCanceler.create(id)?.also { it.enabled = true } else null
        ns = if (NoiseSuppressor.isAvailable()) NoiseSuppressor.create(id)?.also { it.enabled = true } else null
        agc = if (AutomaticGainControl.isAvailable()) AutomaticGainControl.create(id)?.also { it.enabled = true } else null
        effects.value = EffectsStatus(aec != null, ns != null, agc != null)

        jobs = listOf(
            scope.launch(Dispatchers.IO) { captureLoop(r, transport) },
            scope.launch(Dispatchers.IO) { playLoop(t) },
        )
    }

    fun setDevices(input: AudioDeviceInfo?, output: AudioDeviceInfo?) {
        input?.let { rec?.preferredDevice = it }
        output?.let { track?.preferredDevice = it }
    }

    private suspend fun captureLoop(r: AudioRecord, transport: Transport) {
        val enc = OpusEnc(20)
        val pcm = ShortArray(FRAME_SAMPLES)
        val out = ByteArray(400)
        var seq = 0
        r.startRecording()
        while (currentCoroutineContext().isActive) {
            val n = r.read(pcm, 0, FRAME_SAMPLES, AudioRecord.READ_BLOCKING)
            if (n < FRAME_SAMPLES) continue
            var peak = 0
            for (s in pcm) peak = max(peak, abs(s.toInt()))
            level.value = (peak / 12000f).coerceIn(0f, 1f)
            if (muted) continue                       // mute: tidak kirim apa pun
            scale(pcm, micGain)
            val len = enc.encode(pcm, out)
            bytesSent += len
            transport.send(Packet.audio(seq, out, len))
            seq = (seq + 1) and 0xFFFF
        }
    }

    private fun playLoop(t: AudioTrack) {
        val dec = OpusDec()
        val pcm = ShortArray(FRAME_SAMPLES)
        t.play()
        // write() blocking memberi ritme 20 ms sendiri karena buffer track penuh.
        while (!Thread.currentThread().isInterrupted && t.playState != AudioTrack.PLAYSTATE_STOPPED) {
            when (val p = jitter.poll()) {
                is Pull.Frame -> dec.decode(p.data, pcm)
                Pull.Lost -> dec.conceal(pcm)
                Pull.Empty -> java.util.Arrays.fill(pcm, 0)
            }
            scale(pcm, voiceGain)
            if (t.write(pcm, 0, FRAME_SAMPLES, AudioTrack.WRITE_BLOCKING) < 0) break
        }
    }

    private fun scale(buf: ShortArray, g: Float) {
        if (g >= 1f) return
        for (i in buf.indices) buf[i] = (buf[i] * g).toInt().toShort()
    }

    fun stop() {
        jobs.forEach { it.cancel() }
        runCatching { rec?.stop() }; runCatching { rec?.release() }
        runCatching { track?.stop() }; runCatching { track?.release() }
        aec?.release(); ns?.release(); agc?.release()
        rec = null; track = null; level.value = 0f
    }
}
