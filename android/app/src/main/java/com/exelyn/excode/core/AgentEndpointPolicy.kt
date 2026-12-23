package com.exelyn.excode.core

import java.io.File
import java.net.URI

/**
 * Transport policy for agent adapters.
 *
 * A REST agent may reach a hosted endpoint over TLS, or a loopback runtime over
 * plain HTTP. Everything else is refused before a key is attached, so a typo or
 * a pasted URL cannot send a credential to an unexpected host.
 */
object AgentEndpointPolicy {

    private val LOOPBACK = setOf("127.0.0.1", "::1", "localhost")
    private const val MAX_URL = 2048

    fun allowsBaseUrl(base: String): Boolean {
        if (base.isEmpty() || base.length > MAX_URL) return false
        if (base.any { it.isISOControl() || it.isWhitespace() }) return false
        val uri = runCatching { URI(base) }.getOrNull() ?: return false
        if (uri.userInfo != null) return false
        val host = uri.host?.lowercase()?.trim('[', ']') ?: return false
        return when (uri.scheme?.lowercase()) {
            "https" -> true
            "http" -> host in LOOPBACK
            else -> false
        }
    }

    /** Unix socket inside app storage, or a loopback URL. */
    fun allowsEndpoint(endpoint: String, appDir: File): Boolean {
        if (endpoint.isEmpty() || endpoint.length > MAX_URL) return false
        if (endpoint.any { it.isISOControl() || it.isWhitespace() }) return false
        if (endpoint.startsWith("http://") || endpoint.startsWith("https://")) {
            return allowsBaseUrl(endpoint)
        }
        if (!endpoint.startsWith("/")) return false
        val file = runCatching { File(endpoint).canonicalFile }.getOrNull() ?: return false
        return WorkspaceGuard.isInside(appDir, file)
    }

    /** Log-safe form of an endpoint: userinfo and query values are dropped. */
    fun describe(url: String): String {
        val uri = runCatching { URI(url) }.getOrNull() ?: return Redaction.scrub(url)
        val host = uri.host ?: return Redaction.scrub(url)
        val scheme = uri.scheme ?: return Redaction.scrub(url)
        val port = if (uri.port > 0) ":${uri.port}" else ""
        return "$scheme://$host$port"
    }
}
