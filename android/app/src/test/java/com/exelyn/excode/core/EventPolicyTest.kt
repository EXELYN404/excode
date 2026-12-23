package com.exelyn.excode.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.json.JSONObject
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EventPolicyTest {

    @Test
    fun `known events are allowed`() {
        assertTrue(EventPolicy.allows("agent.delta"))
        assertTrue(EventPolicy.allows("pty.data"))
        assertTrue(EventPolicy.allows("models.runtime"))
    }

    @Test
    fun `spoofed and unknown events are dropped`() {
        assertFalse(EventPolicy.allows("pty.inject"))
        assertFalse(EventPolicy.allows(""))
        assertFalse(EventPolicy.allows("agent." + "x".repeat(80)))
        assertNull(EventPolicy.accept("shell.exec", JSONObject().put("cmd", "rm -rf /")))
    }

    @Test
    fun `agent text is scrubbed before delivery`() {
        val data = JSONObject().put("text", "using sk-abcdefghijklmnop1234 now")
        val safe = EventPolicy.accept("agent.delta", data)
        assertNotNull(safe)
        assertEquals("using [redacted] now", safe!!.getString("text"))
    }

    @Test
    fun `pty payloads keep their base64 body`() {
        val data = JSONObject().put("handle", 1).put("chunk", "aGVsbG8=")
        val safe = EventPolicy.accept("pty.data", data)
        assertEquals("aGVsbG8=", safe!!.getString("chunk"))
        assertEquals(1, safe.getInt("handle"))
    }

    @Test
    fun `oversized text is truncated`() {
        val data = JSONObject().put("text", "x".repeat(EventPolicy.MAX_TEXT_CHARS + 10))
        val safe = EventPolicy.accept("agent.delta", data)!!
        assertEquals(EventPolicy.MAX_TEXT_CHARS, safe.getString("text").length)
    }

    @Test
    fun `oversized frames are refused`() {
        val data = JSONObject().put("text", "x".repeat(EventPolicy.MAX_FRAME_CHARS + 10))
        assertNull(EventPolicy.accept("agent.delta", data))
    }
}
