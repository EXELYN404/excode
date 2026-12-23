package com.exelyn.excode.ui.ux

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.exelyn.excode.ui.icons.ExcodeIcons
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeType

@Composable
fun Glyph(
    name: String,
    tint: Color,
    size: Int,
    modifier: Modifier = Modifier,
    stroke: Float = 2f,
) {
    val painter = rememberVectorPainter(remember(name, stroke) { ExcodeIcons.vector(name, stroke) })
    Icon(painter = painter, contentDescription = null, tint = tint, modifier = modifier.size(size.dp))
}

@Composable
fun Hairline(color: Color = Excode.line, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(color))
}

@Composable
fun Dot(color: Color, size: Dp = 6.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(percent = 50)).background(color))
}

/** 26dp square icon control used across the title bar. */
@Composable
fun TitleButton(
    icon: String,
    active: Boolean = false,
    tint: Color = if (active) Excode.fg else Excode.subtle,
    stroke: Float = 2f,
    size: Int = 15,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(26.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (active) Excode.active else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Glyph(icon, tint, size, stroke = stroke)
    }
}

@Composable
fun PanelButton(icon: String, tint: Color = Excode.muted, size: Int = 13, onClick: () -> Unit) {
    Box(
        Modifier.size(24.dp).clip(RoundedCornerShape(4.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Glyph(icon, tint, size)
    }
}

@Composable
fun Pill(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Excode.muted,
    background: Color = Color.Transparent,
    border: Color = Excode.line,
    dot: Color? = null,
    style: TextStyle = ExcodeType.caption,
    onClick: (() -> Unit)? = null,
) {
    val base = modifier
        .height(22.dp)
        .clip(RoundedCornerShape(percent = 50))
        .background(background)
        .border(1.dp, border, RoundedCornerShape(percent = 50))
    val interactive = if (onClick != null) base.clickable(onClick = onClick) else base
    Row(
        interactive.padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (dot != null) Dot(dot, 5.dp)
        Text(text, style = style.copy(color = color), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Section header used by panels and onboarding cards. */
@Composable
fun PanelHeading(index: String?, title: String, trailing: String? = null) {
    Row(
        Modifier.fillMaxWidth().height(38.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (index != null) {
                Text(index, style = ExcodeType.monoText.copy(fontSize = 10.sp), color = Color(0xFF666666))
            }
            Text(title, style = ExcodeType.panelTitle, color = Color(0xFFCCCCCC), maxLines = 1)
        }
        if (trailing != null) {
            Text(trailing, style = ExcodeType.monoText.copy(fontSize = 8.sp), color = Color(0xFF666666), maxLines = 1)
        }
    }
}

@Composable
fun Pressable(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Box(modifier.clickable(interactionSource = source, indication = null, onClick = onClick)) { content() }
}
