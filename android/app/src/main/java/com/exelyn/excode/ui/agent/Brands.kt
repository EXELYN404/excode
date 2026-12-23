package com.exelyn.excode.ui.agent

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.exelyn.excode.ui.env.LocalEnv
import com.exelyn.excode.ui.theme.ExcodeType

/**
 * Vendor artwork. `light` marks are drawn in white, so a plate carries them the
 * way the vendors publish them; `tint` is the same mark in the vendor's colour
 * for dark surfaces, which is how the reference sets a picker row.
 */
data class BrandSpec(val asset: String, val light: Boolean = false, val tint: Boolean = false)

private val BRANDS = mapOf(
    "anthropic" to BrandSpec("brand_anthropic", light = true, tint = true),
    "openai" to BrandSpec("brand_openai", light = true, tint = true),
    "nvidia" to BrandSpec("brand_nvidia"),
    "gemini" to BrandSpec("brand_gemini"),
    "openrouter" to BrandSpec("brand_openrouter", tint = true),
    "mistral" to BrandSpec("brand_mistral"),
    "deepseek" to BrandSpec("brand_deepseek"),
    "groq" to BrandSpec("brand_groq", light = true, tint = true),
    "cohere" to BrandSpec("brand_cohere"),
    "xai" to BrandSpec("brand_xai", light = true, tint = true),
    "ollama" to BrandSpec("brand_ollama", light = true, tint = true),
    "lmstudio" to BrandSpec("brand_lmstudio", light = true, tint = true),
    "vllm" to BrandSpec("brand_vllm"),
    "claude" to BrandSpec("brand_claude"),
    "opencode" to BrandSpec("brand_opencode", light = true, tint = true),
)

private val LightPlate = Color(0xFFF2F2F2)
private val DarkPlate = Color(0xFF090909)
private val PlateLine = Color(0xFF292929)

/** Provider row artwork: a 36 dp plate with the mark centred at 58-69 % of it. */
@Composable
fun BrandTile(id: String, label: String, size: Int = 36) {
    val spec = BRANDS[id]
    val light = spec?.light == true
    val painter = spec?.let { mark(it.asset, dark = light) }
    val shape = RoundedCornerShape((size * 0.22f).dp)
    Box(
        Modifier
            .size(size.dp)
            .clip(shape)
            .background(if (light) LightPlate else DarkPlate)
            .border(1.dp, if (light) LightPlate else PlateLine, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (painter != null) {
            Image(
                painter = painter,
                contentDescription = label,
                modifier = Modifier.size((size * if (light) 0.58f else 0.69f).dp),
                contentScale = ContentScale.Fit,
            )
        } else {
            Text(
                initials(label),
                style = ExcodeType.caption.copy(fontSize = (size * 0.33f).sp, fontWeight = FontWeight.Bold),
                color = Color(0xFFAAAAAA),
            )
        }
    }
}

/** Picker artwork: dark tile, mark in the vendor's own colour, as the reference sets it. */
@Composable
fun BrandMark(id: String, label: String, size: Int = 36) {
    val spec = BRANDS[id]
    val painter = spec?.let { mark(it.asset, tint = it.tint) }
    val shape = RoundedCornerShape((size * 0.22f).dp)
    Box(
        Modifier
            .size(size.dp)
            .clip(shape)
            .background(DarkPlate)
            .border(1.dp, PlateLine, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (painter != null) {
            Image(
                painter = painter,
                contentDescription = label,
                modifier = Modifier.size((size * 0.42f).dp),
                contentScale = ContentScale.Fit,
            )
        } else {
            Text(
                initials(label),
                style = ExcodeType.caption.copy(fontSize = (size * 0.33f).sp, fontWeight = FontWeight.Bold),
                color = Color(0xFFAAAAAA),
            )
        }
    }
}

/** Bare mark for chips, labels and template cards: no plate, artwork as published. */
@Composable
fun BrandGlyph(id: String, label: String, size: Int = 26) {
    val painter = BRANDS[id]?.let { LocalEnv.current.images.painter(it.asset) }
    if (painter != null) {
        Image(
            painter = painter,
            contentDescription = label,
            modifier = Modifier.size(size.dp),
            contentScale = ContentScale.Fit,
        )
    } else {
        Text(
            initials(label),
            style = ExcodeType.caption.copy(fontSize = (size * 0.45f).sp, fontWeight = FontWeight.Bold),
            color = Color(0xFFAAAAAA),
        )
    }
}

@Composable
private fun mark(asset: String, dark: Boolean = false, tint: Boolean = false): Painter? {
    val images = LocalEnv.current.images
    val variant = if (dark) "${asset}_dark" else if (tint) "${asset}_tint" else null
    return (variant?.let { images.painter(it) }) ?: images.painter(asset)
}

private fun initials(label: String): String =
    label.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() }
