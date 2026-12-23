package com.exelyn.excode.ui.agent

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.exelyn.excode.ui.env.LocalEnv
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeType
import com.exelyn.excode.ui.ux.Glyph

/**
 * Marks an agent the way its maker marks it: the shipped brand artwork when the
 * platform carries it, otherwise initials, and only then a glyph.
 */
@Composable
fun AgentMark(mark: String?, label: String, size: Int = 18, glyph: String = "cpu") {
    val painter = mark?.let { LocalEnv.current.images.painter(it) }
    if (painter != null) {
        Image(painter = painter, contentDescription = null, modifier = Modifier.size(size.dp))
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
