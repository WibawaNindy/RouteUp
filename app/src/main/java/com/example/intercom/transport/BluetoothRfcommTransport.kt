package com.example.intercom.transport

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.IOException
import java.io.OutputStream
import java.util.UUID

@SuppressLint("MissingPermission") // izin dicek di UI sebelum service start
class BluetoothRfcommTransport(
    private val adapter: BluetoothAdapter,
    private val peer: BluetoothDevice,
    private val isServer: Boolean,
) : Transport {
    companion object {
        val SERVICE_UUID: UUID = UUID.fromString("7a1c4b52-3d0e-4f6a-9b8c-2e5d1f0a6c33")
        private const val RETRY_MS = 1500L
    }

    override val name = "Bluetooth RFCOMM"
    private val _state = MutableStateFlow(LinkState.IDLE)
    override val state: StateFlow<LinkState> = _state
    override var onReceive: ((ByteArray) -> Unit)? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeLock = Mutex()
    @Volatile private var out: OutputStream? = null
    @Volatile private var socket: BluetoothSocket? = null
    @Volatile private var server: BluetoothServerSocket? = null

    override fun connect() {
        scope.launch {
            var first = true
            while (isActive) {
                _state.value = if (first) LinkState.CONNECTING else LinkState.RECONNECTING
                val s = try { open() } catch (e: IOException) { null }
                if (s == null) { delay(RETRY_MS); continue }
                first = false
                socket = s; out = s.outputStream
                _state.value = LinkState.CONNECTED
                try { readLoop(s) } catch (_: IOException) { }
                out = null
                runCatching { s.close() }
            }
        }
    }

    private fun open(): BluetoothSocket? {
        if (isServer) {
            val ss = adapter.listenUsingRfcommWithServiceRecord("Intercom", SERVICE_UUID)
            server = ss
            val s = try { ss.accept() } finally { runCatching { ss.close() } }
            // Hanya terima pasangan yang tersimpan.
            if (s.remoteDevice.address != peer.address) { s.close(); return null }
            return s
        }
        // RAWAN: discovery aktif bikin connect() lambat dan gagal. Selalu cancel dulu.
        adapter.cancelDiscovery()
        val s = peer.createRfcommSocketToServiceRecord(SERVICE_UUID)
        try { s.connect() } catch (e: IOException) { runCatching { s.close() }; throw e }
        return s
    }

    private fun readLoop(s: BluetoothSocket) {
        val din = DataInputStream(BufferedInputStream(s.inputStream))
        val hdr = ByteArray(2)
        while (true) {
            din.readFully(hdr)
            val payload = ByteArray(Framing.readLength(hdr[0], hdr[1]))
            din.readFully(payload)
            if (payload.isNotEmpty()) onReceive?.invoke(payload)
        }
    }

    override suspend fun send(bytes: ByteArray) {
        val o = out ?: return
        writeLock.withLock {
            withContext(Dispatchers.IO) {
                try { o.write(Framing.frame(bytes)); o.flush() }
                catch (e: IOException) { runCatching { socket?.close() } } // memicu readLoop keluar -> reconnect
            }
        }
    }

    override fun close() {
        _state.value = LinkState.CLOSED
        scope.cancel()
        runCatching { server?.close() }
        runCatching { socket?.close() }
    }
}
