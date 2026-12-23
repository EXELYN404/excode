package com.exelyn.excode

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.exelyn.excode.core.AgentConfigStore
import com.exelyn.excode.platform.AndroidEnv
import com.exelyn.excode.ui.app.ExcodeApp
import com.exelyn.excode.ui.env.LocalEnv
import com.exelyn.excode.ui.app.ExcodeState
import com.exelyn.excode.ui.theme.Excode

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as ExcodeApplication
        val core = app.core
        val agents = AgentConfigStore(this, app.credentials)
        val version = runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName
        }.getOrNull() ?: "1.1.1"

        val env = AndroidEnv(applicationContext, core, agents, version)

        setContent {
            val state = remember { ExcodeState(env.prefs) }
            CompositionLocalProvider(LocalEnv provides env) {
                Surface(Modifier.fillMaxSize().background(Excode.base)) {
                    ExcodeApp(state = state, version = version)
                }
            }
        }
    }
}
