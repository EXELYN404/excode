package com.exelyn.excode.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import java.io.File

/** Hosts the Core Engine process so terminal sessions survive a UI detach. */
class CoreService : Service() {
    private var process: Process? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForeground(NOTIFICATION_ID, notification())
        process = launchCore()
    }

    private fun launchCore(): Process? {
        val binary = File(applicationInfo.nativeLibraryDir, "libexcode_core.so")
        if (!binary.exists()) return null
        return runCatching {
            ProcessBuilder(binary.absolutePath)
                .directory(filesDir)
                .redirectErrorStream(true)
                .start()
        }.getOrNull()
    }

    private fun notification(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Terminal session", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle("Excode")
            .setContentText("Shell session active")
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        process?.destroy()
        process = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "excode.session"
        private const val NOTIFICATION_ID = 41

        fun ensureRunning(context: Context) {
            runCatching {
                context.startForegroundService(Intent(context, CoreService::class.java))
            }
        }
    }
}
