package com.exelyn.excode.ui.app

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.exelyn.excode.ui.onboarding.ConnectScreen
import com.exelyn.excode.ui.onboarding.WelcomeScreen
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.workspace.WorkspaceScreen
import kotlinx.coroutines.delay
import com.exelyn.excode.ui.env.exImage
import com.exelyn.excode.ui.env.LocalEnv
import com.exelyn.excode.ui.copy.Copy
import com.exelyn.excode.ui.copy.Lang
import com.exelyn.excode.ui.copy.LocalCopy
import androidx.compose.runtime.CompositionLocalProvider

/** Root of the app: splash, onboarding, workspace. */
@Composable
fun ExcodeApp(state: ExcodeState, version: String) {
    LaunchedEffect(Unit) {
        delay(600)
        state.splashDone()
    }

    val env = LocalEnv.current
    val lang = Lang.of(state.prefs.string("ui.lang", env.language()))
    CompositionLocalProvider(LocalCopy provides Copy.of(lang)) {
    Crossfade(targetState = state.stage, animationSpec = tween(220), label = "stage") { stage ->
        when (stage) {
            Stage.Splash -> Splash()
            Stage.Onboarding -> when (state.screen) {
                "connect" -> ConnectScreen(state = state, onBack = { state.screen = "welcome" }, onDone = { state.finishOnboarding() })
                else -> WelcomeScreen(
                    folder = state.folder,
                    version = version,
                    onGitHub = { state.screen = "connect" },
                    onContinue = { state.finishOnboarding() },
                    onNewProject = { state.finishOnboarding() },
                    onConnectAgent = { state.screen = "connect" },
                    onSkip = { state.finishOnboarding() },
                )
            }

            Stage.Workspace -> WorkspaceScreen(state = state)
        }
    }
    }
}

@Composable
private fun Splash() {
    Box(Modifier.fillMaxSize().background(Excode.base), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Image(
                painter = exImage("excode_app_icon"),
                contentDescription = null,
                modifier = Modifier.size(88.dp).clip(RoundedCornerShape(24.dp)),
            )
            Image(
                painter = exImage("excode_wordmark"),
                contentDescription = "Excode",
                modifier = Modifier.widthIn(max = 132.dp).height(34.dp),
            )
        }
    }
}
