package com.exelyn.excode.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.exelyn.excode.ui.app.Approval
import com.exelyn.excode.ui.app.ExcodeState
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeShape
import com.exelyn.excode.ui.theme.ExcodeType
import com.exelyn.excode.ui.ux.Dot
import com.exelyn.excode.ui.ux.Glyph

/** Bottom sheet chrome shared by the agent and run overlays. */
@Composable
fun Sheet(
    eyebrow: String,
    title: String,
    subtitle: String,
    onClose: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Excode.scrim)
                .clickable(interactionSource = interaction, indication = null, onClick = onClose),
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(ExcodeShape.sheet)
                .background(Excode.surface)
                .border(1.dp, Color(0xFF252525), ExcodeShape.sheet),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Dot(Excode.fg, 4.dp)
                        Text(eyebrow, style = ExcodeType.eyebrow, color = Color(0xFF777777))
                    }
                    Text(title, style = ExcodeType.heading, color = Excode.fg)
                    Text(subtitle, style = ExcodeType.bodySmall, color = Color(0xFF777777))
                }
                Box(
                    Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) { Glyph("x", Excode.muted, 14) }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1C1C1C)))
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
        }
    }
}

@Composable
fun AgentSheet(state: ExcodeState) {
    var tab by remember { mutableStateOf(0) }

    Sheet(
        eyebrow = "UNIVERSAL AGENT",
        title = "Choose an agent",
        subtitle = "The bundled engine runs as-is. Any ACP agent or OpenAI-compatible provider can join it.",
        onClose = { state.agentSheet = false },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0x0AFFFFFF))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            listOf("Agents", "Providers").forEachIndexed { index, label ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (tab == index) Color(0x14FFFFFF) else Color.Transparent)
                        .clickable { tab = index },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = ExcodeType.action,
                        color = if (tab == index) Excode.fg else Excode.muted,
                    )
                }
            }
        }

        if (tab == 0) {
            ExcodeState.agents.forEach { agent ->
                val connected = state.agent.name == agent.name
                PickRow(
                    title = agent.name,
                    subtitle = agent.detail,
                    actionLabel = if (connected) "Disconnect" else "Connect",
                    highlighted = connected,
                    onClick = {
                        state.selectAgent(if (connected) "No agent connected" else agent.name, agent.detail)
                    },
                )
            }
        } else {
            com.exelyn.excode.ui.agent.presets.forEach { preset ->
                PickRow(
                    title = preset.name,
                    subtitle = preset.summary,
                    actionLabel = "Configure",
                    onClick = { state.selectAgent(preset.name, preset.summary) },
                )
            }
        }
        Box(Modifier.height(8.dp))
    }
}

@Composable
fun RunSheet(state: ExcodeState) {
    Sheet(
        eyebrow = "RUN SETTINGS",
        title = "Model & agent",
        subtitle = "Everything this chat runs on, in one place.",
        onClose = { state.runSheet = false },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0x08FFFFFF))
                .border(1.dp, Excode.line, RoundedCornerShape(10.dp))
                .clickable { state.runSheet = false; state.agentSheet = true }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.size(28.dp).clip(RoundedCornerShape(7.dp)).background(Color(0x14FFFFFF)),
                contentAlignment = Alignment.Center,
            ) { Glyph("cpu", Excode.fg, 15) }
            Column(Modifier.weight(1f)) {
                Text("AGENT", style = ExcodeType.eyebrow, color = Color(0xFF777777))
                Text(state.agent.name, style = ExcodeType.action, color = Excode.fg)
            }
            Text("Change", style = ExcodeType.caption.copy(color = Excode.fg))
        }

        Text("MODEL", style = ExcodeType.eyebrow, color = Color(0xFF777777), modifier = Modifier.padding(top = 6.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0x05FFFFFF))
                .border(1.dp, Color(0xFF1E1E1E), RoundedCornerShape(10.dp))
                .clickable { state.selectModel(state.model) }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.size(28.dp).clip(RoundedCornerShape(7.dp)).background(Color(0x14FFFFFF)),
                contentAlignment = Alignment.Center,
            ) { Glyph("cpu", Excode.fg, 15) }
            Column(Modifier.weight(1f)) {
                Text(state.model, style = ExcodeType.action, color = Excode.fg)
                Text("loaded on this device", style = ExcodeType.caption, color = Color(0xFF777777))
            }
            Glyph("chevron-down", Excode.muted, 13)
        }
        Text(
            "1 models available on this device.",
            style = ExcodeType.caption,
            color = Color(0xFF777777),
            modifier = Modifier.padding(top = 2.dp),
        )

        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0x05FFFFFF))
                .border(1.dp, Color(0xFF1E1E1E), RoundedCornerShape(10.dp))
                .clickable { state.runSheet = false }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.size(28.dp).clip(RoundedCornerShape(7.dp)).background(Color(0x14FFFFFF)),
                contentAlignment = Alignment.Center,
            ) { Glyph("plus", Excode.fg, 15) }
            Column(Modifier.weight(1f)) {
                Text("CONVERSATION", style = ExcodeType.eyebrow, color = Color(0xFF777777))
                Text("Start a new chat", style = ExcodeType.action, color = Excode.fg)
            }
        }
        Box(Modifier.height(8.dp))
    }
}

@Composable
internal fun PickRow(
    title: String,
    subtitle: String,
    actionLabel: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (highlighted) Color(0x10FFFFFF) else Color(0x05FFFFFF))
            .border(1.dp, if (highlighted) Color(0xFF2A2A2A) else Color(0xFF1E1E1E), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)).background(Color(0x14FFFFFF))) {
            Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) { Glyph("sparkle", Excode.fg, 14) }
        }
        Text(
            title,
            style = ExcodeType.action.copy(fontWeight = FontWeight.SemiBold),
            color = Excode.fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(110.dp),
        )
        Text(
            subtitle,
            style = ExcodeType.bodySmall,
            color = Excode.muted,
            maxLines = 2,
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier
                .height(28.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(if (highlighted) Color.Transparent else Excode.fg)
                .border(1.dp, if (highlighted) Excode.line else Excode.fg, RoundedCornerShape(7.dp))
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                actionLabel,
                style = ExcodeType.action,
                color = if (highlighted) Excode.muted else Excode.base,
                maxLines = 1,
            )
        }
    }
}

private typealias ColumnScope = androidx.compose.foundation.layout.ColumnScope
