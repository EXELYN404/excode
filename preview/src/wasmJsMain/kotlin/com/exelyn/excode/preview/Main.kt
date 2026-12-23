package com.exelyn.excode.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.ComposeViewport
import org.jetbrains.compose.resources.Font
import com.exelyn.excode.preview.resources.Res
import com.exelyn.excode.preview.resources.geist_mono_400
import com.exelyn.excode.preview.resources.geist_mono_500
import com.exelyn.excode.preview.resources.geist_mono_600
import com.exelyn.excode.preview.resources.geist_sans_400
import com.exelyn.excode.preview.resources.geist_sans_500
import com.exelyn.excode.preview.resources.geist_sans_600
import com.exelyn.excode.preview.resources.geist_sans_700
import com.exelyn.excode.ui.app.ExcodeApp
import com.exelyn.excode.ui.app.ExcodeState
import com.exelyn.excode.ui.app.Pane
import com.exelyn.excode.ui.app.SheetId
import com.exelyn.excode.ui.app.Stage
import com.exelyn.excode.ui.env.LocalEnv
import com.exelyn.excode.ui.env.LocalKeyboardVisible
import com.exelyn.excode.ui.env.TypeRamp
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeType
import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.HTMLElement

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val env = WebEnv()
    val query = queryParams()
    // The extra keys bar rides the IME on a phone; the browser has no IME, so a
    // touch viewport keeps it and a desktop review turns it on with ?keys=1.
    val showKeys = query["keys"] == "1" || env.coarsePointer
    if (query["reset"] == "1") {
        listOf("excode.shell.onboarded", "excode.shell.agent", "excode.shell.model").forEach {
            window.localStorage.removeItem(it)
        }
    }

    ComposeViewport(document.getElementById("excode-app") as HTMLElement) {
        InstallFaces()
        val state = remember {
            ExcodeState(env.prefs).apply {
                if (stage == Stage.Workspace) {
                    Pane.entries.firstOrNull { it.name.equals(query["pane"], true) }?.let { pane = it }
                    query["atab"]?.toIntOrNull()?.let { agentTab = it }
                    when (query["sheet"]) {
                        "agent" -> agentSheet = true
                        "run" -> runSheet = true
                        "model" -> sheet = SheetId.Model
                        "folder" -> sheet = SheetId.Folder
                    }
                }
            }
        }
        CompositionLocalProvider(LocalEnv provides env, LocalKeyboardVisible provides showKeys) {
            Box(Modifier.fillMaxSize().background(Excode.base)) {
                ExcodeApp(state = state, version = env.version)
            }
        }
    }
}

/** `?pane=shell` lands the reviewer directly on a panel, the way a tab tap would. */
private fun queryParams(): Map<String, String> =
    window.location.search.removePrefix("?").split('&')
        .mapNotNull { part ->
            val cut = part.indexOf('=')
            if (cut <= 0) null else part.substring(0, cut) to part.substring(cut + 1)
        }
        .toMap()

/** The faces travel with the preview, so the browser shapes text with the same metrics. */
@Composable
private fun InstallFaces() {
    val sans = FontFamily(
        Font(Res.font.geist_sans_400, FontWeight.Normal),
        Font(Res.font.geist_sans_500, FontWeight.Medium),
        Font(Res.font.geist_sans_600, FontWeight.SemiBold),
        Font(Res.font.geist_sans_700, FontWeight.Bold),
    )
    val mono = FontFamily(
        Font(Res.font.geist_mono_400, FontWeight.Normal),
        Font(Res.font.geist_mono_500, FontWeight.Medium),
        Font(Res.font.geist_mono_600, FontWeight.SemiBold),
    )
    SideEffect { ExcodeType.install(TypeRamp(sans, mono)) }
}
