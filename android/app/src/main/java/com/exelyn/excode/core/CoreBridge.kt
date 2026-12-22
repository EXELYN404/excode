package com.exelyn.excode.core

import android.net.LocalSocket
import android.net.LocalSocketAddress
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStream
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong

/**
 * Thin client for the Lyn Core Engine. One local socket, newline-delimited JSON,
 * one request/response pair per call and a separate event channel for streaming.
 */
class CoreBridge(
    private val socketPath: File,
    val root: File,
    val userspace: File,
) {
    private var socket: LocalSocket? = null
    private var out: OutputStream? = null
    private var reader: Thread? = null
    private val nextId = AtomicLong(1)
    private val listeners = CopyOnWriteArrayList<(String, JSONObject) -> Unit>()

    val isConnected: Boolean get() = socket?.isConnected == true

    fun onEvent(listener: (event: String, data: JSONObject) -> Unit) {
        listeners += listener
    }

    fun offEvent(listener: (String, JSONObject) -> Unit) {
        listeners -= listener
    }

    @Synchronized
    private fun connect() {
        if (isConnected) return
        socketPath.parentFile?.mkdirs()
        val s = LocalSocket()
        s.connect(LocalSocketAddress(socketPath.absolutePath, LocalSocketAddress.Namespace.FILESYSTEM))
        socket = s
        out = s.outputStream
        reader = Thread({ pump() }, "excode-core-reader").apply {
            isDaemon = true
            start()
        }
    }

    private fun pump() {
        val stream = socket?.inputStream ?: return
        BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).useLines { lines ->
            for (line in lines) {
                val frame = runCatching { JSONObject(line) }.getOrNull() ?: continue
                if (frame.optString("type") == "event") {
                    val event = frame.optString("event")
                    val data = frame.optJSONObject("data") ?: JSONObject()
                    listeners.forEach { it(event, data) }
                }
            }
        }
    }

    @Synchronized
    fun request(method: String, params: JSONObject = JSONObject(), timeoutMs: Int = 5_000): JSONObject {
        connect()
        val id = nextId.getAndIncrement()
        val frame = JSONObject()
            .put("id", id)
            .put("method", method)
            .put("params", params)
        out?.write((frame.toString() + "\n").toByteArray(Charsets.UTF_8))
        out?.flush()
        return JSONObject().put("id", id).put("pending", true)
    }

    @Synchronized
    fun close() {
        runCatching { reader?.interrupt() }
        runCatching { out?.close() }
        runCatching { socket?.close() }
        socket = null
        out = null
        reader = null
    }
}
