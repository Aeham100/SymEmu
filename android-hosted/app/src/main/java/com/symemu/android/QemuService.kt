// QemuService.kt: keeps the ":qemu" process alive while its phone is on, also when the user looks at another app (the EKA1
// phones write their memory only when they are turned off). It does nothing itself; EmulatorActivity ends it.
package com.symemu.android

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder

class QemuService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("phone", tr(R.string.ch_phone), NotificationManager.IMPORTANCE_LOW))
        val id = intent?.getStringExtra(EmulatorActivity.PHONE)
        val back = PendingIntent.getActivity(this, 1, Intent(this, EmulatorActivity::class.java).putExtra(EmulatorActivity.PHONE, id)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = Notification.Builder(this, "phone")
            .setContentTitle(tr(R.string.ntf_running, Phones.find(id)?.name ?: "SymEmu"))
            .setContentText(tr(R.string.ntf_back))
            .setSmallIcon(R.drawable.ic_running)
            .setContentIntent(back)
            .setOngoing(true)
            .build()
        startForeground(2, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        return START_NOT_STICKY
    }
}
