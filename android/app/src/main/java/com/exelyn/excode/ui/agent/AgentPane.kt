package com.exelyn.excode.ui.agent

import androidx.compose.foundation.background
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.exelyn.excode.ui.chat.Markdown
import com.exelyn.excode.ui.app.ExcodeState
import com.exelyn.excode.ui.app.SheetId
import com.exelyn.excode.ui.shell.Dot
import com.exelyn.excode.ui.shell.Glyph
import com.exelyn.excode.ui.shell.GlyphKind
import com.exelyn.excode.ui.shell.Hairline
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeType
import com.exelyn.excode.ui.env.LocalEnv

private sealed interface Turn {
    data class User(val text: String) : Turn
    data class Agent(val text: String) : Turn
    data class Tool(val name: String, val detail: String) : Turn
    data class Diff(val path: String, val removed: String, val added: String, var resolved: Boolean? = null) : Turn
}

@Composable
fun AgentPane(state: ExcodeState) {
    val env = LocalEnv.current
    var saved by remember { mutableStateOf(env.agents.instances()) }
    var agents by remember {
        mutableStateOf(
            saved.takeIf { it.isNotEmpty() }
                ?.mapIndexed { index, item -> AgentInstance(item.id, item.id, transportOf(item.transport), active = index == 0) }
                ?: defaultAgents,
        )
    }
    var adding by remember { mutableStateOf(false) }
    val turns = remember {
        mutableStateOf<List<Turn>>(
            listOf(
                Turn.User("Add a bounded read loop to the PTY bridge."),
                Turn.Tool("read_file", "core/lyn/src/sandbox.lyn"),
                Turn.Agent(
                    "I will cap the reader at one chunk per frame and forward output through the event channel.\n\n" +
                        "```lyn core/lyn/src/pty.lyn\n" +
                        "// bounded read: one chunk per frame\n" +
                        "fn pump(master: Ptr, frame: Channel<Chunk>) !Io {\n" +
                        "    let mut buf: [u8; 4096] = [0; 4096]\n" +
                        "    while let n = io::read(master, buf) {\n" +
                        "        frame.send(Chunk(buf.slice(0, n)))\n" +
                        "        await frame.drain()\n" +
                        "    }\n" +
                        "}\n" +
                        "```\n\n" +
                        "The loop yields to the scheduler between reads, so a slow consumer cannot stall the shell."
                ),
                Turn.Diff(
                    path = "core/lyn/src/sandbox.lyn",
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
            PresetForm(
                onCancel = { adding = false },
                onSaved = { instance ->
                    saved = env.agents.instances()
                    agents = agents
                        .filterNot { it.id == instance.id }
                        .map { it.copy(active = false) } + instance.copy(active = true)
                    adding = false
                },
            )
        }

        if (turns.value.isEmpty()) {
            Text(
                "This session has no turns yet.",
                style = ExcodeType.bodySmall.copy(color = Excode.subtle),
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            )
        } else {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(turns.value) { index, turn ->
                if (turn is Turn.Diff && (index == 0 || turns.value[index - 1] !is Turn.Diff)) {
                    Text(
                        "Proposed changes",
                        style = ExcodeType.caption.copy(fontSize = 10.sp),
                        color = Excode.subtle,
                    )
                }
                when (turn) {
                    is Turn.User -> Message("You", turn.text)
                    is Turn.Agent -> Message(active.name, turn.text)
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
                    is Turn.Diff -> DiffCard(turn) { accepted ->
                        turns.value = turns.value.map {
                            if (it === turn) (it as Turn.Diff).copy(resolved = accepted) else it
                        }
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
            if (active.name == "No agent connected") {
                Text(
                    "Configure Agent",
                    style = ExcodeType.caption.copy(color = Excode.muted),
                    modifier = Modifier.weight(1f).clickable { adding = true },
                )
            } else {
                Text(
                    "Message ${active.name}",
                    style = ExcodeType.caption.copy(color = Excode.subtle),
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                Modifier
                    .height(26.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (state.mode == "ask") Excode.cyan.copy(alpha = 0.16f) else Color(0x0DFFFFFF))
                    .border(1.dp, if (state.mode == "ask") Excode.cyan.copy(alpha = 0.4f) else Excode.lineSoft, RoundedCornerShape(7.dp))
                    .clickable { state.cycleMode() }
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (state.mode == "ask") "Ask" else "Agent",
                    style = ExcodeType.caption.copy(fontSize = 11.sp),
                    color = if (state.mode == "ask") Excode.cyan else Excode.muted,
                )
            }
            Text(
                state.model,
                style = ExcodeType.caption.copy(fontSize = 11.sp),
                color = Excode.subtle,
                maxLines = 1,
                modifier = Modifier.clickable { state.sheet = SheetId.Model },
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
private fun DiffAction(icon: String, label: String, color: Color, fill: Color, onClick: () -> Unit) {
    Row(
        Modifier
            .height(24.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(fill)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Glyph(
            if (icon == "x") GlyphKind.Close else GlyphKind.Check,
            color,
            11,
        )
        Text(label, style = ExcodeType.caption.copy(color = color))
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
private fun PresetForm(
    onCancel: () -> Unit,
    onSaved: (AgentInstance) -> Unit,
) {
    val env = LocalEnv.current
    var preset by remember { mutableStateOf<AgentPreset?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxWidth().background(Excode.raised).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (preset == null) "ADD AGENT" else preset!!.name.uppercase(),
                style = ExcodeType.caption.copy(color = Excode.subtle),
                modifier = Modifier.weight(1f),
            )
            Text(
                "Cancel",
                style = ExcodeType.caption.copy(color = Excode.muted),
                modifier = Modifier.clickable(onClick = onCancel).padding(4.dp),
            )
        }

        val chosen = preset
        if (chosen == null) {
            presets.forEach { item ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(Excode.hover)
                        .clickable { preset = item; error = null }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Glyph(GlyphKind.Agent, item.transport.accent, 16)
                    Column(Modifier.weight(1f)) {
                        Text(item.name, style = ExcodeType.label.copy(color = Excode.fg))
                        Text(item.summary, style = ExcodeType.caption.copy(color = Excode.subtle))
                    }
                    Text(item.transport.label, style = ExcodeType.caption.copy(color = item.transport.accent))
                }
            }
        } else {
            Text(chosen.summary, style = ExcodeType.caption.copy(color = Excode.subtle))
            AgentFieldForm(
                preset = chosen,
                error = error,
                onSave = { values ->
                    val id = values["name"].orEmpty().ifBlank { chosen.id }
                    val result = env.agents.save(id, chosen.id, transportKey(chosen.transport), values)
                    if (result == null) {
                        error = null
                        onSaved(AgentInstance(id, id, chosen.transport, active = true))
                    } else {
                        error = result
                    }
                },
            )
        }
    }
    Hairline()
}

@Composable
private fun AgentFieldForm(
    preset: AgentPreset,
    error: String?,
    onSave: (Map<String, String>) -> Unit,
) {
    val values = remember(preset.id) { mutableStateMapOf<String, String>() }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AgentField(values, "name", "Name", preset.id)
        preset.fields.forEach { field -> AgentField(values, field.key, field.label, field.hint) }
        if (error != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Glyph(GlyphKind.Shield, Excode.red, 12)
                Text(guardMessage(error), style = ExcodeType.caption.copy(color = Excode.red))
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(Excode.purple.copy(alpha = 0.18f))
                .border(1.dp, Excode.purple.copy(alpha = 0.4f), RoundedCornerShape(9.dp))
                .clickable { onSave(values.toMap()) },
            contentAlignment = Alignment.Center,
        ) {
            Text("Save agent", style = ExcodeType.label.copy(color = Excode.fg))
        }
    }
}

@Composable
private fun AgentField(values: MutableMap<String, String>, key: String, label: String, hint: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = ExcodeType.caption.copy(color = Excode.muted))
        Box(
            Modifier
                .fillMaxWidth()
                .height(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Excode.editor)
                .border(1.dp, Excode.line, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicTextField(
                value = values[key].orEmpty(),
                onValueChange = { values[key] = it },
                singleLine = true,
                textStyle = ExcodeType.codeSmall.copy(color = Excode.fg),
                cursorBrush = SolidColor(Excode.purple),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    Box {
                        if (values[key].isNullOrEmpty()) {
                            Text(hint, style = ExcodeType.codeSmall.copy(color = Excode.subtle.copy(alpha = 0.6f)))
                        }
                        inner()
                    }
                },
            )
        }
    }
}

private fun transportKey(transport: AgentTransport): String = when (transport) {
    AgentTransport.Cli -> "cli"
    AgentTransport.Rest -> "rest"
    AgentTransport.Socket -> "socket"
}

private fun transportOf(key: String): AgentTransport = when (key) {
    "cli" -> AgentTransport.Cli
    "socket" -> AgentTransport.Socket
    else -> AgentTransport.Rest
}

private fun guardMessage(code: String): String = when (code) {
    "endpoint_missing" -> "Enter an endpoint"
    "endpoint_refused" -> "Refused: use https:// or a loopback address"
    "binary_missing" -> "Enter the binary path inside the app storage"
    "binary_outside_app" -> "Refused: binary must be relative to app storage"
    "control_character" -> "Refused: control character in value"
    "value_too_long" -> "Value is too long"
    "secret_too_long" -> "Key is too long"
    "bad_id" -> "Give the agent a name with letters, digits, dot, dash or underscore"
    else -> "Refused: $code"
}

@Composable
private fun Message(label: String, text: String) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            label.uppercase(),
            style = ExcodeType.caption.copy(fontSize = 10.sp, letterSpacing = 0.7.sp),
            color = Excode.subtle,
            modifier = Modifier.padding(bottom = 5.dp),
        )
        Markdown(text)
    }
}

@Composable
private fun DiffCard(turn: Turn.Diff, onResolve: (Boolean) -> Unit) {
    // A patch only reaches Accept when its target resolves inside the workspace.
    val env = LocalEnv.current
    val writable = remember(turn.path) { runCatching { env.validatePatchTarget(turn.path) }.getOrDefault(false) }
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
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Review AI changes: ",
                    style = ExcodeType.caption.copy(color = Excode.subtle),
                    maxLines = 1,
                )
                Text(
                    turn.path,
                    style = ExcodeType.codeSmall.copy(color = Excode.fg, fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (turn.resolved == null && writable) {
                DiffAction("x", "Reject", Excode.muted, Excode.hover) { onResolve(false) }
                DiffAction("check", "Accept", Excode.green, Excode.green.copy(alpha = 0.18f)) { onResolve(true) }
            }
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
        if (turn.resolved != null) {
            Text(
                text = if (turn.resolved == true) "Accepted · written to ${turn.path}" else "Rejected · file unchanged",
                style = ExcodeType.caption.copy(color = if (turn.resolved == true) Excode.green else Excode.subtle),
                modifier = Modifier.padding(10.dp),
            )
        } else if (turn.resolved == null) {
            Text(
                text = "Review a patch that stays inside the project to apply it",
                style = ExcodeType.caption.copy(color = Excode.subtle),
                modifier = Modifier.padding(10.dp),
            )
        }
    }
}
