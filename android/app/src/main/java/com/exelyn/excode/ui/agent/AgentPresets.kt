package com.exelyn.excode.ui.agent

import androidx.compose.ui.graphics.Color
import com.exelyn.excode.ui.theme.Excode

enum class AgentTransport(val label: String, val accent: Color) {
    Cli("CLI", Excode.cyan),
    Rest("REST", Excode.blue),
    Socket("Socket", Excode.yellow),
}

data class AgentPreset(
    val id: String,
    val name: String,
    val transport: AgentTransport,
    val summary: String,
    val fields: List<Field>,
    val install: String? = null,
) {
    data class Field(val key: String, val label: String, val hint: String)
}

/** One-tap templates. The user fills a single value and saves. */
val presets: List<AgentPreset> = listOf(
    AgentPreset(
        id = "cli",
        name = "Custom CLI Agent",
        transport = AgentTransport.Cli,
        summary = "Runs a binary inside the Exelyn shell and streams its output.",
        fields = listOf(
            AgentPreset.Field("binary", "Binary path", "bin/agent"),
            AgentPreset.Field("args", "Arguments", "--json"),
        ),
    ),
    AgentPreset(
        id = "openai",
        name = "OpenAI-compatible API",
        transport = AgentTransport.Rest,
        summary = "Chat completions over SSE. Works with hosted and local endpoints.",
        fields = listOf(
            AgentPreset.Field("base", "Base URL", "https://openrouter.ai/api/v1"),
            AgentPreset.Field("model", "Model", "model-id"),
            AgentPreset.Field("key", "API key", "stored in the local keystore"),
        ),
    ),
    AgentPreset(
        id = "local",
        name = "Local server",
        transport = AgentTransport.Rest,
        summary = "Ollama, llama.cpp, or any server exposing /v1/chat/completions.",
        fields = listOf(
            AgentPreset.Field("base", "Endpoint", "http://127.0.0.1:11434/v1"),
            AgentPreset.Field("model", "Model", "qwen2.5-coder"),
        ),
    ),
    AgentPreset(
        id = "socket",
        name = "Custom socket agent",
        transport = AgentTransport.Socket,
        summary = "Your own daemon over a unix socket or local HTTP port.",
        fields = listOf(
            AgentPreset.Field("endpoint", "Socket path or URL", "/run/agent.sock"),
        ),
    ),
)

data class AgentInstance(val id: String, val name: String, val transport: AgentTransport, val active: Boolean = false)

val defaultAgents = listOf(
    AgentInstance("build", "build", AgentTransport.Cli, active = true),
    AgentInstance("review", "review", AgentTransport.Rest),
    AgentInstance("local", "local", AgentTransport.Rest),
)
