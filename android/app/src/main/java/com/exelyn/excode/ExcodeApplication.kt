package com.exelyn.excode

import android.app.Application
import com.exelyn.excode.core.CoreBridge
import com.exelyn.excode.core.CoreService
import com.exelyn.excode.core.PrivateFiles
import com.exelyn.excode.core.SecureStore
import java.io.File

class ExcodeApplication : Application() {
    lateinit var core: CoreBridge
        private set
    lateinit var credentials: SecureStore
        private set

    override fun onCreate() {
        super.onCreate()
        // Every directory the engine touches is owner-only, created before the
        // process starts so the engine never has to widen a permission.
        val workspace = PrivateFiles.ensureDir(File(filesDir, "workspace"))
        val userspace = PrivateFiles.ensureDir(File(filesDir, "userspace"))
        val runtime = PrivateFiles.ensureDir(File(filesDir, "run"))

        credentials = SecureStore(this, SecureStore.KeystoreEnvelope())
        core = CoreBridge(
            socketPath = File(runtime, "core.sock"),
            tokenFile = File(runtime, "core.token"),
            root = workspace,
            userspace = userspace,
        )
        CoreService.ensureRunning(this)
    }
}
