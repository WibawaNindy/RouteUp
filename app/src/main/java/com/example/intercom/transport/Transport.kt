package com.example.intercom.transport

import kotlinx.coroutines.flow.StateFlow

enum class LinkState { IDLE, CONNECTING, CONNECTED, RECONNECTING, CLOSED }

/** Audio TIDAK boleh tahu soal Bluetooth. Nanti WifiDirect/WebRTC cukup implement ini. */
interface Transport {
    val name: String
    val state: StateFlow<LinkState>
    var onReceive: ((ByteArray) -> Unit)?
    fun connect()                       // non-blocking; reconnect jalan otomatis di dalam
    suspend fun send(bytes: ByteArray)  // drop diam-diam jika link putus
    fun close()
}
