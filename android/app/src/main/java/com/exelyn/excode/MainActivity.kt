package com.exelyn.excode

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.exelyn.excode.ui.shell.WorkspaceShell
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {
    private val engineReady = AtomicBoolean(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val core = (application as ExcodeApplication).core
        val startedAt = SystemClock.uptimeMillis()

        thread(name = "excode-engine-handshake", isDaemon = true) {
            core.meta()
            engineReady.set(true)
        }

        splash.setKeepOnScreenCondition {
            !engineReady.get() && SystemClock.uptimeMillis() - startedAt < 1_200
        }

        setContent {
            WorkspaceShell(core = core)
        }
    }
}
