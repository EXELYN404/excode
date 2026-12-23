package com.exelyn.excode.ui.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.exelyn.excode.ui.env.Prefs

enum class Stage { Splash, Onboarding, Workspace }

enum class Pane(val label: String, val icon: String) {
    Home("Chat", "message"),
    Explorer("Explorer", "files"),
    Editor("Editor", "code"),
    Shell("Exelyn Shell", "terminal"),
    Agent("Agent", "cpu"),
}

enum class Approval(val label: String, val hint: String) {
    Manual("Manual", "Approval: every action waits for you"),
    Normal("Normal", "Approval: reads run on their own, writes and commands wait"),
    Auto("Auto", "Approval: the agent acts without asking");

    fun next(): Approval = entries[(ordinal + 1) % entries.size]
}

data class Message(val role: Role, val text: String) {
    enum class Role { User, Agent, System }
}

data class AgentRef(val name: String, val detail: String) {
    val ready: Boolean get() = name != "No agent connected"

    val mark: String? get() = if (name == "Exelyn Agent") "exelyn" else null
}

/** Every overlay the interface can raise, in one place. */
enum class SheetId { Github, Repo, Model, Folder, AgentSetup, NewFile }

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
    val docs: String? = null,
)

/** Runtime state of the shell; everything the validated UI shows is driven from here. */
class ExcodeState(val prefs: Prefs) {

    var stage by mutableStateOf(if (prefs.bool("onboarded", false)) Stage.Workspace else Stage.Splash)
        private set

    var screen by mutableStateOf("welcome")
    var step by mutableStateOf(1)
    var template by mutableStateOf(templates.first().id)
    var provider by mutableStateOf<String?>(null)

    var pane by mutableStateOf(Pane.Home)
    var agent by mutableStateOf(
        AgentRef(
            prefs.string("agent", "Exelyn Agent"),
            prefs.string("agentDetail", "Bundled engine · no setup"),
        ),
    )
    var model by mutableStateOf(prefs.string("model", "qwen2.5-1.5b"))
    var mode by mutableStateOf(prefs.string("mode", "agent").lowercase())
    var toast by mutableStateOf<String?>(null)
    var approval by mutableStateOf(
        Approval.entries.firstOrNull { it.name.equals(prefs.string("approval", "Normal"), true) } ?: Approval.Normal,
    )

    fun cycleMode() {
        mode = if (mode == "ask") "agent" else "ask"
        prefs.setString("mode", mode)
        toast = if (mode == "ask") "Ask mode \u2014 answers only, no tools run" else "Agent mode \u2014 reads, runs commands and edits files"
    }

    fun cycleApproval() {
        approval = approval.next()
        prefs.setString("approval", approval.name)
    }

    var folder by mutableStateOf("~/excode")
    var repo by mutableStateOf<String?>(null)
    var repoBranchFor by mutableStateOf<String?>(null)
    var branch by mutableStateOf("main")
    var changed by mutableStateOf(3)
    var language by mutableStateOf("Lyn")
    var cursor by mutableStateOf("Ln 1, Col 1")

    val messages = mutableStateListOf<Message>()

    var agentSheet by mutableStateOf(false)
    var agentTab by mutableStateOf(0)
    var runSheet by mutableStateOf(false)
    var settings by mutableStateOf(false)
    var sheet by mutableStateOf<SheetId?>(null)
    var setupTarget by mutableStateOf<String?>(null)
    var drawer by mutableStateOf(false)
    var island by mutableStateOf(0)
    var shellPid by mutableStateOf(412)
    var shellBusy by mutableStateOf(false)

    val shellStatus: String get() = if (shellBusy) "ash \u00B7 running" else "ash \u00B7 idle"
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
        if (stage == Stage.Splash) stage = if (prefs.bool("onboarded", false)) Stage.Workspace else Stage.Onboarding
    }

    fun finishOnboarding() {
        prefs.setBool("onboarded", true)
        stage = Stage.Workspace
        pane = Pane.Home
    }

    fun resetOnboarding() {
        prefs.erase("onboarded")
        stage = Stage.Onboarding
        screen = "welcome"
        step = 1
    }

    fun selectAgent(name: String, detail: String) {
        agent = AgentRef(name, detail)
        prefs.setString("agent", name)
        prefs.setString("agentDetail", detail)
    }

    fun selectModel(name: String) {
        model = name
        prefs.setString("model", name)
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

    /** Provider the bundled engine is pointed at, and whether its key is stored. */
    var engineProvider by mutableStateOf(prefs.string("engine.provider", "exelyn"))
    var engineHasKey by mutableStateOf(prefs.bool("engine.key", false))

    fun chooseEngineProvider(id: String) {
        engineProvider = id
        prefs.setString("engine.provider", id)
    }

    fun saveEngineKey() {
        engineHasKey = true
        prefs.setBool("engine.key", true)
    }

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
            Provider("anthropic", "Anthropic", "API Key", "sk-ant-...",
                listOf("claude-sonnet-4-6", "claude-opus-4-8", "claude-haiku-4-5"),
                docs = "https://console.anthropic.com/settings/keys"),
            Provider("openai", "OpenAI", "API Key", "sk-...",
                listOf("gpt-4o", "gpt-4o-mini", "o3-mini"),
                docs = "https://platform.openai.com/api-keys"),
            Provider("nvidia", "NVIDIA", "API Key", "nvapi-...",
                listOf("meta/llama-3.3-70b-instruct", "nvidia/llama-3.1-nemotron-70b-instruct"),
                docs = "https://build.nvidia.com/settings/api-keys"),
            Provider("gemini", "Gemini", "API Key", "AIza...",
                listOf("gemini-2.5-pro", "gemini-2.5-flash"),
                docs = "https://aistudio.google.com/app/apikey"),
            Provider("openrouter", "OpenRouter", "API Key", "sk-or-...", emptyList(),
                docs = "https://openrouter.ai/keys"),
            Provider("mistral", "Mistral", "API Key", "...",
                listOf("mistral-large-latest", "mistral-small-latest"),
                docs = "https://console.mistral.ai/api-keys/"),
            Provider("deepseek", "DeepSeek", "API Key", "sk-...",
                listOf("deepseek-chat", "deepseek-reasoner"),
                docs = "https://platform.deepseek.com/api_keys"),
            Provider("groq", "Groq", "API Key", "gsk_...",
                listOf("llama-3.3-70b-versatile", "moonshotai/kimi-k2"),
                docs = "https://console.groq.com/keys"),
            Provider("cohere", "Cohere", "API Key", "...",
                listOf("command-r-plus", "command-r"),
                docs = "https://dashboard.cohere.com/api-keys"),
            Provider("xai", "xAI", "API Key", "xai-...",
                listOf("grok-3", "grok-3-mini"),
                docs = "https://console.x.ai/"),
            Provider("ollama", "Ollama", "Base URL", "http://localhost:11434", emptyList(), local = true),
            Provider("lmstudio", "LM Studio", "Base URL", "http://localhost:1234", emptyList(), local = true),
            Provider("vllm", "vLLM", "Base URL", "http://localhost:8000", emptyList(), local = true),
        )

        /** The bundled engine, which comes before any agent the user adds. */
        val bundledAgent = AgentRef("Exelyn Agent", "Bundled engine · no setup")
    }
}
