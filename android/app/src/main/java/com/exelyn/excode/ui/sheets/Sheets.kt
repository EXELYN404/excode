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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.exelyn.excode.ui.agent.AcpRegistry
import com.exelyn.excode.ui.agent.AgentMark
import com.exelyn.excode.ui.agent.BrandMark
import com.exelyn.excode.ui.agent.agentTransports
import com.exelyn.excode.ui.app.Approval
import com.exelyn.excode.ui.app.ExcodeState
import com.exelyn.excode.ui.app.SheetId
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
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val cap = maxHeight * 0.92f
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
                .heightIn(max = cap)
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
    val tab = state.agentTab
    var query by remember { mutableStateOf("") }

    val transports = remember(query) {
        agentTransports.filter { matches(query, it.name, it.meta, it.summary) }
    }
    val catalogue = AcpRegistry.agents
    val unpublished = catalogue.count { !it.supported }
    var busy by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Sheet(
        eyebrow = "UNIVERSAL AGENT",
        title = "Choose an agent",
        subtitle = "The bundled engine runs as-is. Any ACP agent or OpenAI-compatible provider can join it.",
        onClose = { state.agentSheet = false },
    ) {
        AgentStatusRow(state)
        SheetTabs(
            labels = listOf("Agents", "Providers"),
            selected = tab,
            onSelect = { state.agentTab = it; query = "" },
        )

        if (tab == 0) {
            val bundled = ExcodeState.bundledAgent
            val bundledConnected = state.agent.name == bundled.name
            PickRow(
                title = bundled.name,
                subtitle = bundled.detail,
                actionLabel = if (bundledConnected) "Disconnect" else "Connect",
                highlighted = bundledConnected,
                mark = "excode_app_icon",
                glyph = "sparkle",
                onClick = {
                    if (bundledConnected) {
                        state.selectAgent("No agent connected", bundled.detail)
                    } else {
                        state.setupTarget = "bundled"
                        state.sheet = SheetId.AgentSetup
                    }
                },
            )
            catalogue.forEach { agent ->
                val connected = state.agent.name == agent.name
                val action = when {
                    connected -> "Disconnect"
                    !agent.supported -> "No build"
                    busy == agent.id -> "Installing…"
                    busy == "connect:" + agent.id -> "Connecting…"
                    else -> "Install"
                }
                PickRow(
                    title = agent.name,
                    subtitle = agent.summary,
                    actionLabel = action,
                    highlighted = connected,
                    mark = agent.mark,
                    plate = agent.plate,
                    logoSize = 26,
                    badge = if (connected) null else "Catalog",
                    dimmed = !agent.supported,
                    onClick = {
                        if (!agent.supported) return@PickRow
                        busy = agent.id
                        scope.launch {
                            delay(900)
                            busy = "connect:" + agent.id
                            delay(450)
                            busy = null
                            state.setupTarget = agent.id
                            state.sheet = SheetId.AgentSetup
                        }
                    },
                )
            }
            if (unpublished > 0) {
                Text(
                    "$unpublished agents publish no build for this platform.",
                    style = ExcodeType.caption,
                    color = Color(0xFF777777),
                )
            }
        } else {
            SheetSearch(query, "Search providers") { query = it }
            transports.forEach { preset ->
                val connected = state.agent.name == preset.name
                PickRow(
                    title = preset.name,
                    subtitle = preset.meta,
                    actionLabel = null,
                    checked = connected,
                    highlightOnCheck = false,
                    mark = preset.brand?.let { "brand_$it" },
                    glyph = preset.glyph,
                    onClick = {
                        state.setupTarget = preset.id
                        state.sheet = SheetId.AgentSetup
                    },
                )
            }
        }
        Box(Modifier.height(8.dp))
    }
}

@Composable
private fun AgentStatusRow(state: ExcodeState) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        val connected = state.agent.name != "No agent connected"
        if (connected) {
            Dot(Color(0xFF5FD08A), 5.dp)
            Text(
                state.agent.name,
                style = ExcodeType.caption.copy(fontSize = 11.5.sp),
                color = Excode.fg,
                modifier = Modifier.weight(1f),
            )
            Text(
                "Disconnect",
                style = ExcodeType.caption.copy(fontSize = 11.5.sp),
                color = Excode.muted,
                modifier = Modifier
                    .clickable {
                        state.selectAgent("No agent connected", "Bundled engine · no setup")
                    }
                    .padding(2.dp),
            )
        } else {
            Text(
                "No agent connected",
                style = ExcodeType.caption.copy(fontSize = 11.5.sp),
                color = Color(0xFF777777),
            )
        }
    }
}

private fun matches(query: String, vararg fields: String): Boolean {
    if (query.isBlank()) return true
    val needle = query.trim().lowercase()
    return fields.any { it.lowercase().contains(needle) }
}

@Composable
private fun SheetTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x0AFFFFFF))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        labels.forEachIndexed { index, label ->
            Box(
                Modifier
                    .weight(1f)
                    .height(30.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (selected == index) Color(0x14FFFFFF) else Color.Transparent)
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = ExcodeType.action,
                    color = if (selected == index) Excode.fg else Excode.muted,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SheetSearch(query: String, placeholder: String, onChange: (String) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x0AFFFFFF))
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Glyph("search", Excode.subtle, 15)
        BasicTextField(
            value = query,
            onValueChange = onChange,
            textStyle = ExcodeType.caption.copy(color = Excode.fg, fontSize = 11.5.sp),
            cursorBrush = SolidColor(Excode.fg),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                if (query.isEmpty()) {
                    Text(placeholder, style = ExcodeType.caption.copy(fontSize = 11.5.sp), color = Excode.subtle)
                }
                inner()
            },
        )
        Text("/", style = ExcodeType.monoText.copy(fontSize = 10.sp), color = Color(0xFF5C5C5C))
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = ExcodeType.eyebrow,
        color = Color(0xFF777777),
        modifier = Modifier.padding(top = 4.dp),
    )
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
            ) { AgentMark(state.agent.mark, state.agent.name, 16, "cpu") }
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
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(state.model, style = ExcodeType.action, color = Excode.fg)
                Text(
                    if (state.model in state.models) "on this device" else "reported by the agent",
                    style = ExcodeType.monoText.copy(fontSize = 9.5.sp),
                    color = Color(0xFF777777),
                )
            }
            Glyph("chevron-down", Excode.muted, 13)
        }
        Text(
            "${state.models.size} models available on this device.",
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
    actionLabel: String?,
    highlighted: Boolean = false,
    mark: String? = null,
    plate: Boolean = false,
    glyph: String = "sparkle",
    dimmed: Boolean = false,
    badge: String? = null,
    checked: Boolean = false,
    highlightOnCheck: Boolean = true,
    logoSize: Int = 36,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (highlighted || (checked && highlightOnCheck)) Color(0x10FFFFFF) else Color(0x05FFFFFF))
            .border(1.dp, if (highlighted) Color(0xFF2A2A2A) else Color(0xFF1E1E1E), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (mark != null && mark.startsWith("brand_")) {
            BrandMark(mark.removePrefix("brand_"), title, logoSize)
        } else {
            Box(
                Modifier.size(if (logoSize > 26) 36.dp else 26.dp).clip(RoundedCornerShape(7.dp)).background(Color(0xFF111111)),
                contentAlignment = Alignment.Center,
            ) { AgentMark(mark, title, 15, glyph, plate) }
        }
        Row(
            Modifier.width(110.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                title,
                style = ExcodeType.action.copy(fontWeight = FontWeight.SemiBold),
                color = if (dimmed) Excode.muted else Excode.fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (badge != null) {
                Text(
                    badge,
                    style = ExcodeType.caption.copy(fontSize = 9.sp),
                    color = Color(0xFF9A9A9A),
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0x0FFFFFFF))
                        .border(1.dp, Color(0xFF2A2A2A), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
        Text(
            subtitle,
            style = ExcodeType.bodySmall,
            color = if (dimmed) Color(0xFF5C5C5C) else Excode.muted,
            maxLines = 2,
            modifier = Modifier.weight(1f),
        )
        if (checked) {
            Glyph("check", Excode.muted, 14)
        } else if (actionLabel != null) {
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
}

private typealias ColumnScope = androidx.compose.foundation.layout.ColumnScope
