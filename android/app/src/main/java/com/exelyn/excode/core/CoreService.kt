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
import java.io.InputStream

/**
 * Hosts the Core Engine process so terminal sessions survive a UI detach.
 *
 * The engine runs with a fixed environment: no inherited variables, a PATH that
 * only lists app-owned and system directories, a private HOME and TMPDIR, and a
 * working directory inside app storage. It is started from `nativeLibraryDir`,
 * which keeps it compatible with the platform's execute-only-mapped-files rule.
 */
class CoreService : Service() {
    private var process: Process? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForeground(NOTIFICATION_ID, notification())
        process = launchCore()
    }

    private fun launchCore(): Process? {
        val libDir = File(applicationInfo.nativeLibraryDir).canonicalFile
        val binary = File(libDir, CORE_LIBRARY)
        if (!binary.isFile || !binary.canExecute()) return null
        if (!binary.canonicalPath.startsWith(libDir.path + File.separator)) return null

        val home = PrivateFiles.ensureDir(File(filesDir, "home"))
        val runtime = PrivateFiles.ensureDir(File(filesDir, "run"))
        val temp = PrivateFiles.ensureDir(File(cacheDir, "tmp"))
        val userspace = File(filesDir, "userspace").path
        val path = listOf("$userspace/bin", "$userspace/usr/bin", "/system/bin")
            .joinToString(":") { File(it).path }

        return runCatching {
            val builder = ProcessBuilder(binary.absolutePath).directory(filesDir)
            val env = builder.environment()
            env.clear()
            env["PATH"] = path
            env["HOME"] = home.path
            env["TMPDIR"] = temp.path
            env["EXCODE_RUN_DIR"] = runtime.path
            env["EXCODE_WORKSPACE"] = File(filesDir, "workspace").path
            env["LD_LIBRARY_PATH"] = libDir.path
            env["LANG"] = "C.UTF-8"
            env["TZ"] = "UTC"
            builder.redirectErrorStream(true)

            val started = builder.start()
            drain(started.inputStream)
            started
        }.getOrNull()
    }

    /** Keeps the pipe moving and retains only a bounded tail of the output. */
    private fun drain(stream: InputStream) {
        Thread({
            val window = ArrayDeque<String>()
            var retained = 0
            runCatching {
                stream.bufferedReader().useLines { lines ->
                    lines.forEach { line ->
                        val safe = Redaction.scrub(line)
                        window.addLast(safe)
                        retained += safe.length
                        while (retained > LOG_TAIL_CHARS && window.isNotEmpty()) {
                            retained -= window.removeFirst().length
                        }
                    }
                }
            }
        }, "excode-core-log").apply {
            isDaemon = true
            start()
        }
    }

    private fun notification(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Terminal session", NotificationManager.IMPORTANCE_LOW),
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
        private const val CORE_LIBRARY = "libexcode_core.so"
        private const val LOG_TAIL_CHARS = 8 * 1024

        fun ensureRunning(context: Context) {
            runCatching {
                context.startForegroundService(Intent(context, CoreService::class.java))
            }
        }
    }
}
