package com.example.intercom.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.intercom.IntercomApp
import com.example.intercom.MainActivity
import com.example.intercom.data.Peer

class CallService : Service() {
    companion object {
        private const val CH = "call"
        private const val ACTION_STOP = "stop"
        fun startIntent(ctx: Context, p: Peer, server: Boolean, musicOnly: Boolean = false) = Intent(ctx, CallService::class.java)
            .putExtra("name", p.name).putExtra("addr", p.address).putExtra("model", p.model).putExtra("server", server).putExtra("musicOnly", musicOnly)
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        if (i?.action == ACTION_STOP) { stopSelf(); return START_NOT_STICKY }
        val peer = Peer(i?.getStringExtra("name") ?: "", i?.getStringExtra("addr") ?: return START_NOT_STICKY,
            i.getStringExtra("model") ?: "Ponsel")
        val musicOnly = i.getBooleanExtra("musicOnly", false)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, "Panggilan", NotificationManager.IMPORTANCE_LOW))

        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, CallService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(this, CH)
            .setSmallIcon(android.R.drawable.stat_sys_headset)
            .setContentTitle(if (musicOnly) "Musik bareng aktif" else "Intercom aktif").setContentText("Terhubung ke ${peer.name}")
            .setContentIntent(open).setOngoing(true)
            .addAction(0, "Putus", stop).build()
        // RAWAN: Android 14 wajib deklarasi tipe. Harus cocok dengan manifest.
        ServiceCompat.startForeground(this, 1, n,
            if (musicOnly) ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE   // tanpa mic
            else ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        (application as IntercomApp).controller.start(peer, i.getBooleanExtra("server", false), musicOnly)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        (application as IntercomApp).controller.hangup()
        super.onDestroy()
    }
}
