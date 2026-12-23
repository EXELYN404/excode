package com.exelyn.excode.ui.agent

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.exelyn.excode.ui.env.LocalEnv
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeShape
import com.exelyn.excode.ui.theme.ExcodeType
import com.exelyn.excode.ui.ux.Glyph

/**
 * Vendor artwork for one agent. `plate` marks are full-bleed tiles as the vendor
 * publishes them, so they carry their own background and get a rounded clip;
 * bare glyphs are drawn as-is on the surface behind them.
 */
@Composable
fun AgentMark(
    mark: String?,
    label: String,
    size: Int = 18,
    glyph: String = "cpu",
    plate: Boolean = false,
) {
    val painter = mark?.let { LocalEnv.current.images.painter(it) }
    if (painter != null) {
        val shape: Shape = if (plate) ExcodeShape.md else RectangleShape
        Image(
            painter = painter,
            contentDescription = null,
            modifier = Modifier
                .size(size.dp)
                .clip(shape),
            contentScale = ContentScale.Fit,
        )
        return
    }
    val initials = label.split(' ').filter { it.isNotBlank() }.take(2)
        .joinToString("") { it.take(1).uppercase() }
    if (initials.isNotEmpty()) {
        Text(
            initials,
            style = ExcodeType.monoText.copy(fontSize = (size * 0.45f).sp, fontWeight = FontWeight.SemiBold),
            color = Excode.fg,
        )
        return
    }
    Glyph(glyph, Excode.fg, size)
}
