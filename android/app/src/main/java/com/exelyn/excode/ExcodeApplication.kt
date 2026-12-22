package com.exelyn.excode

import android.app.Application
import com.exelyn.excode.core.CoreBridge
import com.exelyn.excode.core.CoreService
import java.io.File

class ExcodeApplication : Application() {
    lateinit var core: CoreBridge
        private set

    override fun onCreate() {
        super.onCreate()
        val root = File(filesDir, "workspace").apply { mkdirs() }
        val userspace = File(filesDir, "userspace").apply { mkdirs() }
        core = CoreBridge(socketPath = File(filesDir, "run/core.sock"), root = root, userspace = userspace)
        CoreService.ensureRunning(this)
    }
}
