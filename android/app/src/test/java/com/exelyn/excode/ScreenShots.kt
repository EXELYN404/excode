package com.exelyn.excode

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.compose.runtime.CompositionLocalProvider
import com.exelyn.excode.core.AgentConfigStore
import com.exelyn.excode.core.CoreBridge
import com.exelyn.excode.core.SecureStore
import com.exelyn.excode.platform.AndroidEnv
import com.exelyn.excode.ui.env.LocalEnv
import com.exelyn.excode.ui.app.ExcodeState
import com.exelyn.excode.ui.app.Pane
import com.exelyn.excode.ui.app.SheetId
import com.exelyn.excode.ui.onboarding.ConnectScreen
import com.exelyn.excode.ui.onboarding.WelcomeScreen
import com.exelyn.excode.ui.settings.SettingsPage
import com.exelyn.excode.ui.workspace.WorkspaceScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders every surface of the app to a PNG. One test per surface, so a missing
 * screen fails the build instead of quietly disappearing from review.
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

    private val env by lazy { AndroidEnv(compose.activity, core, agents, BuildConfig.VERSION_NAME) }

    /* ── first run ─────────────────────────────────────────────────────────── */

    @Test
    fun welcome() = render("welcome") {
        CompositionLocalProvider(LocalEnv provides env) { WelcomeScreen(
            folder = "~/excode",
            version = BuildConfig.VERSION_NAME,
            onGitHub = {},
            onContinue = {},
            onNewProject = {},
            onConnectAgent = {},
            onSkip = {},
        ) }
    }

    @Test
    fun connectTemplate() = render("connect-template") {
        CompositionLocalProvider(LocalEnv provides env) {
            ConnectScreen(state = ExcodeState(env.prefs), onBack = {}, onDone = {})
        }
    }

    @Test
    fun connectProvider() = render("connect-provider") {
        val state = ExcodeState(env.prefs)
        state.step = 2
        CompositionLocalProvider(LocalEnv provides env) {
            ConnectScreen(state = state, onBack = {}, onDone = {})
        }
    }

    /* ── workspace panes ───────────────────────────────────────────────────── */

    @Test
    fun workspaceHome() = workspace("workspace-home")

    @Test
    fun homeAttachments() = workspace("home-attachments") {
        attach("src/main.lyn")
        attach("core/pty.lyn")
    }

    @Test
    fun homeThread() = workspace("home-thread") {
        mode = "agent"
        messages += com.exelyn.excode.ui.app.Message(
            com.exelyn.excode.ui.app.Message.Role.User,
            "Wire the pty bridge into the Lyn core and size it from the terminal.",
        )
        messages += com.exelyn.excode.ui.app.Message(
            com.exelyn.excode.ui.app.Message.Role.Agent,
            "Opened `core/pty.lyn`. The bridge reads the master fd in 4 KiB chunks and emits each " +
                "read back to the pane, so resizing the window only sets the winsize ioctl.\n\n" +
                "```lyn core/pty.lyn\n" +
                "fn resize(master: Ptr, rows: u16, cols: u16) !Io {\n" +
                "    let size = Winsize(rows: rows, cols: cols)\n" +
                "    io::ioctl(master, TIOCSWINSZ, &size)\n" +
                "}\n" +
                "```",
        )
    }

    @Test
    fun homeAsk() = workspace("home-ask") {
        mode = "ask"
        messages += com.exelyn.excode.ui.app.Message(
            com.exelyn.excode.ui.app.Message.Role.User,
            "Which files define the Lyn snippet index?",
        )
    }

    @Test
    fun workspaceExplorer() = workspace("workspace-explorer") { pane = Pane.Explorer }

    @Test
    fun workspaceEditor() = workspace("workspace-editor") { pane = Pane.Editor }

    @Test
    fun editorCompletions() = workspace("workspace-editor-completions") {
        pane = Pane.Editor
        completions = true
    }

    @Test
    fun workspaceShell() = workspace("workspace-shell") { pane = Pane.Shell }

    @Test
    fun workspaceAgent() = workspace("workspace-agent") { pane = Pane.Agent }

    /* ── sheets ───────────────────────────────────────────────────────────── */

    @Test
    fun agentSheet() = workspace("sheet-agent") { agentSheet = true }

    @Test
    fun agentProviders() = workspace("sheet-agent-providers") { agentSheet = true; agentTab = 1 }

    @Test
    fun runSheet() = workspace("sheet-run") { runSheet = true }

    @Test
    fun modelSheet() = workspace("sheet-model") { sheet = SheetId.Model }

    @Test
    fun folderSheet() = workspace("sheet-folder") { sheet = SheetId.Folder }

    @Test
    fun githubSheet() = workspace("sheet-github") { sheet = SheetId.Github }

    @Test
    fun repoSheet() = workspace("sheet-repo") { sheet = SheetId.Repo }

    @Test
    fun repoBranchSheet() = workspace("sheet-repo-branch") {
        repoBranchFor = "excode"
        sheet = SheetId.Repo
    }

    @Test
    fun agentSetupClaude() = workspace("sheet-agent-setup") {
        setupTarget = "claude-acp"
        sheet = SheetId.AgentSetup
    }

    @Test
    fun agentSetupProvider() = workspace("sheet-agent-setup-provider") {
        setupTarget = "openrouter"
        sheet = SheetId.AgentSetup
    }

    @Test
    fun agentSetupLocal() = workspace("sheet-agent-setup-local") {
        setupTarget = "ollama"
        sheet = SheetId.AgentSetup
    }

    @Test
    fun newFileSheet() = workspace("sheet-new-file") { sheet = SheetId.NewFile }

    /* ── overlays ─────────────────────────────────────────────────────────── */

    @Test
    fun sessionDrawer() = workspace("drawer-sessions") { drawer = true }

    /* ── settings ─────────────────────────────────────────────────────────── */

    @Test
    fun settingsIndex() = settings("settings", null)

    @Test
    fun settingsDisplay() = settings("settings-display", SettingsPage.Display)

    @Test
    fun settingsEditor() = settings("settings-editor", SettingsPage.Editor)

    @Test
    fun settingsShell() = settings("settings-shell", SettingsPage.Shell)

    @Test
    fun settingsAgent() = settings("settings-agent", SettingsPage.Agent)

    @Test
    fun settingsToolchain() = settings("settings-toolchain", SettingsPage.Toolchain)

    @Test
    fun settingsAbout() = settings("settings-about", SettingsPage.About)

    /* ── harness ──────────────────────────────────────────────────────────── */

    private fun workspace(name: String, configure: ExcodeState.() -> Unit = {}) = render(name) {
        val state = ExcodeState(env.prefs)
        state.configure()
        CompositionLocalProvider(LocalEnv provides env) {
            WorkspaceScreen(state = state)
        }
    }

    private fun settings(name: String, page: SettingsPage?) = workspace(name) {
        settingsTarget = page
        settings = true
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
