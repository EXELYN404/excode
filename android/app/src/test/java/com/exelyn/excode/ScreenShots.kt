package com.exelyn.excode

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.exelyn.excode.core.AgentConfigStore
import com.exelyn.excode.core.CoreBridge
import com.exelyn.excode.core.SecureStore
import com.exelyn.excode.ui.app.ExcodeState
import com.exelyn.excode.ui.app.Pane
import com.exelyn.excode.ui.onboarding.ConnectScreen
import com.exelyn.excode.ui.onboarding.WelcomeScreen
import com.exelyn.excode.ui.workspace.WorkspaceScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders each surface to a PNG so the Android build can be compared against the
 * validated preview without a device in the loop.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xhdpi")
class ScreenShots {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val core = CoreBridge(
        socketPath = File("/tmp/excode-shot/core.sock"),
        tokenFile = File("/tmp/excode-shot/core.token"),
        root = File("/tmp/excode-shot/workspace"),
        userspace = File("/tmp/excode-shot/userspace"),
        uid = android.os.Process.myUid(),
    )

    private val agents by lazy {
        AgentConfigStore(compose.activity, SecureStore(compose.activity, plainEnvelope()))
    }

    @Test
    fun welcome() = render("welcome") {
        WelcomeScreen(
            folder = "~/excode",
            version = BuildConfig.VERSION_NAME,
            onGitHub = {},
            onContinue = {},
            onNewProject = {},
            onConnectAgent = {},
            onSkip = {},
        )
    }

    @Test
    fun connectTemplate() = render("connect-template") {
        ConnectScreen(state = ExcodeState(compose.activity), onBack = {}, onDone = {})
    }

    @Test
    fun connectProvider() = render("connect-provider") {
        val state = ExcodeState(compose.activity)
        state.step = 2
        ConnectScreen(state = state, onBack = {}, onDone = {})
    }

    @Test
    fun workspaceHome() = render("workspace-home") {
        WorkspaceScreen(state = ExcodeState(compose.activity), core = core, agents = agents)
    }

    @Test
    fun workspaceExplorer() = render("workspace-explorer") {
        val state = ExcodeState(compose.activity)
        state.pane = Pane.Explorer
        WorkspaceScreen(state = state, core = core, agents = agents)
    }

    @Test
    fun workspaceEditor() = render("workspace-editor") {
        val state = ExcodeState(compose.activity)
        state.pane = Pane.Editor
        WorkspaceScreen(state = state, core = core, agents = agents)
    }

    @Test
    fun workspaceShell() = render("workspace-shell") {
        val state = ExcodeState(compose.activity)
        state.pane = Pane.Shell
        WorkspaceScreen(state = state, core = core, agents = agents)
    }

    @Test
    fun workspaceAgent() = render("workspace-agent") {
        val state = ExcodeState(compose.activity)
        state.pane = Pane.Agent
        WorkspaceScreen(state = state, core = core, agents = agents)
    }

    @Test
    fun agentSheet() = render("sheet-agent") {
        val state = ExcodeState(compose.activity)
        state.agentSheet = true
        WorkspaceScreen(state = state, core = core, agents = agents)
    }

    @Test
    fun runSheet() = render("sheet-run") {
        val state = ExcodeState(compose.activity)
        state.runSheet = true
        WorkspaceScreen(state = state, core = core, agents = agents)
    }

    /** One directory per run: stale renders must not survive a change. */
    private fun screenshots(): File {
        val dir = File("build/screenshots")
        if (!cleared) {
            dir.deleteRecursively()
            cleared = true
        }
        dir.mkdirs()
        return dir
    }

    private companion object {
        const val PROFILE = "412x915 dp, xhdpi (2.0), portrait, Robolectric native graphics"
        var cleared = false
    }

    /** Seals nothing: the renderer only needs a working envelope. */
    private fun plainEnvelope() = object : SecureStore.Envelope {
        override fun seal(plain: String): String = "test:$plain"
        override fun open(sealed: String): String = sealed.removePrefix("test:")
    }

    /** Rendered size and profile travel with each image so the gallery is exact. */
    private fun render(name: String, content: @Composable () -> Unit) {
        compose.setContent(content)
        compose.waitForIdle()
        val view = compose.activity.findViewById<android.view.ViewGroup>(android.R.id.content)
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val dir = screenshots()
        val file = dir.resolve("$name.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        File(dir, "manifest.jsonl").appendText(
            """{"name":"$name","width":${bitmap.width},"height":${bitmap.height},"""
                + """"version":"${BuildConfig.VERSION_NAME}","profile":"$PROFILE"}"""
                + "\n"
        )
        println("screenshot ${file.absolutePath} ${bitmap.width}x${bitmap.height}")
    }
}
