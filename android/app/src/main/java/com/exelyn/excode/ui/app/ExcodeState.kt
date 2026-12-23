package com.exelyn.excode.ui.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class Stage { Splash, Onboarding, Workspace }

enum class Pane(val label: String, val icon: String) {
    Home("Chat", "message"),
    Explorer("Explorer", "files"),
    Editor("Editor", "code"),
    Shell("Exelyn Shell", "terminal"),
    Agent("Agent", "cpu"),
}

enum class Approval(val label: String) {
    Normal("Normal"),
    Auto("Auto"),
    Plan("Plan"),
}

data class Message(val role: Role, val text: String) {
    enum class Role { User, Agent, System }
}

data class AgentRef(val name: String, val detail: String)

/** Every overlay the interface can raise, in one place. */
enum class SheetId { Github, Repo, Model, Folder, AgentConfig, AgentSetup, NewFile }

data class SessionItem(val title: String, val detail: String, val active: Boolean = false)

data class RepoRef(
    val owner: String,
    val name: String,
    val branch: String,
    val branches: List<String>,
    val lang: String,
    val private: Boolean,
    val tree: List<String>,
)

data class Template(val id: String, val name: String, val desc: String, val command: String)

data class Provider(
    val id: String,
    val label: String,
    val keyLabel: String,
    val placeholder: String,
    val models: List<String>,
    val local: Boolean = false,
)

/** Runtime state of the shell; everything the validated UI shows is driven from here. */
class ExcodeState(context: Context) {
    private val prefs = context.getSharedPreferences("excode.shell", Context.MODE_PRIVATE)

    var stage by mutableStateOf(if (prefs.getBoolean("onboarded", false)) Stage.Workspace else Stage.Splash)
        private set

    var screen by mutableStateOf("welcome")
    var step by mutableStateOf(1)
    var template by mutableStateOf(templates.first().id)
    var provider by mutableStateOf<String?>(null)

    var pane by mutableStateOf(Pane.Home)
    var agent by mutableStateOf(AgentRef(prefs.getString("agent", "Exelyn Agent") ?: "Exelyn Agent", "Bundled engine · no setup"))
    var model by mutableStateOf(prefs.getString("model", "qwen2.5-1.5b") ?: "qwen2.5-1.5b")
    var mode by mutableStateOf("Agent")
    var approval by mutableStateOf(Approval.Normal)

    var folder by mutableStateOf("~/excode")
    var repo by mutableStateOf<String?>(null)
    var repoBranchFor by mutableStateOf<String?>(null)
    var branch by mutableStateOf("main")
    var changed by mutableStateOf(3)
    var language by mutableStateOf("Lyn")
    var cursor by mutableStateOf("Ln 1, Col 1")

    val messages = mutableStateListOf<Message>()

    var agentSheet by mutableStateOf(false)
    var runSheet by mutableStateOf(false)
    var settings by mutableStateOf(false)
    var sheet by mutableStateOf<SheetId?>(null)
    var drawer by mutableStateOf(false)
    var island by mutableStateOf(0)
    var shellPid by mutableStateOf(412)
    var completions by mutableStateOf(false)
    var settingsTarget by mutableStateOf<com.exelyn.excode.ui.settings.SettingsPage?>(null)

    val attachments = mutableStateListOf<String>()

    val sessions = mutableStateListOf(
        SessionItem("Bootstrap the Lyn core", "today · 14 messages", active = true),
        SessionItem("Terminal handshake and pty size", "yesterday · 31 messages"),
        SessionItem("Universal agent adapter", "2 days ago · 9 messages"),
    )

    fun attach(path: String) {
        if (attachments.none { it == path }) attachments += path
    }

    fun detach(path: String) {
        attachments.remove(path)
    }

    fun splashDone() {
        if (stage == Stage.Splash) stage = if (prefs.getBoolean("onboarded", false)) Stage.Workspace else Stage.Onboarding
    }

    fun finishOnboarding() {
        prefs.edit().putBoolean("onboarded", true).apply()
        stage = Stage.Workspace
        pane = Pane.Home
    }

    fun resetOnboarding() {
        prefs.edit().remove("onboarded").apply()
        stage = Stage.Onboarding
        screen = "welcome"
        step = 1
    }

    fun selectAgent(name: String, detail: String) {
        agent = AgentRef(name, detail)
        prefs.edit().putString("agent", name).apply()
    }

    fun selectModel(name: String) {
        model = name
        prefs.edit().putString("model", name).apply()
    }

    fun send(text: String) {
        val body = text.trim()
        if (body.isEmpty()) return
        messages += Message(Message.Role.User, body)
        messages += Message(
            Message.Role.System,
            "No agent session is attached yet. Connect ${agent.name} from the agent picker to run this prompt.",
        )
    }

    /** Models the engine reports on this device, plus what the providers list. */
    val models = listOf("qwen2.5-1.5b", "qwen2.5-3b-instruct", "llama-3.2-1b")

    companion object {
        val repos = listOf(
            RepoRef("EXELYN404", "excode", "main", listOf("main", "feat/live-preview-backend", "feat/github-context"), "Lyn", false,
                listOf("android/", "core/", "docs/", "scripts/", "server/")),
            RepoRef("EXELYN404", "lyndex", "main", listOf("main", "feat/feed-rank"), "Kotlin", true,
                listOf("android/", "sharedUI/", "supabase/", "docs/")),
            RepoRef("EXELYN404", "exelyn-distro", "main", listOf("main", "next"), "Shell", false,
                listOf("busybox/", "etc/", "lyn/", "scripts/", "usr/")),
        )

        val templates = listOf(
            Template("exelyn", "Exelyn Agent", "1-click · built-in engine", "exelyn"),
            Template("opencode", "OpenCode", "1-click · local CLI", "opencode"),
            Template("claude", "Claude Code", "1-click · local CLI", "claude"),
            Template("gemini", "Gemini CLI", "1-click · local CLI", "gemini"),
        )

        val providers = listOf(
            Provider("anthropic", "Anthropic", "API Key", "sk-ant-...", listOf("claude-sonnet-4-6", "claude-opus-4-8", "claude-haiku-4-5")),
            Provider("openai", "OpenAI", "API Key", "sk-...", listOf("gpt-4o", "gpt-4o-mini", "o3-mini")),
            Provider("gemini", "Gemini", "API Key", "AIza...", listOf("gemini-2.5-pro", "gemini-2.5-flash")),
            Provider("openrouter", "OpenRouter", "API Key", "sk-or-...", emptyList()),
            Provider("deepseek", "DeepSeek", "API Key", "sk-...", listOf("deepseek-chat", "deepseek-reasoner")),
            Provider("groq", "Groq", "API Key", "gsk_...", listOf("llama-3.3-70b-versatile")),
            Provider("mistral", "Mistral", "API Key", "...", listOf("mistral-large-latest")),
            Provider("xai", "xAI", "API Key", "xai-...", listOf("grok-3", "grok-3-mini")),
            Provider("nvidia", "NVIDIA", "API Key", "nvapi-...", listOf("meta/llama-3.3-70b-instruct")),
            Provider("cohere", "Cohere", "API Key", "...", listOf("command-r-plus")),
            Provider("ollama", "Ollama", "Base URL", "http://localhost:11434", emptyList(), local = true),
            Provider("lmstudio", "LM Studio", "Base URL", "http://localhost:1234", emptyList(), local = true),
            Provider("vllm", "vLLM", "Base URL", "http://localhost:8000", emptyList(), local = true),
        )

        val agents = listOf(
            AgentRef("Exelyn Agent", "Bundled engine · no setup"),
            AgentRef("Amp", "ACP wrapper for Amp — the frontier coding agent"),
            AgentRef("Google Antigravity", "Google's AI coding agent"),
            AgentRef("Auggie CLI", "Augment Code's software agent"),
            AgentRef("Autohand Code", "Autohand Code CLI with native ACP support"),
        )
    }
}
