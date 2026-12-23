package com.exelyn.excode.platform

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.Composable
import java.io.File
import java.util.Calendar
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.exelyn.excode.R
import com.exelyn.excode.core.AgentConfigStore
import com.exelyn.excode.core.CoreBridge
import com.exelyn.excode.core.TerminalSession
import com.exelyn.excode.core.WorkspaceGuard
import com.exelyn.excode.ui.env.AgentInstances
import com.exelyn.excode.ui.env.ExcodeEnv
import com.exelyn.excode.ui.env.ExcodeImages
import com.exelyn.excode.ui.env.Prefs
import com.exelyn.excode.ui.env.Pty
import com.exelyn.excode.ui.env.SupportInfo
import com.exelyn.excode.ui.env.TypeRamp
import com.exelyn.excode.ui.theme.ExcodeType

/** The device faces that ship with the app, one file per weight. */
object Geist {
    val sans = FontFamily(
        Font(R.font.geist_sans_400, FontWeight.Normal),
        Font(R.font.geist_sans_500, FontWeight.Medium),
        Font(R.font.geist_sans_600, FontWeight.SemiBold),
        Font(R.font.geist_sans_700, FontWeight.Bold),
    )
    val mono = FontFamily(
        Font(R.font.geist_mono_400, FontWeight.Normal),
        Font(R.font.geist_mono_500, FontWeight.Medium),
        Font(R.font.geist_mono_600, FontWeight.SemiBold),
    )
}

class SharedPrefs(private val prefs: SharedPreferences) : Prefs {
    override fun string(key: String, fallback: String): String = prefs.getString(key, fallback) ?: fallback
    override fun bool(key: String, fallback: Boolean): Boolean = prefs.getBoolean(key, fallback)
    override fun number(key: String, fallback: Int): Int = prefs.getInt(key, fallback)
    override fun setString(key: String, value: String) { prefs.edit().putString(key, value).apply() }
    override fun setBool(key: String, value: Boolean) { prefs.edit().putBoolean(key, value).apply() }
    override fun setNumber(key: String, value: Int) { prefs.edit().putInt(key, value).apply() }
    override fun erase(key: String) { prefs.edit().remove(key).apply() }
    override fun has(key: String): Boolean = prefs.contains(key)
}

class DeviceImages : ExcodeImages {
    @Composable
    override fun painter(name: String): Painter? {
        val id = marks[name] ?: acpMarks[name] ?: return null
        return painterResource(id)
    }

    private companion object {
        val marks = mapOf(
            "excode_app_icon" to R.drawable.excode_app_icon,
            "exelyn" to R.drawable.excode_app_icon,
            "excode_wordmark" to R.drawable.excode_wordmark,
            "brand_anthropic" to R.drawable.brand_anthropic,
            "brand_claude" to R.drawable.brand_claude,
            "brand_cohere" to R.drawable.brand_cohere,
            "brand_deepseek" to R.drawable.brand_deepseek,
            "brand_gemini" to R.drawable.brand_gemini,
            "brand_groq" to R.drawable.brand_groq,
            "brand_lmstudio" to R.drawable.brand_lmstudio,
            "brand_mistral" to R.drawable.brand_mistral,
            "brand_nvidia" to R.drawable.brand_nvidia,
            "brand_ollama" to R.drawable.brand_ollama,
            "brand_openai" to R.drawable.brand_openai,
            "brand_opencode" to R.drawable.brand_opencode,
            "brand_openrouter" to R.drawable.brand_openrouter,
            "brand_vllm" to R.drawable.brand_vllm,
            "brand_xai" to R.drawable.brand_xai,
            "brand_anthropic_dark" to R.drawable.brand_anthropic_dark,
            "brand_openai_dark" to R.drawable.brand_openai_dark,
            "brand_groq_dark" to R.drawable.brand_groq_dark,
            "brand_xai_dark" to R.drawable.brand_xai_dark,
            "brand_ollama_dark" to R.drawable.brand_ollama_dark,
            "brand_lmstudio_dark" to R.drawable.brand_lmstudio_dark,
            "brand_opencode_dark" to R.drawable.brand_opencode_dark,
            "brand_anthropic_tint" to R.drawable.brand_anthropic_tint,
            "brand_openai_tint" to R.drawable.brand_openai_tint,
            "brand_groq_tint" to R.drawable.brand_groq_tint,
            "brand_xai_tint" to R.drawable.brand_xai_tint,
            "brand_ollama_tint" to R.drawable.brand_ollama_tint,
            "brand_lmstudio_tint" to R.drawable.brand_lmstudio_tint,
            "brand_opencode_tint" to R.drawable.brand_opencode_tint,
            "brand_openrouter_tint" to R.drawable.brand_openrouter_tint,
            "type_css" to R.drawable.type_css,
            "type_file" to R.drawable.type_file,
            "type_folder" to R.drawable.type_folder,
            "type_folder_open" to R.drawable.type_folder_open,
            "type_git" to R.drawable.type_git,
            "type_html" to R.drawable.type_html,
            "type_javascript" to R.drawable.type_javascript,
            "type_json" to R.drawable.type_json,
            "type_lyn" to R.drawable.type_lyn,
            "type_markdown" to R.drawable.type_markdown,
            "type_react" to R.drawable.type_react,
            "type_rust" to R.drawable.type_rust,
            "type_svg" to R.drawable.type_svg,
            "type_typescript" to R.drawable.type_typescript,
        )
    }
}

/** The engine store already speaks the shape the interface wants. */
class DeviceAgents(private val store: AgentConfigStore) : AgentInstances {
    override fun instances(): List<AgentInstances.Instance> = store.instances().map {
        AgentInstances.Instance(it.id, it.preset, it.transport, it.fields, it.hasSecret)
    }

    override fun save(id: String, preset: String, transport: String, fields: Map<String, String>): String? =
        store.save(id, preset, transport, fields)
}

class DeviceShell(
    private val core: CoreBridge,
    private val main: Handler,
    onData: (String) -> Unit,
    onExit: (Int) -> Unit,
) : Pty {
    private val session = TerminalSession(
        core = core,
        onData = { chunk -> main.post { onData(chunk) } },
        onExit = { code -> main.post { onExit(code) } },
    )

    override fun start(rows: Int, cols: Int): Boolean = session.start(rows, cols)
    override fun write(text: String) = session.write(text)
    override fun resize(rows: Int, cols: Int) = session.resize(rows, cols)
    override fun stop() = session.stop()
}

class AndroidEnv(
    context: Context,
    private val core: CoreBridge,
    store: AgentConfigStore,
    override val version: String,
) : ExcodeEnv {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())

    override val root: String get() = core.root.absolutePath
    override val prefs: Prefs = SharedPrefs(app.getSharedPreferences("excode.shell", Context.MODE_PRIVATE))
    override val settings: Prefs = SharedPrefs(app.getSharedPreferences("excode-settings", Context.MODE_PRIVATE))
    override val agents: AgentInstances = DeviceAgents(store)
    override val images: ExcodeImages = DeviceImages()

    init {
        ExcodeType.install(TypeRamp(Geist.sans, Geist.mono))
    }

    override fun support(): SupportInfo? {
        val info = core.support() ?: return null
        val url = info.optString("url")
        if (url.isEmpty()) return null
        return SupportInfo(
            vendor = info.optString("vendor", "Exelyn Research"),
            label = info.optString("label", "Support Exelyn Research"),
            url = url,
            blurb = info.optString("blurb", ""),
        )
    }

    override fun agentCredential(id: String): Boolean {
        val home = File(File(File(root), ".excode"), "agents")
        return File(File(home, id), "auth.json").let { it.isFile && it.length() > 0 }
    }

    override fun openUrl(url: String) {
        val uri = Uri.parse(url)
        val tab = CustomTabsIntent.Builder()
            .setShowTitle(true)
            .setUrlBarHidingEnabled(true)
            .build()
        try {
            tab.launchUrl(app, uri)
        } catch (_: ActivityNotFoundException) {
            val fallback = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { app.startActivity(fallback) }
        }
    }

    override fun newShell(onData: (String) -> Unit, onExit: (Int) -> Unit): Pty =
        DeviceShell(core, main, onData, onExit)

    override fun validatePatchTarget(path: String): Boolean =
        runCatching { WorkspaceGuard.validatePatchTarget(core.root, path) }.isSuccess

    override fun hour(): Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    override fun dayOfYear(): Int = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR)

    override fun language(): String = java.util.Locale.getDefault().language
}
