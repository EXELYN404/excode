package com.exelyn.excode.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.exelyn.excode.ui.agent.AgentTransport
import com.exelyn.excode.ui.agent.presets
import com.exelyn.excode.ui.app.ExcodeState
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeType
import com.exelyn.excode.ui.ux.Dot
import com.exelyn.excode.ui.ux.Glyph

/** Configuration and sign-in for a preset, whatever transport it speaks. */
@Composable
fun AgentConfigSheet(state: ExcodeState) {
    val preset = presets.firstOrNull { it.name == state.agent.name } ?: presets.first()
    val values = remember(preset.id) {
        mutableStateListOf<String>().apply { preset.fields.forEach { add("") } }
    }
    var tested by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Sheet(
        eyebrow = "UNIVERSAL AGENT",
        title = "Configure agent",
        subtitle = preset.summary,
        onClose = { state.sheet = null },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0x06FFFFFF))
                .border(1.dp, Color(0xFF1E1E1E), RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.size(28.dp).clip(RoundedCornerShape(7.dp)).background(Color(0x14FFFFFF)),
                contentAlignment = Alignment.Center,
            ) { Glyph("terminal", Excode.fg, 15) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(preset.name, style = ExcodeType.action.copy(fontWeight = FontWeight.SemiBold), color = Excode.fg)
                Text(preset.summary, style = ExcodeType.caption, color = Color(0xFF777777))
            }
            Glyph("chevron-down", Excode.muted, 13)
        }

        preset.fields.forEachIndexed { index, field ->
            Field(
                label = field.label.uppercase(),
                value = values.getOrElse(index) { "" },
                placeholder = field.hint,
                monospace = true,
                onChange = { values[index] = it },
            )
        }

        Text("TRANSPORT", style = ExcodeType.eyebrow, color = Color(0xFF777777), modifier = Modifier.padding(top = 2.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AgentTransport.entries.forEach { transport ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(30.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (preset.transport == transport) Color(0x18FFFFFF) else Color(0x05FFFFFF))
                        .border(
                            1.dp,
                            if (preset.transport == transport) Color(0xFF3A3A3A) else Color(0xFF1E1E1E),
                            RoundedCornerShape(7.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        transport.label,
                        style = ExcodeType.caption,
                        color = if (preset.transport == transport) Excode.fg else Excode.muted,
                    )
                }
            }
        }

        var loading by remember { mutableStateOf(false) }
        SecondaryAction(
            if (loading) "Loading…" else "Load models from endpoint",
            Modifier.fillMaxWidth(),
        ) { loading = !loading }

        if (tested) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0x0C34D399)).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Dot(Color(0xFF34D399), 6.dp)
                Text("${preset.name} answered the handshake in 42 ms.", style = ExcodeType.caption, color = Excode.fg)
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SecondaryAction(if (testing) "Testing…" else "Test connection", Modifier.weight(1f)) {
                if (!testing) {
                    testing = true
                    scope.launch {
                        delay(700)
                        testing = false
                        tested = true
                    }
                }
            }
            PrimaryAction("Save agent", Modifier.weight(1f)) {
                state.selectAgent(preset.name, preset.summary)
                state.sheet = null
            }
        }
        Box(Modifier.height(6.dp))
    }
}

@Composable
fun AgentSetupSheet(state: ExcodeState) {
    val preset = presets.firstOrNull { it.name == state.agent.name } ?: presets.first()
    var signedIn by remember { mutableStateOf(false) }

    Sheet(
        eyebrow = "AGENT SETUP",
        title = "Set up ${preset.name}",
        subtitle = "This agent needs an account before it can run inside Excode.",
        onClose = { state.sheet = null },
    ) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0x06FFFFFF)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.size(28.dp).clip(RoundedCornerShape(7.dp)).background(Color(0x14FFFFFF)),
                contentAlignment = Alignment.Center,
            ) { Glyph("terminal", Excode.fg, 15) }
            Text(preset.name, style = ExcodeType.action.copy(fontWeight = FontWeight.SemiBold), color = Excode.fg)
        }

        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0x06FFFFFF)).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Dot(if (signedIn) Color(0xFF34D399) else Excode.subtle, 6.dp)
            Text(
                if (signedIn) "Signed in. The agent is ready." else "Waiting for you to start the sign-in.",
                style = ExcodeType.caption,
                color = if (signedIn) Excode.fg else Excode.muted,
            )
        }

        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("This agent supports sign-in:", style = ExcodeType.caption, color = Excode.muted)
            listOf("browser", "device-code").forEach { method ->
                Text(
                    method,
                    style = ExcodeType.caption.copy(fontSize = 10.5.sp),
                    color = Excode.fg,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF141414))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SecondaryAction("Check again", Modifier.weight(1f)) { signedIn = true }
            PrimaryAction("Login with ${preset.name}", Modifier.weight(1f)) { signedIn = true }
        }
        Text(
            "A browser window opens on the agent's own sign-in page. Excode detects the moment it completes.",
            style = ExcodeType.caption,
            color = Color(0xFF777777),
            modifier = Modifier.padding(top = 4.dp),
        )
        Box(Modifier.height(6.dp))
    }
}
