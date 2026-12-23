package com.exelyn.excode.ui.agent

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import com.exelyn.excode.core.CoreBridge
import com.exelyn.excode.core.WorkspaceGuard
import com.exelyn.excode.ui.shell.Dot
import com.exelyn.excode.ui.shell.Glyph
import com.exelyn.excode.ui.shell.GlyphKind
import com.exelyn.excode.ui.shell.Hairline
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeType

private sealed interface Turn {
    data class User(val text: String) : Turn
    data class Agent(val text: String) : Turn
    data class Tool(val name: String, val detail: String) : Turn
    data class Diff(val path: String, val removed: String, val added: String, var resolved: Boolean? = null) : Turn
}

@Composable
fun AgentPane(core: CoreBridge) {
    var agents by remember { mutableStateOf(defaultAgents) }
    var adding by remember { mutableStateOf(false) }
    val turns = remember {
        mutableStateOf<List<Turn>>(
            listOf(
                Turn.User("Add a bounded read loop to the PTY bridge."),
                Turn.Tool("read_file", "core/lyn/src/pty.lyn"),
                Turn.Agent("I will cap the reader at one chunk per frame and forward output through the event channel."),
                Turn.Diff(
                    path = "core/lyn/src/pty.lyn",
                    removed = "while true {\n    let n = io::read(master, buf)\n    emit(buf)\n}",
                    added = "while true {\n    let n = io::read(master, buf, READ_CHUNK)\n    emit(buf.slice(0, n))\n}",
                ),
            )
        )
    }

    val active = agents.firstOrNull { it.active } ?: agents.first()

    Column(Modifier.fillMaxSize().background(Excode.base)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                agents.forEach { agent ->
                    AgentChip(agent) {
                        agents = agents.map { it.copy(active = it.id == agent.id) }
                    }
                }
                Row(
                    Modifier
                        .height(28.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .border(1.dp, Excode.line, RoundedCornerShape(7.dp))
                        .clickable { adding = !adding }
                        .padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("+ agent", style = ExcodeType.caption.copy(color = Excode.muted))
                }
            }
        }
        Hairline()

        if (adding) {
            PresetPicker(onDismiss = { adding = false })
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(turns.value) { turn ->
                when (turn) {
                    is Turn.User -> Bubble(turn.text, Excode.fg, Excode.hover, Alignment.End)
                    is Turn.Agent -> Bubble(turn.text, Excode.fg, Excode.raised, Alignment.Start, accent = Excode.purple)
                    is Turn.Tool -> Row(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, Excode.line, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Glyph(GlyphKind.Play, Excode.cyan, 12)
                        Text(turn.name, style = ExcodeType.codeSmall.copy(color = Excode.cyan))
                        Text(turn.detail, style = ExcodeType.caption.copy(color = Excode.subtle))
                    }
                    is Turn.Diff -> DiffCard(turn, core.root) { accepted ->
                        turns.value = turns.value.map {
                            if (it === turn) (it as Turn.Diff).copy(resolved = accepted) else it
                        }
                    }
                }
            }
        }

        Hairline()
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "Message ${active.name}",
                style = ExcodeType.caption.copy(color = Excode.subtle),
                modifier = Modifier.weight(1f),
            )
            Row(
                Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Excode.purple.copy(alpha = 0.18f))
                    .clickable { }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Glyph(GlyphKind.Play, Excode.purple, 12)
                Text("Run", style = ExcodeType.caption.copy(color = Excode.purple), modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
}

@Composable
private fun AgentChip(agent: AgentInstance, onClick: () -> Unit) {
    Row(
        Modifier
            .height(28.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (agent.active) Excode.active else Excode.hover)
            .border(1.dp, if (agent.active) agent.transport.accent.copy(alpha = 0.5f) else Color.Transparent, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Dot(agent.transport.accent, 5)
        Text(
            agent.name,
            style = ExcodeType.caption.copy(color = if (agent.active) Excode.fg else Excode.muted),
        )
    }
}

@Composable
private fun PresetPicker(onDismiss: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Excode.raised).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("ADD AGENT", style = ExcodeType.caption.copy(color = Excode.subtle))
        presets.forEach { preset ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(Excode.hover)
                    .clickable(onClick = onDismiss)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Glyph(GlyphKind.Agent, preset.transport.accent, 16)
                Column(Modifier.weight(1f)) {
                    Text(preset.name, style = ExcodeType.label.copy(color = Excode.fg))
                    Text(preset.summary, style = ExcodeType.caption.copy(color = Excode.subtle))
                }
                Text(preset.transport.label, style = ExcodeType.caption.copy(color = preset.transport.accent))
            }
        }
    }
    Hairline()
}

@Composable
private fun Bubble(
    text: String,
    fg: Color,
    bg: Color,
    align: Alignment.Horizontal,
    accent: Color? = null,
) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = align) {
        Row(
            Modifier
                .width(300.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(bg)
                .then(if (accent != null) Modifier.border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(10.dp)) else Modifier)
                .padding(10.dp),
        ) {
            Text(text, style = ExcodeType.codeSmall.copy(color = fg))
        }
    }
}

@Composable
private fun DiffCard(turn: Turn.Diff, root: java.io.File, onResolve: (Boolean) -> Unit) {
    // A patch only reaches Accept when its target resolves inside the workspace.
    val verdict = remember(turn.path) { runCatching { WorkspaceGuard.validatePatchTarget(root, turn.path) } }
    val writable = verdict.isSuccess
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, Excode.line, RoundedCornerShape(10.dp))
            .background(Excode.editor),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(turn.path, style = ExcodeType.codeSmall.copy(color = Excode.muted), modifier = Modifier.weight(1f))
            Text("-2", style = ExcodeType.caption.copy(color = Excode.red))
            Text("+2", style = ExcodeType.caption.copy(color = Excode.green))
        }
        Hairline(Excode.line)
        turn.removed.lines().forEach { line ->
            Row(Modifier.fillMaxWidth().background(Excode.red.copy(alpha = 0.10f)).padding(horizontal = 10.dp)) {
                Text("- ", style = ExcodeType.codeSmall.copy(color = Excode.red))
                Text(line, style = ExcodeType.codeSmall.copy(color = Excode.muted))
            }
        }
        turn.added.lines().forEach { line ->
            Row(Modifier.fillMaxWidth().background(Excode.green.copy(alpha = 0.10f)).padding(horizontal = 10.dp)) {
                Text("+ ", style = ExcodeType.codeSmall.copy(color = Excode.green))
                Text(line, style = ExcodeType.codeSmall.copy(color = Excode.fg))
            }
        }
        Hairline(Excode.line)
        if (!writable) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Glyph(GlyphKind.Shield, Excode.red, 12)
                Text(
                    "Blocked: target is outside the workspace",
                    style = ExcodeType.caption.copy(color = Excode.red),
                )
            }
        }
        if (turn.resolved == null && writable) {
            Row(
                Modifier.fillMaxWidth().padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Excode.hover)
                        .clickable { onResolve(false) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Reject", style = ExcodeType.label.copy(color = Excode.muted))
                }
                Box(
                    Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Excode.green.copy(alpha = 0.18f))
                        .border(1.dp, Excode.green.copy(alpha = 0.5f), RoundedCornerShape(9.dp))
                        .clickable { onResolve(true) },
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Glyph(GlyphKind.Check, Excode.green, 13)
                        Text("Accept", style = ExcodeType.label.copy(color = Excode.green))
                    }
                }
            }
        } else if (turn.resolved == null) {
            Text(
                text = "Review a patch that stays inside the project to apply it",
                style = ExcodeType.caption.copy(color = Excode.subtle),
                modifier = Modifier.padding(10.dp),
            )
        } else {
            Text(
                text = if (turn.resolved == true) "Applied to workspace" else "Change discarded",
                style = ExcodeType.caption.copy(color = if (turn.resolved == true) Excode.green else Excode.subtle),
                modifier = Modifier.padding(10.dp),
            )
        }
    }
}
