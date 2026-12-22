package com.exelyn.excode.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeShape
import com.exelyn.excode.ui.theme.ExcodeType

@Composable
fun Hairline(color: Color = Excode.line, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(color))
}

@Composable
fun Dot(color: Color, size: Int = 6) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(color))
}

@Composable
fun Pill(
    text: String,
    color: Color = Excode.muted,
    dot: Color? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .height(22.dp)
            .clip(ExcodeShape.sm)
            .background(Excode.hover)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (dot != null) Dot(dot, 5)
        Text(text, style = ExcodeType.caption.copy(color = color), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun OutlineBox(
    modifier: Modifier = Modifier,
    color: Color = Excode.line,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .clip(ExcodeShape.sm)
            .border(1.dp, color, ExcodeShape.sm)
            .background(Excode.raised),
    ) { content() }
}

fun TextStyle.tint(color: Color): TextStyle = copy(color = color)
