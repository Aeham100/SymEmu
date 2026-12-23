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
            .createNotificationChannel(NotificationChannel("phone", "Running phone", NotificationManager.IMPORTANCE_LOW))
        val back = PendingIntent.getActivity(this, 1, packageManager.getLaunchIntentForPackage(packageName), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "phone")
            .setContentTitle("${intent?.getStringExtra(EmulatorActivity.PHONE) ?: "A phone"} is on")
            .setContentText("Tap to go back to it")
            .setSmallIcon(R.drawable.ic_running)
            .setContentIntent(back)
            .setOngoing(true)
            .build()
        startForeground(2, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        return START_NOT_STICKY
    }
}
