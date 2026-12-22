package com.exelyn.excode.ui.support

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.exelyn.excode.core.CoreBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Support channel descriptor owned by the Lyn core. */
data class SupportChannel(
    val vendor: String,
    val label: String,
    val url: String,
    val blurb: String = "",
)

/**
 * Reads the support channel from the core descriptor. The URL is never compiled
 * into the app: it travels with the engine, so the link can change without a
 * release.
 */
@Composable
fun rememberSupportChannel(core: CoreBridge): SupportChannel? {
    var channel by remember { mutableStateOf<SupportChannel?>(null) }

    LaunchedEffect(core) {
        val resolved = withContext(Dispatchers.IO) {
            val info = core.support() ?: return@withContext null
            val url = info.optString("url")
            if (url.isEmpty()) {
                null
            } else {
                SupportChannel(
                    vendor = info.optString("vendor", "Exelyn Research"),
                    label = info.optString("label", "Support Exelyn Research"),
                    url = url,
                    blurb = info.optString("blurb", ""),
                )
            }
        }
        channel = resolved
    }
    return channel
}

fun openSupport(context: Context, url: String) {
    val uri = Uri.parse(url)
    val customTab = CustomTabsIntent.Builder()
        .setShowTitle(true)
        .setUrlBarHidingEnabled(true)
        .build()
    try {
        customTab.launchUrl(context, uri)
    } catch (_: ActivityNotFoundException) {
        val fallback = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(fallback) }
    }
}
