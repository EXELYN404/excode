package com.exelyn.excode.ui.agent

/**
 * How an agent proves who the user is. The answer is derived, never asked: a
 * vendor CLI signs in through its own browser flow, a hosted endpoint takes a
 * key, and a server on this device takes nothing. The setup sheet renders only
 * the steps the detected method needs.
 */
enum class AgentAuth(val label: String, val detail: String) {
    None("No credential", "This endpoint runs without a key."),
    Login("Sign-in required", "The vendor CLI opens its own sign-in page."),
    ApiKey("API key required", "Paste the key issued by the vendor."),
    LoginOrKey("Sign-in or API key", "Sign in with the CLI, or paste a key."),
}

data class AgentSetupSpec(
    val auth: AgentAuth,
    val models: List<String>,
    val loginUrl: String? = null,
    val loginCommand: String? = null,
    val keyLabel: String = "API key",
    val keyHint: String = "stored in the local keystore",
    val docsUrl: String? = null,
)

/** The vendor's own sign-in page, opened in a browser tab by the sign-in step. */
private val LOGIN_URLS = mapOf(
    "amp-acp" to "https://ampcode.com/login",
    "auggie" to "https://app.augmentcode.com/login",
    "claude-acp" to "https://claude.ai/login",
    "cline" to "https://app.cline.bot/",
    "codebuddy-code" to "https://www.codebuddy.cn/login",
    "codex-acp" to "https://auth.openai.com/log-in",
    "devin" to "https://app.devin.ai/login",
    "factory-droid" to "https://app.factory.ai/login",
    "gemini" to "https://accounts.google.com/signin",
    "github-copilot-cli" to "https://github.com/login/device",
    "gitlab-duo" to "https://gitlab.com/users/sign_in",
    "glm-acp-agent" to "https://open.bigmodel.cn/login",
    "grok-build" to "https://accounts.x.ai/",
    "kimi" to "https://www.kimi.com/login",
    "kimi-code" to "https://www.kimi.com/login",
    "kiro" to "https://app.kiro.dev/",
    "minimax-code" to "https://platform.minimaxi.com/login",
    "mistral-vibe" to "https://console.mistral.ai/",
    "muse-code" to "https://dev.meta.ai/",
    "opencode" to "https://opencode.ai/auth",
    "opencode-v2" to "https://opencode.ai/auth",
    "poolside" to "https://platform.poolside.ai/",
    "qoder" to "https://qoder.com/login",
    "qwen-code" to "https://bailian.console.aliyun.com/",
    "cursor" to "https://cursor.com/login",
    "deepagents" to "https://smith.langchain.com/",
)

/** CLI agents that also accept a vendor token instead of an interactive sign-in. */
private val KEY_CAPABLE = mapOf(
    "amp-acp" to "AMP_API_KEY",
    "auggie" to "AUGMENT_API_TOKEN",
    "claude-acp" to "ANTHROPIC_API_KEY",
    "codex-acp" to "OPENAI_API_KEY",
    "gemini" to "GEMINI_API_KEY",
    "github-copilot-cli" to "GH_TOKEN",
    "gitlab-duo" to "GITLAB_TOKEN",
    "glm-acp-agent" to "ZAI_API_KEY",
    "kimi" to "MOONSHOT_API_KEY",
    "kimi-code" to "MOONSHOT_API_KEY",
    "minimax-code" to "MINIMAX_API_KEY",
    "qwen-code" to "DASHSCOPE_API_KEY",
    "mistral-vibe" to "MISTRAL_API_KEY",
    "grok-build" to "XAI_API_KEY",
    "kiro" to "KIRO_API_KEY",
    "factory-droid" to "FACTORY_API_KEY",
    "codebuddy-code" to "CODEBUDDY_API_KEY",
    "qoder" to "QODER_API_KEY",
    "opencode" to "OPENCODE_API_KEY",
    "opencode-v2" to "OPENCODE_API_KEY",
    "pi-acp" to "PI_API_KEY",
)

/** Vendor hosts used to build a sign-in URL when no page is pinned above. */
internal val BRAND_HOSTS = mapOf(
    "autohand" to "autohand.ai",
    "bob" to "bob.ibm.com",
    "cortex-code" to "snowflake.com",
    "corust-agent" to "corust.ai",
    "crow-cli" to "crow-ai.dev",
    "dimcode" to "dimagent.cn",
    "dirac" to "dirac.run",
    "fast-agent" to "fast-agent.ai",
    "goose" to "block.xyz",
    "harn" to "harnlang.com",
    "junie" to "junie.jetbrains.com",
    "kilo" to "kilo.ai",
    "kimchi" to "kimchi.dev",
    "minion-code" to "minioncode.com",
    "nova" to "compassap.ai",
    "pi-acp" to "pi.dev",
    "sigit" to "sigit.dev",
    "stakpak" to "stakpak.dev",
    "vtcode" to "vtcode.dev",
)

private val MODELS = mapOf(
    "claude-acp" to listOf("claude-sonnet-4.6", "claude-opus-4.5", "claude-haiku-4.5"),
    "codex-acp" to listOf("gpt-5.1-codex", "gpt-5.1", "gpt-5-mini"),
    "gemini" to listOf("gemini-3-pro", "gemini-2.5-pro", "gemini-2.5-flash"),
    "github-copilot-cli" to listOf("gpt-5.1", "claude-sonnet-4.6", "gemini-2.5-pro"),
    "cursor" to listOf("composer-1", "claude-sonnet-4.6", "gpt-5.1"),
    "amp-acp" to listOf("smart", "rush", "claude-sonnet-4.6"),
    "cline" to listOf("claude-sonnet-4.6", "gpt-5.1", "gemini-2.5-pro"),
    "qwen-code" to listOf("qwen3-coder-plus", "qwen3-coder-turbo", "qwen3-max"),
    "kimi-code" to listOf("kimi-k2.5", "kimi-k2-turbo"),
    "kimi" to listOf("kimi-k2.5", "kimi-k2-turbo"),
    "grok-build" to listOf("grok-4.1", "grok-4-fast"),
    "glm-acp-agent" to listOf("glm-4.6", "glm-4.5-air"),
    "minimax-code" to listOf("minimax-m2.1", "minimax-m2"),
    "mistral-vibe" to listOf("devstral-medium", "devstral-small"),
    "deepagents" to listOf("agent default"),
    "opencode" to listOf("opencode-default", "claude-sonnet-4.6", "gpt-5.1"),
    "opencode-v2" to listOf("opencode-default", "claude-sonnet-4.6", "gpt-5.1"),
)

private val PROVIDER_MODELS = mapOf(
    "nvidia" to listOf("meta/llama-3.3-70b-instruct", "nvidia/llama-3.1-nemotron-70b-instruct", "qwen/qwen2.5-coder-32b-instruct"),
    "openrouter" to listOf("anthropic/claude-sonnet-4.6", "openai/gpt-5.1", "google/gemini-3-pro", "qwen/qwen3-coder", "deepseek/deepseek-chat"),
    "groq" to listOf("llama-3.3-70b-versatile", "qwen-2.5-coder-32b", "deepseek-r1-distill-llama-70b"),
    "openai" to listOf("gpt-5.1", "gpt-5.1-mini", "gpt-4o", "o4-mini"),
    "deepseek" to listOf("deepseek-chat", "deepseek-reasoner"),
    "mistral" to listOf("devstral-medium", "codestral-latest", "mistral-large-latest"),
    "ollama" to listOf("qwen2.5-coder:7b", "qwen3:8b", "llama3.3:8b", "deepseek-r1:7b"),
    "lmstudio" to listOf("lms-local-default"),
    "vllm" to listOf("vllm-local-default"),
)

/** Local endpoints authenticate nobody, and are detected from the base URL. */
fun setupForProvider(preset: AgentTransportPreset): AgentSetupSpec {
    val base = preset.defaults["base"] ?: preset.defaults["endpoint"] ?: ""
    val local = base.contains("127.0.0.1") || base.contains("localhost") || base.startsWith("http+unix")
    val auth = when {
        local -> AgentAuth.None
        preset.transport == AgentTransport.Socket -> AgentAuth.None
        else -> AgentAuth.ApiKey
    }
    val models = PROVIDER_MODELS[preset.id] ?: listOfNotNull(preset.defaults["model"])
    return AgentSetupSpec(
        auth = auth,
        models = models,
        keyLabel = "API key",
        keyHint = if (auth == AgentAuth.ApiKey) "issued by the vendor" else "not required",
        docsUrl = "https://${preset.meta.substringAfter("· ").substringBefore(" ").ifBlank { "excode.dev" }}",
    )
}

fun setupFor(agent: AcpAgent): AgentSetupSpec {
    val env = KEY_CAPABLE[agent.id]
    val auth = if (env != null) AgentAuth.LoginOrKey else AgentAuth.Login
    return AgentSetupSpec(
        auth = auth,
        models = MODELS[agent.id] ?: listOf("agent default"),
        loginUrl = LOGIN_URLS[agent.id] ?: "https://${BRAND_HOSTS[agent.id] ?: "excode.dev"}/login",
        loginCommand = "excode agent login ${agent.id}",
        keyLabel = env ?: "API key",
        keyHint = if (env != null) "or sign in with the CLI" else "not accepted by this agent",
        docsUrl = "https://${agent.id}.excode.dev",
    )
}

/** The bundled engine runs on-device weights, so it needs no account at all. */
val bundledSetup = AgentSetupSpec(
    auth = AgentAuth.None,
    models = listOf("excode-lyn-3b", "excode-lyn-1.5b", "on-device weights"),
    keyHint = "runs on this device",
)
