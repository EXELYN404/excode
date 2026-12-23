package com.exelyn.excode.core

/** Credential scrubbing for logs, transcripts and error surfaces. */
object Redaction {

    const val MASK = "[redacted]"

    private val privateKey = Regex(
        "-----BEGIN [A-Z ]*PRIVATE KEY-----[\\s\\S]*?-----END [A-Z ]*PRIVATE KEY-----",
    )
    private val bearer = Regex("(?i)\\b(bearer)\\s+[A-Za-z0-9._\\-+/=]{8,}")
    private val prefixed = Regex(
        "(?i)\\b(sk|sk_live|sk_test|ghp|gho|ghu|ghs|github_pat|hf|xoxb|xoxp|glpat)[_-][A-Za-z0-9_\\-]{8,}",
    )
    private val google = Regex("\\bAIza[0-9A-Za-z_\\-]{10,}")
    private val jwt = Regex("\\beyJ[A-Za-z0-9_\\-]{8,}\\.[A-Za-z0-9_\\-]{8,}\\.[A-Za-z0-9_\\-]{8,}")
    private val assignment = Regex(
        "(?i)(api[_-]?key|apikey|token|secret|password|authorization)\\s*[:=]\\s*[\"']?([^\\s\"']{10,})",
    )

    fun scrub(text: String): String {
        var out = text
        out = privateKey.replace(out, MASK)
        out = prefixed.replace(out, MASK)
        out = google.replace(out, MASK)
        out = jwt.replace(out, MASK)
        out = bearer.replace(out, "Bearer $MASK")
        out = assignment.replace(out) { "${it.groupValues[1]}=$MASK" }
        return out
    }

    /** True when the string still looks like it carries a credential. */
    fun containsSecret(text: String): Boolean = scrub(text) != text
}
