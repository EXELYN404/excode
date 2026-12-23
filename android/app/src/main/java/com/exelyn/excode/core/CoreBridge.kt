package com.exelyn.excode.core

import android.net.LocalSocket
import android.net.LocalSocketAddress
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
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
 *
 * The channel is authenticated twice: the socket must be owned by this uid, and
 * the first frame carries the capability token the engine wrote at start-up.
 * Events are filtered through [EventPolicy] before any listener sees them.
 */
class CoreBridge(
    private val socketPath: File,
    private val tokenFile: File,
    val root: File,
    val userspace: File,
    private val uid: Int = android.os.Process.myUid(),
    private val stat: (File) -> SocketGuard.Stat? = SocketGuard::lstat,
) {
    private var socket: LocalSocket? = null
    private var out: OutputStream? = null
    private var reader: Thread? = null
    private var token: String? = null
    private val nextId = AtomicLong(1)
    private val listeners = CopyOnWriteArrayList<(String, JSONObject) -> Unit>()
    private val pending = ConcurrentHashMap<Long, CompletableFuture<JSONObject>>()
    private val lock = Any()

    @Volatile
    private var meta: JSONObject? = null

    val isConnected: Boolean get() = socket?.isConnected == true

    fun onEvent(listener: (event: String, data: JSONObject) -> Unit) {
        listeners += listener
    }

    fun offEvent(listener: (String, JSONObject) -> Unit) {
        listeners -= listener
    }

    private fun connect() {
        if (isConnected) return

        val verdict = SocketGuard.verify(socketPath, tokenFile, uid, stat)
        if (verdict != SocketGuard.Verdict.Ok) {
            throw SecurityException("core channel refused: ${verdict.name.lowercase()}")
        }
        token = readToken()

        socketPath.parentFile?.makePrivate()
        val s = LocalSocket()
        s.connect(LocalSocketAddress(socketPath.absolutePath, LocalSocketAddress.Namespace.FILESYSTEM))
        out = s.outputStream
        // Handshake first, so no request can be queued against a channel the
        // engine has not accepted.
        write(0, "hello", JSONObject().put("token", token))
        val ack = readLine(s.inputStream, 4096) ?: throw SecurityException("core channel refused: no handshake")
        val reply = runCatching { JSONObject(ack) }.getOrNull()
        if (reply == null || !reply.optBoolean("ok", false)) {
            throw SecurityException("core channel refused: handshake")
        }

        socket = s
        reader = Thread({ pump() }, "excode-core-reader").apply {
            isDaemon = true
            start()
        }
    }

    private fun readToken(): String {
        token?.let { return it }
        val file = tokenFile
        if (!file.isFile) throw SecurityException("core channel refused: no token")
        val value = file.readText().trim()
        if (value.length < 16) throw SecurityException("core channel refused: empty token")
        return value
    }

    private fun pump() {
        val stream = socket?.inputStream ?: return
        BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { input ->
            while (true) {
                val line = readLine(input, EventPolicy.MAX_FRAME_CHARS) ?: break
                val frame = runCatching { JSONObject(line) }.getOrNull() ?: continue

                if (frame.optString("type") == "event") {
                    val event = frame.optString("event")
                    val data = frame.optJSONObject("data") ?: JSONObject()
                    val safe = EventPolicy.accept(event, data) ?: continue
                    listeners.forEach { it(event, safe) }
                    continue
                }
                pending.remove(frame.optLong("id"))?.complete(frame)
            }
        }
        pending.values.forEach { it.complete(JSONObject()) }
        pending.clear()
    }

    /** Fire and forget; the caller follows the result through [onEvent]. */
    fun request(method: String, params: JSONObject = JSONObject()) {
        synchronized(lock) {
            connect()
            write(nextId.getAndIncrement(), method, params)
        }
    }

    /** Blocking call with an id-matched reply, or null when the core does not answer. */
    fun call(method: String, params: JSONObject = JSONObject(), timeoutMs: Long = 1_500): JSONObject? {
        val future = CompletableFuture<JSONObject>()
        val id = nextId.getAndIncrement()
        pending[id] = future
        try {
            synchronized(lock) {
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
        val line = frame.toString() + "\n"
        require(line.length <= EventPolicy.MAX_FRAME_CHARS) { "frame too large" }
        out?.write(line.toByteArray(Charsets.UTF_8))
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

    /** Confinement the engine reports; used by the settings surface. */
    fun securityPolicy(): JSONObject? {
        val reply = call("security.policy") ?: return null
        return reply.takeIf { it.optBoolean("ok", false) }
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
        token = null
    }

    /** Reads one newline-terminated frame without ever buffering past [cap]. */
    private fun readLine(stream: InputStream, cap: Int): String? {
        val buffer = ByteArrayOutputStream(minOf(cap, 8192))
        var total = 0
        while (true) {
            val b = stream.read()
            if (b == -1) {
                val tail = buffer.toByteArray()
                return if (tail.isEmpty()) null else String(tail, Charsets.UTF_8)
            }
            if (b == '\n'.code) return String(buffer.toByteArray(), Charsets.UTF_8)
            total += 1
            if (total > cap) throw SecurityException("frame exceeds the size cap")
            buffer.write(b)
        }
    }

    private fun readLine(input: BufferedReader, cap: Int): String? {
        val line = input.readLine() ?: return null
        if (line.length > cap) throw SecurityException("frame exceeds the size cap")
        return line
    }
}
