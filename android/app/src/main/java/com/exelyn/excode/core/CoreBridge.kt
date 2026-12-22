package com.exelyn.excode.core

import android.net.LocalSocket
import android.net.LocalSocketAddress
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStream
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * Thin client for the Lyn Core Engine. One local socket, newline-delimited JSON,
 * replies matched by frame id and a separate channel for streamed events.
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
    private val pending = ConcurrentHashMap<Long, CompletableFuture<JSONObject>>()

    @Volatile
    private var meta: JSONObject? = null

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
                    continue
                }
                pending.remove(frame.optLong("id"))?.complete(frame)
            }
        }
        pending.values.forEach { it.complete(JSONObject()) }
        pending.clear()
    }

    /** Fire and forget; the caller follows the result through [onEvent]. */
    @Synchronized
    fun request(method: String, params: JSONObject = JSONObject()) {
        connect()
        write(nextId.getAndIncrement(), method, params)
    }

    /** Blocking call with an id-matched reply, or null when the core does not answer. */
    fun call(method: String, params: JSONObject = JSONObject(), timeoutMs: Long = 1_500): JSONObject? {
        val future = CompletableFuture<JSONObject>()
        val id = nextId.getAndIncrement()
        pending[id] = future
        try {
            synchronized(this) {
                connect()
                write(id, method, params)
            }
            val reply = future.get(timeoutMs, TimeUnit.MILLISECONDS)
            return if (reply.length() == 0) null else reply
        } catch (_: Exception) {
            return null
        } finally {
            pending.remove(id)
        }
    }

    private fun write(id: Long, method: String, params: JSONObject) {
        val frame = JSONObject()
            .put("id", id)
            .put("method", method)
            .put("params", params)
        out?.write((frame.toString() + "\n").toByteArray(Charsets.UTF_8))
        out?.flush()
    }

    /** Engine descriptor, read once from `core.meta`. */
    fun meta(): JSONObject? {
        meta?.let { return it }
        val reply = call("core.meta") ?: return null
        if (!reply.optBoolean("ok", false)) return null
        meta = reply
        return reply
    }

    /** Support channel published by the core; null until the engine answers. */
    fun support(): JSONObject? {
        meta()?.optJSONObject("support")?.let { return it }
        val reply = call("support.info") ?: return null
        return reply.optJSONObject("support") ?: reply.takeIf { it.optBoolean("ok", false) }
    }

    @Synchronized
    fun close() {
        runCatching { reader?.interrupt() }
        runCatching { out?.close() }
        runCatching { socket?.close() }
        socket = null
        out = null
        reader = null
        meta = null
    }
}
