package com.example.intercom.audio

import org.concentus.OpusApplication
import org.concentus.OpusDecoder
import org.concentus.OpusEncoder
import org.concentus.OpusSignal

// Jalur musik terpisah dari suara ngobrol (suara: 16 kHz mono; musik: 48 kHz stereo).
const val MUSIC_RATE = 48000
const val MUSIC_FRAME = 960              // 20 ms per kanal
const val MUSIC_KBPS = 96                // naikkan ke 96 kalau HP kuat; turunkan kalau patah-patah
const val MUSIC_COMPLEXITY = 3           // 0-10. RAWAN: HP kelas bawah berat kalau terlalu tinggi
const val MUSIC_JITTER_FRAMES = 10       // buffer tamu 10 x 20 ms = 200 ms (musik tidak perlu secepat suara)
const val LOCAL_SYNC_DELAY_FRAMES = 8    // host menunda suaranya sendiri 160 ms supaya sejajar dengan tamu

class MusicEnc {
    private val enc = OpusEncoder(MUSIC_RATE, 2, OpusApplication.OPUS_APPLICATION_AUDIO).apply {
        setBitrate(MUSIC_KBPS * 1000)
        setSignalType(OpusSignal.OPUS_SIGNAL_MUSIC)
        setComplexity(MUSIC_COMPLEXITY)
    }
    fun encode(pcm: ShortArray, out: ByteArray): Int = enc.encode(pcm, 0, MUSIC_FRAME, out, 0, out.size)
}

class MusicDec {
    private val dec = OpusDecoder(MUSIC_RATE, 2)
    fun decode(data: ByteArray, out: ShortArray): Int = dec.decode(data, 0, data.size, out, 0, MUSIC_FRAME, false)
    fun conceal(out: ShortArray): Int = dec.decode(null, 0, 0, out, 0, MUSIC_FRAME, false)
}
