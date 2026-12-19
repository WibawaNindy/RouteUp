package com.example.intercom.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.intercom.Permissions
import com.example.intercom.call.Phase

@Composable
fun AppNav(vm: MainViewModel = viewModel()) {
    val nav = rememberNavController()
    val ctx = LocalContext.current
    val ui by vm.ui.collectAsStateWithLifecycle()
    val call by vm.call.collectAsStateWithLifecycle()
    val level by vm.level.collectAsStateWithLifecycle()
    val music by vm.music.collectAsStateWithLifecycle()
    val sound by vm.sound.collectAsStateWithLifecycle()
    val clip = LocalClipboardManager.current

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { vm.refresh() }
    val btLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { vm.refresh() }
    val pickSongs = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { vm.addTracks(it) }

    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) vm.refresh() }
        owner.lifecycle.addObserver(o); onDispose { owner.lifecycle.removeObserver(o) }
    }

    // Navigasi mengikuti state panggilan, bukan sebaliknya.
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    LaunchedEffect(call.phase, route) {
        if (call.phase != Phase.IDLE && route == "pairing") nav.navigate(if (call.musicOnly) "music" else "call")
        if (call.phase == Phase.IDLE && (route == "call" || route == "diag")) nav.navigate("pairing") { popUpTo("pairing") { inclusive = true } }
    }

    NavHost(nav, startDestination = "pairing") {
        composable("pairing") {
            PairingScreen(ui,
                onEnableBt = { btLauncher.launch(Intent(android.bluetooth.BluetoothAdapter.ACTION_REQUEST_ENABLE)) },
                onAskPerms = { permLauncher.launch(Permissions.required()) },
                onOpenBtSettings = { ctx.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) },
                onChoosePeer = vm::choosePeer, onMode = vm::setMode,
                onStartCall = { vm.startCall(false) }, onWaitCall = { vm.startCall(true) },
                onMusic = { nav.navigate("music") }, onSound = { nav.navigate("sound") },
                onGo = { if (call.phase != Phase.IDLE) nav.navigate(if (call.musicOnly) "music" else "call") else vm.startCall(false) },
                goEnabled = ui.ready || call.phase != Phase.IDLE)
        }
        composable("call") {
            CallScreen(call, level, onMute = { vm.setMuted(!call.muted) }, onRoute = vm::setRoute,
                onDiag = { nav.navigate("diag") }, onHangup = vm::hangup, onMusic = { nav.navigate("music") },
                onSound = { nav.navigate("sound") })
        }
        composable("music") {
            MusicScreen(music, call.phase, call.musicOnly, ui.ready, onAdd = { pickSongs.launch(arrayOf("audio/*")) }, onPlayIndex = vm::playTrack,
                onToggle = vm::toggleMusic, onNext = vm::nextTrack, onPrev = vm::prevTrack,
                onVolume = vm::setMusicVolume, onStartTogether = { vm.startCall(false, true) },
                onJoinTogether = { vm.startCall(true, true) }, onStopTogether = vm::hangup, onBack = { nav.popBackStack() })
        }
        composable("sound") {
            SoundScreen(sound, onMic = vm::setMicVolume, onVoice = vm::setVoiceVolume, onMusic = vm::setMusicVolume,
                onBack = { nav.popBackStack() })
        }
        composable("diag") {
            DiagnosticsScreen(call, onCopyLog = { clip.setText(AnnotatedString(vm.logText())) }, onBack = { nav.popBackStack() })
        }
    }
}
