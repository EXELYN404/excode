package com.exelyn.excode.core

import org.json.JSONObject

/**
 * Frame and event policy for the engine channel.
 *
 * The UI only reacts to events it asked for. A transport that is compromised,
 * or a socket agent that speaks out of turn, cannot push a `pty.data` frame or
 * an oversized payload into the interface.
 */
object EventPolicy {

    const val MAX_FRAME_CHARS = 1 shl 20
    const val MAX_TEXT_CHARS = 64 * 1024
    const val MAX_EVENTS_PER_TURN = 20_000

    val ALLOWED: Set<String> = setOf(
        "agent.delta", "agent.thought", "agent.tool", "agent.diff",
        "agent.plan", "agent.done", "agent.error", "agent.permission",
        "pty.data", "pty.exit", "pty.truncated",
        "distro.progress", "models.progress", "models.runtime",
    )

    /** Events that carry agent-authored text and therefore need scrubbing. */
    private val TEXT_EVENTS = setOf("agent.delta", "agent.thought", "agent.error", "agent.permission")

    private const val MAX_EVENT_NAME = 64

    fun allows(event: String): Boolean =
        event.isNotEmpty() && event.length <= MAX_EVENT_NAME && event in ALLOWED

    fun sanitize(event: String, data: JSONObject): JSONObject {
        val clean = JSONObject()
        val keys = data.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = data.opt(key)
            clean.put(key, when {
                value is String -> clamp(value, if (event in TEXT_EVENTS) Redaction.scrub(value) else value)
                value is JSONObject -> sanitize(event, value)
                else -> value
            })
        }
        return clean
    }

    /**
     * Returns null when the event must not reach the interface: unknown name,
     * oversized payload or an unsanitised credential.
     */
    fun accept(event: String, data: JSONObject): JSONObject? {
        if (!allows(event)) return null
        if (data.toString().length > MAX_FRAME_CHARS) return null
        return sanitize(event, data)
    }

    private fun clamp(text: String, value: String): String =
        if (value.length <= MAX_TEXT_CHARS) value else value.substring(0, MAX_TEXT_CHARS)
}
