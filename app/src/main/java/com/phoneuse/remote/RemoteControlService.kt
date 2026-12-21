package com.phoneuse.remote

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder

/** Foreground service that holds the PC remote-control long-poll alive (only runs while the phone is paired). */
class RemoteControlService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (RemoteControlClient.pairing(this) == null) { stopSelf(); return START_NOT_STICKY }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("remote_control", "PC remote control", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, RemotePairActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "remote_control").setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("PC remote control is on").setContentText("Tap to see status or disconnect")
            .setContentIntent(open).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(7301, n, 0x40000000 /* specialUse */) else startForeground(7301, n)
        RemoteControlClient.startLoop(this)
        return START_STICKY
    }
}
