package com.exelyn.excode.core

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.util.Base64

@RunWith(RobolectricTestRunner::class)
class TransportPolicyTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun `hosted endpoints require tls`() {
        assertTrue(AgentEndpointPolicy.allowsBaseUrl("https://api.openai.com/v1"))
        assertTrue(AgentEndpointPolicy.allowsBaseUrl("https://openrouter.ai/api/v1"))
        assertFalse(AgentEndpointPolicy.allowsBaseUrl("http://api.openai.com/v1"))
    }

    @Test
    fun `loopback endpoints allow plain http`() {
        assertTrue(AgentEndpointPolicy.allowsBaseUrl("http://127.0.0.1:11434/v1"))
        assertTrue(AgentEndpointPolicy.allowsBaseUrl("http://localhost:8080"))
        assertTrue(AgentEndpointPolicy.allowsBaseUrl("http://[::1]:11434/v1"))
    }

    @Test
    fun `credentials in the url are refused`() {
        assertFalse(AgentEndpointPolicy.allowsBaseUrl("https://user:sk-abc@api.example.com/v1"))
    }

    @Test
    fun `other schemes are refused`() {
        assertFalse(AgentEndpointPolicy.allowsBaseUrl("file:///data/data/com.exelyn.excode/shared_prefs"))
        assertFalse(AgentEndpointPolicy.allowsBaseUrl("gopher://example.com"))
        assertFalse(AgentEndpointPolicy.allowsBaseUrl("http://169.254.169.254/latest/meta-data"))
    }

    @Test
    fun `socket endpoint must live in app storage`() {
        val appDir = temp.newFolder("files")
        val socket = File(appDir, "run/agent.sock")
        assertTrue(AgentEndpointPolicy.allowsEndpoint(socket.path, appDir))
        assertFalse(AgentEndpointPolicy.allowsEndpoint("/data/local/tmp/agent.sock", appDir))
        assertFalse(AgentEndpointPolicy.allowsEndpoint("agent.sock", appDir))
    }

    @Test
    fun `describing an endpoint drops userinfo and query`() {
        assertEquals("https://api.example.com", AgentEndpointPolicy.describe("https://u:p@api.example.com/v1?key=sk-secret123"))
    }

    @Test
    fun `credentials are sealed and reopened`() {
        val store = SecureStore(ApplicationProvider.getApplicationContext<Context>(), FakeEnvelope)
        store.put("openai", "sk-abcdefghijklmnop")
        assertEquals("sk-abcdefghijklmnop", store.get("openai"))
        store.remove("openai")
        assertNull(store.get("openai"))
    }

    @Test
    fun `stored value is not the plaintext`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SecureStore(context, FakeEnvelope)
        store.put("groq", "gsk_secret_value_123456")

        val prefs = context.getSharedPreferences("excode.credentials", Context.MODE_PRIVATE)
        val stored = prefs.getString("agent.groq", null)
        assertFalse(stored!!.contains("gsk_secret_value_123456"))
        assertEquals("gsk_secret_value_123456", store.get("groq"))
    }

    private object FakeEnvelope : SecureStore.Envelope {
        override fun seal(plain: String): String =
            "v1:" + Base64.getEncoder().encodeToString("salt".toByteArray()) + ":" +
                Base64.getEncoder().encodeToString(plain.reversed().toByteArray())

        override fun open(sealed: String): String =
            Base64.getDecoder().decode(sealed.split(":")[2]).toString(Charsets.UTF_8).reversed()
    }
}
