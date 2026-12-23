package com.exelyn.excode.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import com.exelyn.excode.preview.resources.Res
import com.exelyn.excode.preview.resources.*
import com.exelyn.excode.ui.env.AgentInstances
import com.exelyn.excode.ui.env.ExcodeEnv
import com.exelyn.excode.ui.env.ExcodeImages
import com.exelyn.excode.ui.env.Prefs
import com.exelyn.excode.ui.env.Pty
import com.exelyn.excode.ui.env.SupportInfo
import org.jetbrains.compose.resources.painterResource
import kotlinx.browser.window
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.w3c.dom.Storage

class BrowserPrefs(private val store: Storage, private val scope: String) : Prefs {
    private fun key(name: String) = "$scope.$name"

    override fun string(name: String, fallback: String): String = store.getItem(key(name)) ?: fallback
    override fun bool(name: String, fallback: Boolean): Boolean = store.getItem(key(name))?.toBoolean() ?: fallback
    override fun number(name: String, fallback: Int): Int = store.getItem(key(name))?.toIntOrNull() ?: fallback
    override fun setString(name: String, value: String) = store.setItem(key(name), value)
    override fun setBool(name: String, value: Boolean) = store.setItem(key(name), value.toString())
    override fun setNumber(name: String, value: Int) = store.setItem(key(name), value.toString())
    override fun erase(name: String) = store.removeItem(key(name))
    override fun has(name: String): Boolean = store.getItem(key(name)) != null
}

class WebImages : ExcodeImages {
    @Composable
    override fun painter(name: String): Painter? = when (name) {
        "excode_app_icon" -> painterResource(Res.drawable.excode_app_icon)
        "exelyn" -> painterResource(Res.drawable.excode_app_icon)
        "excode_wordmark" -> painterResource(Res.drawable.excode_wordmark)
        "brand_anthropic" -> painterResource(Res.drawable.brand_anthropic)
        "brand_claude" -> painterResource(Res.drawable.brand_claude)
        "brand_cohere" -> painterResource(Res.drawable.brand_cohere)
        "brand_deepseek" -> painterResource(Res.drawable.brand_deepseek)
        "brand_gemini" -> painterResource(Res.drawable.brand_gemini)
        "brand_groq" -> painterResource(Res.drawable.brand_groq)
        "brand_lmstudio" -> painterResource(Res.drawable.brand_lmstudio)
        "brand_mistral" -> painterResource(Res.drawable.brand_mistral)
        "brand_nvidia" -> painterResource(Res.drawable.brand_nvidia)
        "brand_ollama" -> painterResource(Res.drawable.brand_ollama)
        "brand_openai" -> painterResource(Res.drawable.brand_openai)
        "brand_opencode" -> painterResource(Res.drawable.brand_opencode)
        "brand_openrouter" -> painterResource(Res.drawable.brand_openrouter)
        "brand_vllm" -> painterResource(Res.drawable.brand_vllm)
        "brand_anthropic_dark" -> painterResource(Res.drawable.brand_anthropic_dark)
        "brand_openai_dark" -> painterResource(Res.drawable.brand_openai_dark)
        "brand_groq_dark" -> painterResource(Res.drawable.brand_groq_dark)
        "brand_xai_dark" -> painterResource(Res.drawable.brand_xai_dark)
        "brand_ollama_dark" -> painterResource(Res.drawable.brand_ollama_dark)
        "brand_lmstudio_dark" -> painterResource(Res.drawable.brand_lmstudio_dark)
        "brand_opencode_dark" -> painterResource(Res.drawable.brand_opencode_dark)
        "brand_anthropic_tint" -> painterResource(Res.drawable.brand_anthropic_tint)
        "brand_openai_tint" -> painterResource(Res.drawable.brand_openai_tint)
        "brand_groq_tint" -> painterResource(Res.drawable.brand_groq_tint)
        "brand_xai_tint" -> painterResource(Res.drawable.brand_xai_tint)
        "brand_ollama_tint" -> painterResource(Res.drawable.brand_ollama_tint)
        "brand_lmstudio_tint" -> painterResource(Res.drawable.brand_lmstudio_tint)
        "brand_opencode_tint" -> painterResource(Res.drawable.brand_opencode_tint)
        "brand_openrouter_tint" -> painterResource(Res.drawable.brand_openrouter_tint)
        "brand_xai" -> painterResource(Res.drawable.brand_xai)
        "type_css" -> painterResource(Res.drawable.type_css)
        "type_file" -> painterResource(Res.drawable.type_file)
        "type_folder" -> painterResource(Res.drawable.type_folder)
        "type_folder_open" -> painterResource(Res.drawable.type_folder_open)
        "type_git" -> painterResource(Res.drawable.type_git)
        "type_html" -> painterResource(Res.drawable.type_html)
        "type_javascript" -> painterResource(Res.drawable.type_javascript)
        "type_json" -> painterResource(Res.drawable.type_json)
        "type_lyn" -> painterResource(Res.drawable.type_lyn)
        "type_markdown" -> painterResource(Res.drawable.type_markdown)
        "type_react" -> painterResource(Res.drawable.type_react)
        "type_rust" -> painterResource(Res.drawable.type_rust)
        "type_svg" -> painterResource(Res.drawable.type_svg)
        "type_typescript" -> painterResource(Res.drawable.type_typescript)
        else -> acpMarkPainter(name)
    }
}

/** Agent instances the preview starts with, so the panes have something to show. */
class PreviewAgents : AgentInstances {
    private val stored = mutableListOf<AgentInstances.Instance>()

    override fun instances(): List<AgentInstances.Instance> = stored.toList()

    override fun save(id: String, preset: String, transport: String, fields: Map<String, String>): String? {
        if (id.isEmpty()) return "bad_id"
        stored.removeAll { it.id == id }
        stored += AgentInstances.Instance(id, preset, transport, fields - "secret", fields.containsKey("secret"))
        return null
    }
}

class WebEnv : ExcodeEnv {
    override val root: String = "~/excode"
    override val version: String = "1.3.2"

    val coarsePointer: Boolean = window.matchMedia("(pointer: coarse)").matches

    override val prefs: Prefs = BrowserPrefs(window.localStorage, "excode.shell")
    override val settings: Prefs = BrowserPrefs(window.localStorage, "excode-settings")
    override val agents: AgentInstances = PreviewAgents()
    override val images: ExcodeImages = WebImages()

    override fun support(): SupportInfo = SupportInfo(
        vendor = "Exelyn Research",
        label = "Support Exelyn Research",
        url = "https://sociabuzz.com/exelynresearch/tribe",
        blurb = "The engine, the userspace and the toolchain are built in the open. Support keeps the releases shipping.",
    )

    /** A browser build has no CLI credential file, so a launched tab stands in for the return. */
    private val launched = mutableSetOf<String>()

    override fun agentCredential(id: String): Boolean = launched.contains(id)

    override fun openUrl(url: String) {
        window.open(url, "_blank")
    }

    override fun signIn(id: String, url: String) {
        launched += id
        openUrl(url)
    }

    override fun newShell(onData: (String) -> Unit, onExit: (Int) -> Unit): Pty = PreviewShell(onData, onExit)

    override fun validatePatchTarget(path: String): Boolean =
        path.isNotEmpty() && !path.startsWith("/") && !path.split('/').contains("..")

    override fun hour(): Int = currentHour()

    override fun dayOfYear(): Int =
        Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).dayOfYear

    override fun language(): String = window.navigator.language
}

private fun currentHour(): Int =
    Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).hour
