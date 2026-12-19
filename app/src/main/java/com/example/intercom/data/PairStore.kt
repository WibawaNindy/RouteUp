package com.example.intercom.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class Peer(val name: String, val address: String, val model: String)

/** Volume tersimpan (0-100). mic dan voice lokal tiap HP; music dipakai saat jadi host. */
data class Volumes(val mic: Int = 100, val voice: Int = 100, val music: Int = 80)

private val Context.ds by preferencesDataStore("intercom")

class PairStore(private val ctx: Context) {
    private val kName = stringPreferencesKey("peer_name")
    private val kAddr = stringPreferencesKey("peer_addr")
    private val kModel = stringPreferencesKey("peer_model")
    private val kMic = intPreferencesKey("vol_mic")
    private val kVoice = intPreferencesKey("vol_voice")
    private val kMusic = intPreferencesKey("vol_music")

    val peer: Flow<Peer?> = ctx.ds.data.map { p ->
        val a = p[kAddr] ?: return@map null
        Peer(p[kName] ?: a, a, p[kModel] ?: "Ponsel")
    }

    val volumes: Flow<Volumes> = ctx.ds.data.map { p ->
        Volumes(p[kMic] ?: 100, p[kVoice] ?: 100, p[kMusic] ?: 80)
    }

    suspend fun save(p: Peer) = ctx.ds.edit {
        it[kName] = p.name; it[kAddr] = p.address; it[kModel] = p.model
    }

    suspend fun saveVolumes(v: Volumes) = ctx.ds.edit {
        it[kMic] = v.mic; it[kVoice] = v.voice; it[kMusic] = v.music
    }
}
