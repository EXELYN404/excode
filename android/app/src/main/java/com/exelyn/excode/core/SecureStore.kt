package com.exelyn.excode.core

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Agent credentials at rest.
 *
 * Keys live in a Keystore-backed AES/GCM envelope; the preference file only
 * holds ciphertext, so a copied `shared_prefs` directory or a backup does not
 * expose them. Values are decrypted on demand and never written to a log.
 */
class SecureStore(context: Context, private val crypto: Envelope) {

    private val prefs = context.getSharedPreferences("excode.credentials", Context.MODE_PRIVATE)

    fun put(id: String, secret: String) {
        if (secret.isEmpty()) {
            prefs.edit().remove(keyOf(id)).apply()
            return
        }
        prefs.edit().putString(keyOf(id), crypto.seal(secret)).apply()
    }

    fun get(id: String): String? {
        val stored = prefs.getString(keyOf(id), null) ?: return null
        return runCatching { crypto.open(stored) }.getOrNull()
    }

    fun remove(id: String) {
        prefs.edit().remove(keyOf(id)).apply()
    }

    fun has(id: String): Boolean = prefs.contains(keyOf(id))

    private fun keyOf(id: String) = "agent." + Redaction.scrub(id).replace(Regex("[^A-Za-z0-9._-]"), "_")

    /** Seals and opens short strings with a device-bound key. */
    interface Envelope {
        fun seal(plain: String): String
        fun open(sealed: String): String
    }

    /** AES/GCM with a non-exportable key in the Android Keystore. */
    class KeystoreEnvelope(private val alias: String = "excode.agent.credentials") : Envelope {

        private fun key(): SecretKey {
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            (store.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            generator.init(
                KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setUserAuthenticationRequired(false)
                    .build(),
            )
            return generator.generateKey()
        }

        override fun seal(plain: String): String {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key())
            val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
            val body = Base64.encodeToString(cipher.doFinal(plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
            return "v1:$iv:$body"
        }

        override fun open(sealed: String): String {
            val parts = sealed.split(':', limit = 3)
            require(parts.size == 3 && parts[0] == "v1") { "unknown envelope" }
            val iv = Base64.decode(parts[1], Base64.NO_WRAP)
            val body = Base64.decode(parts[2], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
            return String(cipher.doFinal(body), Charsets.UTF_8)
        }
    }
}
