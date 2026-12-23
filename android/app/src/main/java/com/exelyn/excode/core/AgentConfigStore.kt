package com.exelyn.excode.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Agent instances as the user configured them.
 *
 * Field values are ordinary preferences; the credential is written to
 * [SecureStore] and never to the preferences file. Every value passes the
 * transport policy before it is stored, so a mistyped or pasted endpoint is
 * refused at entry time instead of when a key is already attached.
 */
class AgentConfigStore(context: Context, private val credentials: SecureStore) {

    private val prefs = context.getSharedPreferences("excode.agents", Context.MODE_PRIVATE)
    private val appDir: File = context.filesDir

    data class Instance(
        val id: String,
        val preset: String,
        val transport: String,
        val fields: Map<String, String>,
        val hasSecret: Boolean,
    )

    /** Returns null when the instance was stored, or an error code for the UI. */
    fun save(id: String, preset: String, transport: String, fields: Map<String, String>): String? {
        val key = id.filter { it.isLetterOrDigit() || it in "-._" }
        if (key.isEmpty() || key.length > MAX_ID) return "bad_id"
        validate(transport, fields)?.let { return it }

        val secret = fields[SECRET]
        if (secret != null) {
            if (secret.length > MAX_SECRET) return "secret_too_long"
            if (secret.any { it.isISOControl() }) return "control_character"
        }

        val plain = fields.filterKeys { it != SECRET }
        val instances = read()
        instances.put(JSONObject().apply {
            put("id", key)
            put("preset", preset)
            put("transport", transport)
            put("fields", JSONObject(plain as Map<*, *>))
        })
        commit(instances)

        if (secret != null) credentials.put(key, secret)
        return null
    }

    fun instances(): List<Instance> = read().let { array ->
        buildList(array.length()) {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val id = item.optString("id")
                if (id.isEmpty()) continue
                val fields = item.optJSONObject("fields") ?: JSONObject()
                add(
                    Instance(
                        id = id,
                        preset = item.optString("preset"),
                        transport = item.optString("transport"),
                        fields = fields.keys().asSequence().associateWith { fields.optString(it) },
                        hasSecret = credentials.has(id),
                    ),
                )
            }
        }
    }

    fun secret(id: String): String? = credentials.get(id)

    fun remove(id: String) {
        val kept = JSONArray()
        val array = read()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            if (item.optString("id") != id) kept.put(item)
        }
        commit(kept)
        credentials.remove(id)
    }

    private fun validate(transport: String, fields: Map<String, String>): String? {
        for ((name, value) in fields) {
            if (name == SECRET) continue
            if (name.isEmpty() || name.length > MAX_ID) return "bad_field"
            if (value.length > MAX_VALUE) return "value_too_long"
            if (value.any { it.isISOControl() && it != '\n' && it != '\t' }) return "control_character"
        }
        return when (transport) {
            "rest" -> {
                val base = fields["base"].orEmpty()
                if (base.isEmpty()) "endpoint_missing"
                else if (!AgentEndpointPolicy.allowsBaseUrl(base)) "endpoint_refused"
                else null
            }
            "socket" -> {
                val endpoint = fields["endpoint"].orEmpty()
                if (endpoint.isEmpty()) "endpoint_missing"
                else if (!AgentEndpointPolicy.allowsEndpoint(endpoint, appDir)) "endpoint_refused"
                else null
            }
            "cli" -> {
                val binary = fields["binary"].orEmpty()
                when {
                    binary.isEmpty() -> "binary_missing"
                    binary.startsWith("/") -> "binary_outside_app"
                    !WorkspaceGuard.isInside(appDir, File(appDir, binary)) -> "binary_outside_app"
                    else -> null
                }
            }
            else -> "bad_transport"
        }
    }

    private fun read(): JSONArray =
        runCatching { JSONArray(prefs.getString(INSTANCES, "[]")) }.getOrDefault(JSONArray())

    private fun commit(array: JSONArray) {
        prefs.edit().putString(INSTANCES, array.toString()).commit()
    }

    private companion object {
        const val INSTANCES = "instances"
        const val SECRET = "key"
        const val MAX_ID = 64
        const val MAX_VALUE = 2048
        const val MAX_SECRET = 4096
    }
}
