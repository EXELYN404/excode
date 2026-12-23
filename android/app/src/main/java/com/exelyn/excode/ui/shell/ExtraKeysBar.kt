package com.exelyn.excode.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeType

enum class SpecialKey { Tab, Escape, Up, Down, Left, Right, Enter, Backspace, Ctrl }

sealed interface KeyToken {
    data class Insert(val text: String) : KeyToken
    data class Special(val key: SpecialKey) : KeyToken
}

val LocalKeySink = staticCompositionLocalOf<(KeyToken) -> Unit> { {} }

private val symbols = listOf("{", "}", "(", ")", "[", "]", ";", ":", "=", "\"", "'", "/", "|", "~")

/**
 * Quick keys pinned directly above the input method. Two rows: modifiers and
 * navigation first, then the punctuation used most in Lyn and shell work. Both
 * rows share the width evenly, so no key is clipped and every key is a thumb
 * target without a swipe.
 */
@Composable
fun ExtraKeysBar(
    modifier: Modifier = Modifier,
    onKey: (KeyToken) -> Unit,
) {
    var ctrl by remember { mutableStateOf(false) }

    fun fire(token: KeyToken) {
        onKey(if (ctrl) KeyToken.Insert("\u0000ctrl:" + render(token)) else token)
        ctrl = false
    }

    Column(
        modifier
            .fillMaxWidth()
            .background(Excode.raised),
    ) {
        Hairline(Excode.line)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Key("Esc", active = false) { fire(KeyToken.Special(SpecialKey.Escape)) }
            Key("Tab", active = false) { fire(KeyToken.Special(SpecialKey.Tab)) }
            Key("Ctrl", active = ctrl) { ctrl = !ctrl }
            Key("\u2190", active = false) { fire(KeyToken.Special(SpecialKey.Left)) }
            Key("\u2191", active = false) { fire(KeyToken.Special(SpecialKey.Up)) }
            Key("\u2193", active = false) { fire(KeyToken.Special(SpecialKey.Down)) }
            Key("\u2192", active = false) { fire(KeyToken.Special(SpecialKey.Right)) }
            Key("\u232B", active = false) { fire(KeyToken.Special(SpecialKey.Backspace)) }
            Key("\u23CE", active = false) { fire(KeyToken.Special(SpecialKey.Enter)) }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            symbols.forEach { symbol ->
                Key(symbol, active = false) { fire(KeyToken.Insert(symbol)) }
            }
        }
    }
}

private fun render(token: KeyToken): String = when (token) {
    is KeyToken.Insert -> token.text
    is KeyToken.Special -> token.key.name
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Key(label: String, active: Boolean, onClick: () -> Unit) {
    val bg = if (active) Excode.active else Excode.hover
    val fg = if (active) Excode.fg else Excode.muted
    Box(
        Modifier
            .weight(1f)
            .height(32.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(bg)
            .border(1.dp, if (active) Excode.purple else Color.Transparent, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = ExcodeType.codeSmall.copy(color = fg, fontSize = 11.sp),
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
        )
    }
}
