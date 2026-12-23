package com.exelyn.excode.ui.env

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontFamily

/** Small key/value surface for everything the interface remembers between launches. */
interface Prefs {
    fun string(key: String, fallback: String): String
    fun bool(key: String, fallback: Boolean): Boolean
    fun number(key: String, fallback: Int): Int
    fun setString(key: String, value: String)
    fun setBool(key: String, value: Boolean)
    fun setNumber(key: String, value: Int)
    fun erase(key: String)
    fun has(key: String): Boolean
}

/** Brand and file marks, resolved by name so the interface never names a resource id. */
interface ExcodeImages {
    @Composable fun painter(name: String): Painter?
}

/** One terminal attached to the userspace shell. Blocking calls: the caller owns the thread. */
interface Pty {
    fun start(rows: Int, cols: Int): Boolean
    fun write(text: String)
    fun resize(rows: Int, cols: Int)
    fun stop()
}

/** Agent instances as the user configured them. */
interface AgentInstances {
    data class Instance(
        val id: String,
        val preset: String,
        val transport: String,
        val fields: Map<String, String>,
        val hasSecret: Boolean,
    )

    fun instances(): List<Instance>

    /** Null when the instance was stored, otherwise the reason the interface shows. */
    fun save(id: String, preset: String, transport: String, fields: Map<String, String>): String?
}

data class SupportInfo(
    val vendor: String,
    val label: String,
    val url: String,
    val blurb: String = "",
)

data class TypeRamp(val sans: FontFamily, val mono: FontFamily)

/**
 * Everything the interface needs from the platform it runs on: a workspace, a
 * shell, storage and the marks it draws. The Android build and the preview
 * build provide different implementations of this and share the same
 * composables above it.
 */
interface ExcodeEnv {
    val root: String
    val version: String
    val prefs: Prefs
    val settings: Prefs
    val agents: AgentInstances
    val images: ExcodeImages
    fun support(): SupportInfo?
    fun openUrl(url: String)

    /** True once the vendor CLI has stored a usable credential for this agent. */
    fun agentCredential(id: String): Boolean

    /** Opens the vendor's own sign-in page for this agent. */
    fun signIn(id: String, url: String) = openUrl(url)
    fun newShell(onData: (String) -> Unit, onExit: (Int) -> Unit): Pty
    fun validatePatchTarget(path: String): Boolean

    /** Hour of the day, 0..23, used for the greeting. */
    fun hour(): Int
    fun dayOfYear(): Int

    /** BCP-47 tag of the device language, used to pick the interface copy. */
    fun language(): String
}

/** True while a software keyboard is up; the extra keys ride above it. */
val LocalKeyboardVisible = staticCompositionLocalOf { false }

val LocalEnv = staticCompositionLocalOf<ExcodeEnv> {
    error("ExcodeEnv is not provided: wrap the interface in CompositionLocalProvider(LocalEnv provides ...)")
}
