package com.example.intercom.ui

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.net.Uri
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.intercom.IntercomApp
import com.example.intercom.Permissions
import com.example.intercom.audio.AudioRouter
import com.example.intercom.audio.Route
import com.example.intercom.call.Phase
import com.example.intercom.data.Volumes
import com.example.intercom.data.PairStore
import com.example.intercom.data.Peer
import com.example.intercom.service.CallService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class Mode { AUTO, OFFLINE, ONLINE }

data class PairingState(
    val btOn: Boolean = false,
    val permsOk: Boolean = false,
    val twsName: String? = null,
    val peer: Peer? = null,
    val bonded: List<Peer> = emptyList(),
    val mode: Mode = Mode.AUTO,
) { val ready get() = btOn && permsOk && peer != null }

/** Semua logika di sini / controller. Composable hanya baca state. */
class MainViewModel(private val app: Application) : AndroidViewModel(app) {
    private val ctrl = (app as IntercomApp).controller
    private val store = PairStore(app)
    private val _ui = MutableStateFlow(PairingState())
    val ui: StateFlow<PairingState> = _ui
    val call = ctrl.state
    val level = ctrl.level
    val music = ctrl.music.state

    /** Gabungan volume untuk layar Suara. */
    val sound: StateFlow<SoundState> = combine(ctrl.volumes, ctrl.music.state, ctrl.state) { v, m, c ->
        SoundState(mic = v.mic, voice = v.voice, music = m.volume, musicEditable = m.isHost,
            callActive = c.phase != Phase.IDLE && !c.musicOnly)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SoundState())

    private var persistJob: Job? = null
    private var savedMusic = 80

    init {
        viewModelScope.launch { store.peer.collect { p -> _ui.update { it.copy(peer = p) } } }
        // Pulihkan volume terakhir.
        viewModelScope.launch {
            val v = store.volumes.first()
            savedMusic = v.music
            ctrl.setMicVolume(v.mic); ctrl.setVoiceVolume(v.voice); ctrl.music.setVolume(v.music)
        }
    }

    /** Simpan volume 0,4 detik setelah slider berhenti. Volume lagu hanya disimpan saat kamu host. */
    private fun persist() {
        persistJob?.cancel()
        persistJob = viewModelScope.launch {
            delay(400)
            val m = ctrl.music.state.value
            if (m.isHost) savedMusic = m.volume
            store.saveVolumes(Volumes(ctrl.volumes.value.mic, ctrl.volumes.value.voice, savedMusic))
        }
    }

    @SuppressLint("MissingPermission")
    fun refresh() {
        val adapter = (app.getSystemService(android.content.Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
        val perms = Permissions.missing(app).isEmpty()
        val bonded = if (adapter != null && Permissions.canListBonded(app))
            adapter.bondedDevices.orEmpty().map { Peer(it.name ?: it.address, it.address, modelOf(it)) } else emptyList()
        _ui.update {
            it.copy(btOn = adapter?.isEnabled == true, permsOk = perms, bonded = bonded,
                twsName = if (Permissions.canListBonded(app)) AudioRouter(app).connectedHeadsetName() else null)
        }
    }

    @SuppressLint("MissingPermission")
    private fun modelOf(d: BluetoothDevice) = when (d.bluetoothClass?.majorDeviceClass) {
        BluetoothClass.Device.Major.PHONE -> "Ponsel"
        BluetoothClass.Device.Major.AUDIO_VIDEO -> "Audio"
        else -> "Perangkat BT"
    }

    fun choosePeer(p: Peer) { viewModelScope.launch { store.save(p) } }
    fun setMode(m: Mode) { if (m != Mode.ONLINE) _ui.update { it.copy(mode = m) } }

    fun startCall(asServer: Boolean, musicOnly: Boolean = false) {
        val p = _ui.value.peer ?: return
        ContextCompat.startForegroundService(app, CallService.startIntent(app, p, asServer, musicOnly))
    }
    fun hangup() { app.stopService(Intent(app, CallService::class.java)) }
    fun setMuted(m: Boolean) = ctrl.setMuted(m)
    fun setRoute(r: Route) = ctrl.setRoute(r)
    fun setMicVolume(v: Int) { ctrl.setMicVolume(v); persist() }
    fun setVoiceVolume(v: Int) { ctrl.setVoiceVolume(v); persist() }
    fun logText() = ctrl.logText()

    // Musik: semua logika ada di MusicController.
    fun addTracks(u: List<Uri>) = ctrl.music.addTracks(u)
    fun playTrack(i: Int) = ctrl.music.playIndex(i)
    fun toggleMusic() = ctrl.music.togglePlay()
    fun nextTrack() = ctrl.music.next()
    fun prevTrack() = ctrl.music.prev()
    fun setMusicVolume(v: Int) { ctrl.music.setVolume(v); persist() }
}
