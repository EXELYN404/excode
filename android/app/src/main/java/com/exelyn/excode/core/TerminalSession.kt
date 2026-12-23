package com.exelyn.excode.core

import org.json.JSONObject

/**
 * A terminal that runs inside the core engine.
 *
 * The engine owns the pty: it forks the userspace shell, forwards its output as
 * `pty.data` events and reports the final code as `pty.exit`. The panel renders
 * text, so this class only aggregates the stream and hands it to the caller.
 *
 * A session is one pty per connection; [stop] ends it and detaches the
 * listener, so a pane that leaves the screen cannot keep a process alive.
 */
class TerminalSession(
    private val core: CoreBridge,
    private val onData: (String) -> Unit,
    private val onExit: (Int) -> Unit,
) {

    private var attached = false

    private val listener: (String, JSONObject) -> Unit = { event, data ->
        when (event) {
            "pty.data" -> {
                val text = data.optString("text")
                if (text.isNotEmpty()) onData(text)
            }
            "pty.exit" -> onExit(data.optInt("code", 0))
        }
    }

    /** Returns false when the engine is unreachable, so the caller can fall back. */
    fun start(rows: Int, cols: Int): Boolean {
        if (!attached) {
            core.onEvent(listener)
            attached = true
        }
        val params = JSONObject().put("rows", rows).put("cols", cols)
        val reply = core.call("shell.start", params, 4_000L)
        if (reply == null || !reply.optBoolean("ok", false)) {
            detach()
            return false
        }
        return true
    }

    fun write(text: String) {
        if (text.isEmpty()) return
        send("shell.write", JSONObject().put("text", text))
    }

    fun resize(rows: Int, cols: Int) {
        send("shell.resize", JSONObject().put("rows", rows).put("cols", cols))
    }

    fun stop() {
        if (!attached) return
        send("shell.stop", JSONObject())
        detach()
    }

    /** A dead engine must not take the interface down with it. */
    private fun send(method: String, params: JSONObject) {
        runCatching { core.request(method, params) }
    }

    private fun detach() {
        if (attached) {
            core.offEvent(listener)
            attached = false
        }
    }
}
