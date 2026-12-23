package com.exelyn.excode.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeType

/**
 * The Lyn completion card: the index reports what the prefix can become, and the
 * card floats over the buffer so the caret keeps its position.
 */
@Composable
fun CompletionCard(
    items: List<Completion>,
    modifier: Modifier = Modifier,
    selected: Int = 0,
    onPick: (Completion) -> Unit,
) {
    if (items.isEmpty()) return
    Column(
        modifier
            .widthIn(min = 190.dp, max = 292.dp)
            .heightIn(max = 168.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Excode.base)
            .border(1.dp, Excode.line, RoundedCornerShape(6.dp))
            .padding(4.dp),
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            items.forEachIndexed { index, item ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (index == selected) Excode.hover else Color.Transparent)
                        .clickable { onPick(item) }
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        kindMark(item.kind),
                        style = ExcodeType.caption,
                        color = LynSyntax.colorOf(item.kind),
                        modifier = Modifier.widthIn(min = 10.dp),
                    )
                    Text(
                        item.label,
                        style = ExcodeType.code,
                        color = Excode.fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Box(Modifier.weight(1f))
                    Text(item.detail, style = ExcodeType.caption, color = Excode.subtle, maxLines = 1)
                }
            }
        }
    }
}

private fun kindMark(kind: LynToken): String = when (kind) {
    LynToken.Function -> "ƒ"
    LynToken.Type -> "T"
    LynToken.Keyword -> "K"
    LynToken.String -> "\""
    LynToken.Comment -> "/"
    else -> "•"
}
