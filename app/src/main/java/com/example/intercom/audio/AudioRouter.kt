package com.example.intercom.audio

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build

enum class Route { TWS, SPEAKER }

/**
 * RAWAN: routing ke TWS lewat HFP/SCO. Selama SCO aktif, TWS pindah ke profil headset
 * (kualitas telepon), A2DP mati. Normal, bukan bug.
 */
@Suppress("DEPRECATION")
class AudioRouter(ctx: Context) {
    private val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private fun isBtVoice(d: AudioDeviceInfo) =
        d.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
            (Build.VERSION.SDK_INT >= 31 && d.type == AudioDeviceInfo.TYPE_BLE_HEADSET)

    /** Nama headset BT yang terhubung (A2DP/SCO/BLE) untuk kartu di layar Pairing. */
    fun connectedHeadsetName(): String? = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        .firstOrNull { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || isBtVoice(it) ||
            (Build.VERSION.SDK_INT >= 31 && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET) }
        ?.productName?.toString()

    fun hasBtVoiceDevice(): Boolean = if (Build.VERSION.SDK_INT >= 31)
        am.availableCommunicationDevices.any { isBtVoice(it) }
    else am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { isBtVoice(it) }

    /** @return true jika rute berhasil dipasang. */
    fun apply(route: Route): Boolean {
        am.mode = AudioManager.MODE_IN_COMMUNICATION
        return if (Build.VERSION.SDK_INT >= 31) {
            val wanted = if (route == Route.TWS)
                am.availableCommunicationDevices.firstOrNull { isBtVoice(it) }
            else am.availableCommunicationDevices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
            wanted?.let { am.setCommunicationDevice(it) } ?: false
        } else {
            if (route == Route.TWS) {
                am.isSpeakerphoneOn = false
                am.startBluetoothSco(); am.isBluetoothScoOn = true; true   // SCO butuh ~1 detik naik
            } else {
                am.stopBluetoothSco(); am.isBluetoothScoOn = false; am.isSpeakerphoneOn = true; true
            }
        }
    }

    fun inputFor(route: Route): AudioDeviceInfo? = am.getDevices(AudioManager.GET_DEVICES_INPUTS).firstOrNull {
        if (route == Route.TWS) isBtVoice(it) else it.type == AudioDeviceInfo.TYPE_BUILTIN_MIC
    }

    fun outputFor(route: Route): AudioDeviceInfo? = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull {
        if (route == Route.TWS) isBtVoice(it) else it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
    }

    fun release() {
        if (Build.VERSION.SDK_INT >= 31) am.clearCommunicationDevice()
        else { am.stopBluetoothSco(); am.isBluetoothScoOn = false; am.isSpeakerphoneOn = false }
        am.mode = AudioManager.MODE_NORMAL
    }
}
