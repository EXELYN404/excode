package com.exelyn.excode.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RedactionTest {

    @Test
    fun `provider keys are masked`() {
        assertEquals("token [redacted] failed", Redaction.scrub("token sk-proj-9f8a7b6c5d4e3f2a1b0c failed"))
        assertEquals("using [redacted] now", Redaction.scrub("using sk-abcdefghijklmnop now"))
        assertEquals("hf [redacted]", Redaction.scrub("hf hf_abcdefghijklmnopqrstuvwxyz"))
    }

    @Test
    fun `bearer tokens are masked`() {
        assertEquals("authorization: Bearer [redacted]", Redaction.scrub("authorization: Bearer abcdef1234567890"))
    }

    @Test
    fun `assignments are masked`() {
        assertEquals("api_key=[redacted]", Redaction.scrub("api_key=3f9a8b7c6d5e4f3a2b1c0d"))
        assertEquals("password=[redacted]", Redaction.scrub("password = hunter2hunter2"))
    }

    @Test
    fun `private key blocks are masked`() {
        val pem = "-----BEGIN RSA PRIVATE KEY-----\nMIIEow\n-----END RSA PRIVATE KEY-----"
        assertEquals(Redaction.MASK, Redaction.scrub(pem))
    }

    @Test
    fun `multi line transcripts keep their text`() {
        val text = "pub fn main() {}\n// done"
        assertEquals(text, Redaction.scrub(text))
        assertFalse(Redaction.containsSecret(text))
    }

    @Test
    fun `secret detection flags a live key`() {
        assertTrue(Redaction.containsSecret("sk-abcdefghijklmnop1234"))
        assertNotEquals("sk-abcdefghijklmnop1234", Redaction.scrub("sk-abcdefghijklmnop1234"))
    }
}
