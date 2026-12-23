package com.exelyn.excode.core

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Entry-time policy for agent configuration and the credential envelope. */
@RunWith(RobolectricTestRunner::class)
class AgentConfigStoreTest {

    private lateinit var context: Context
    private lateinit var credentials: SecureStore
    private lateinit var store: AgentConfigStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        credentials = SecureStore(context, ReversingEnvelope())
        store = AgentConfigStore(context, credentials)
    }

    @Test
    fun hostedHttpsEndpointIsAccepted() {
        val error = store.save("or", "openai", "rest", mapOf("base" to "https://openrouter.ai/api/v1"))

        assertNull(error)
        assertEquals(listOf("or"), store.instances().map { it.id })
    }

    @Test
    fun plainHttpToTheInternetIsRefused() {
        val error = store.save("leak", "openai", "rest", mapOf("base" to "http://openrouter.ai/api/v1"))

        assertEquals("endpoint_refused", error)
        assertTrue(store.instances().isEmpty())
    }

    @Test
    fun plainHttpOnLoopbackIsAccepted() {
        assertNull(store.save("ollama", "local", "rest", mapOf("base" to "http://127.0.0.1:11434/v1")))
        assertNull(store.save("ollama6", "local", "rest", mapOf("base" to "http://[::1]:11434/v1")))
    }

    @Test
    fun credentialsInTheUrlAreRefused() {
        val error = store.save("u", "openai", "rest", mapOf("base" to "https://key:secret@host/v1"))

        assertEquals("endpoint_refused", error)
    }

    @Test
    fun socketOutsideAppStorageIsRefused() {
        val error = store.save("s", "socket", "socket", mapOf("endpoint" to "/data/local/tmp/agent.sock"))

        assertEquals("endpoint_refused", error)
    }

    @Test
    fun socketInsideAppStorageIsAccepted() {
        val inside = context.filesDir.resolve("run/agent.sock").absolutePath

        assertNull(store.save("s", "socket", "socket", mapOf("endpoint" to inside)))
    }

    @Test
    fun cliBinaryMustBeRelativeToAppStorage() {
        assertEquals("binary_outside_app", store.save("c", "cli", "cli", mapOf("binary" to "/system/bin/sh")))
        assertEquals("binary_outside_app", store.save("c", "cli", "cli", mapOf("binary" to "../../bin/sh")))
        assertNull(store.save("c", "cli", "cli", mapOf("binary" to "bin/agent")))
    }

    @Test
    fun controlCharactersAreRefused() {
        val error = store.save("x", "cli", "cli", mapOf("binary" to "bin/agent\u0000"))

        assertEquals("control_character", error)
    }

    @Test
    fun keyNeverLandsInThePlainPreferences() {
        assertNull(
            store.save(
                "openai-main",
                "openai",
                "rest",
                mapOf("base" to "https://api.openai.com/v1", "key" to "sk-test-1234567890"),
            ),
        )

        val plain = context.getSharedPreferences("excode.agents", Context.MODE_PRIVATE).all.toString()
        assertFalse(plain.contains("sk-test-1234567890"))
        assertEquals("sk-test-1234567890", store.secret("openai-main"))
        assertTrue(store.instances().single().hasSecret)
    }

    @Test
    fun removingAnAgentRemovesItsSecret() {
        store.save("a", "openai", "rest", mapOf("base" to "https://api.openai.com/v1", "key" to "sk-live"))
        assertNotNull(store.secret("a"))

        store.remove("a")

        assertTrue(store.instances().isEmpty())
        assertNull(store.secret("a"))
    }

    @Test
    fun overlongSecretIsRefused() {
        val error = store.save("a", "openai", "rest", mapOf("base" to "https://api.openai.com/v1", "key" to "k".repeat(5000)))

        assertEquals("secret_too_long", error)
    }

    /** Readable stand-in for the Keystore envelope: the test only needs round-trip. */
    private class ReversingEnvelope : SecureStore.Envelope {
        override fun seal(plain: String): String = "v1:" + plain.reversed()
        override fun open(sealed: String): String = sealed.removePrefix("v1:").reversed()
    }
}
