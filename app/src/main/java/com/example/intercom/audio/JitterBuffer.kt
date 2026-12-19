package com.example.intercom.audio

import java.util.TreeMap

sealed interface Pull {
    class Frame(val data: ByteArray) : Pull
    object Lost : Pull     // ada paket lebih baru, tapi yang ini tidak datang -> PLC
    object Empty : Pull    // buffer kosong -> diam, isi ulang dulu
}

/** Buffer kecil: mulai putar setelah [targetFrames] terkumpul (3 x 20 ms = 60 ms). */
class JitterBuffer(private val targetFrames: Int = 3, private val maxFrames: Int = 10) {
    private val map = TreeMap<Long, ByteArray>()
    private var next = -1L
    private var primed = false
    private var highest = -1L

    @get:Synchronized var received = 0L; private set
    @get:Synchronized var lost = 0L; private set
    @get:Synchronized var underruns = 0L; private set

    val targetMs get() = targetFrames * 20

    /** seq 16-bit diperluas ke Long supaya urutan aman saat wrap. */
    @Synchronized fun put(seq16: Int, data: ByteArray) {
        var ext: Long
        if (highest < 0) {
            ext = seq16.toLong()
        } else {
            val delta = (((seq16 - (highest.toInt() and 0xFFFF)) + 32768) and 0xFFFF) - 32768
            if (delta < -50) {          // pengirim mulai ulang aliran (lanjut/ganti lagu): mulai bersih
                map.clear(); next = -1; highest = -1; primed = false
                ext = seq16.toLong()
            } else {
                ext = highest + delta
            }
        }
        received++
        if (highest >= 0 && ext > highest + 1) lost += ext - highest - 1
        if (ext > highest) highest = ext
        if (next >= 0 && ext < next) return              // terlambat, buang
        if (map.size >= maxFrames) { map.pollFirstEntry(); next = map.firstKey() } // RAWAN: cegah delay menumpuk
        map[ext] = data
    }

    @Synchronized fun poll(): Pull {
        if (!primed) {
            if (map.size < targetFrames) return Pull.Empty
            primed = true; next = map.firstKey()
        }
        val d = map.remove(next)
        if (d != null) { next++; return Pull.Frame(d) }
        if (map.isEmpty()) { underruns++; primed = false; return Pull.Empty }
        next++; return Pull.Lost
    }

    @Synchronized fun reset() { map.clear(); next = -1; highest = -1; primed = false }
}
