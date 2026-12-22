package com.exelyn.excode

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.exelyn.excode.ui.shell.WorkspaceShell

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val core = (application as ExcodeApplication).core
        setContent {
            WorkspaceShell(core = core)
        }
    }
}
