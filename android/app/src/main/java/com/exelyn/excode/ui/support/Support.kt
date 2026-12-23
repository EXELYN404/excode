package com.exelyn.excode.ui.support

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.exelyn.excode.ui.env.ExcodeEnv
import com.exelyn.excode.ui.env.SupportInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Support channel descriptor owned by the Lyn core. */
typealias SupportChannel = SupportInfo

/**
 * Reads the support channel from the core descriptor. The URL is never compiled
 * into the app: it travels with the engine, so the link can change without a
 * release.
 */
@Composable
fun rememberSupportChannel(env: ExcodeEnv): SupportChannel? {
    var channel by remember { mutableStateOf<SupportChannel?>(null) }

    LaunchedEffect(env) {
        val resolved = withContext(Dispatchers.Default) {
            env.support()?.takeIf { it.url.isNotEmpty() }
        }
        channel = resolved
    }
    return channel
}

@Composable
fun openSupport(url: String) {
    com.exelyn.excode.ui.env.LocalEnv.current.openUrl(url)
}
