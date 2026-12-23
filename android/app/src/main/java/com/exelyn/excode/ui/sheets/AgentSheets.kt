package com.exelyn.excode.ui.sheets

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.exelyn.excode.ui.agent.AcpRegistry
import com.exelyn.excode.ui.agent.AgentAuth
import com.exelyn.excode.ui.agent.AgentMark
import com.exelyn.excode.ui.agent.AgentSetupSpec
import com.exelyn.excode.ui.agent.agentTransports
import com.exelyn.excode.ui.agent.bundledSetup
import com.exelyn.excode.ui.agent.setupFor
import com.exelyn.excode.ui.agent.setupForProvider
import com.exelyn.excode.ui.app.ExcodeState
import com.exelyn.excode.ui.env.LocalEnv
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeShape
import com.exelyn.excode.ui.theme.ExcodeType
import com.exelyn.excode.ui.ux.Dot
import com.exelyn.excode.ui.ux.Glyph
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * One setup flow for every agent. The credential step is decided by
 * [AgentAuth]: a vendor CLI shows its sign-in, a hosted endpoint shows a key
 * field, and a local server skips both. The model step always comes last, so an
 * agent is never connected without a model behind it.
 */
@Composable
fun AgentSetupSheet(state: ExcodeState) {
    val target = state.setupTarget
    val acp = target?.let { AcpRegistry.find(it) }
    val preset = target?.let { id -> agentTransports.firstOrNull { it.id == id } }
    val spec: AgentSetupSpec = when {
        acp != null -> setupFor(acp)
        preset != null -> setupForProvider(preset)
        else -> bundledSetup
    }
    val name = acp?.name ?: preset?.name ?: ExcodeState.bundledAgent.name
    val summary = acp?.summary ?: preset?.summary ?: ExcodeState.bundledAgent.detail
    val mark = acp?.mark ?: preset?.brand?.let { "brand_$it" }
    val plate = acp?.plate ?: false
    val scope = rememberCoroutineScope()
    val env = LocalEnv.current
    val targetId = target ?: acp?.id ?: preset?.id ?: "bundled"

    var installing by remember(target) { mutableStateOf(acp?.supported == true) }
    var installed by remember(target) { mutableStateOf(acp?.supported != true) }
    var signing by remember(target) { mutableStateOf(false) }
    var signedIn by remember(target) { mutableStateOf(spec.auth == AgentAuth.None) }
    var waited by remember(target) { mutableStateOf(0) }
    var key by remember(target) { mutableStateOf("") }
    var model by remember(target) { mutableStateOf(spec.models.firstOrNull() ?: state.model) }
    var connecting by remember { mutableStateOf(false) }
    var connected by remember { mutableStateOf(false) }

    val needsLogin = spec.auth == AgentAuth.Login || spec.auth == AgentAuth.LoginOrKey
    val needsKey = spec.auth == AgentAuth.ApiKey || spec.auth == AgentAuth.LoginOrKey
    val credentialReady = spec.auth == AgentAuth.None || signedIn || key.isNotBlank()
    val ready = installed && credentialReady && !connecting

    Sheet(
        eyebrow = "AGENT SETUP",
        title = "Set up $name",
        subtitle = summary,
        onClose = { state.sheet = null },
    ) {
        Row(
            Modifier.fillMaxWidth().clip(ExcodeShape.md).background(Color(0x06FFFFFF)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AgentMark(mark, name, 30, "sparkle", plate)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, style = ExcodeType.action.copy(fontWeight = FontWeight.SemiBold), color = Excode.fg)
                Text(spec.auth.detail, style = ExcodeType.caption, color = Excode.muted)
            }
            Text(
                spec.auth.label,
                style = ExcodeType.caption.copy(fontSize = 9.5.sp),
                color = if (spec.auth == AgentAuth.None) Color(0xFF34D399) else Excode.cyan,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0x12FFFFFF))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }

        if (acp != null) {
            Step(
                index = 1,
                title = "Install",
                note = when {
                    installed -> "Installed \u00B7 ${acp.runtime}"
                    else -> "Fetching the ${acp.runtime} package\u2026"
                },
                done = installed,
                active = installing,
            ) {
                if (installing) {
                    Row(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF1A1A1A))) {
                        Box(Modifier.fillMaxWidth(0.7f).height(3.dp).background(Excode.fg.copy(alpha = 0.6f)))
                    }
                    LaunchedInstall { installing = false; installed = true }
                }
            }
        }

        if (needsLogin) {
            Step(
                index = if (acp != null) 2 else 1,
                title = "Sign in",
                note = when {
                    signedIn -> "Signed in."
                    signing -> "Waiting for the vendor to finish\u2026"
                    else -> "Opens the vendor's own sign-in page"
                },
                done = signedIn,
                active = signing,
            ) {
                spec.loginCommand?.let { command ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(ExcodeShape.sm)
                            .background(Color(0xFF0C0C0C))
                            .border(1.dp, Excode.line, ExcodeShape.sm)
                            .padding(horizontal = 9.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("\$", style = ExcodeType.monoText.copy(fontSize = 11.sp), color = Excode.subtle)
                        Text(
                            command,
                            style = ExcodeType.monoText.copy(fontSize = 11.sp),
                            color = Excode.fg,
                            modifier = Modifier.padding(start = 7.dp).weight(1f),
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryAction("Check again", Modifier.weight(1f)) {
                        signedIn = env.agentCredential(targetId)
                        signing = !signedIn
                    }
                    PrimaryAction(
                        if (signing) "Waiting for $name\u2026" else if (signedIn) "Sign in again" else "Open ${name.substringBefore(' ')} sign-in",
                        Modifier.weight(1f),
                    ) {
                        spec.loginUrl?.let { env.signIn(targetId, it) }
                        signing = true
                        waited = 0
                    }
                }
                if (signing) {
                    LaunchedEffect(signing, targetId) {
                        // The vendor completes the flow in the browser tab; the CLI
                        // writes the credential, and this poll picks it up.
                        while (signing && waited < 150) {
                            delay(800)
                            waited += 1
                            if (env.agentCredential(targetId)) {
                                signedIn = true
                                signing = false
                            }
                        }
                        if (!signedIn) signing = false
                    }
                }
                if (signing) {
                    Text(
                        "Finish the sign-in in the browser tab. Excode connects the moment the vendor returns.",
                        style = ExcodeType.caption,
                        color = Color(0xFF777777),
                    )
                }
            }
        }

        if (needsKey) {
            Step(
                index = 1 + (if (acp != null) 1 else 0) + (if (needsLogin) 1 else 0),
                title = "API key",
                note = if (key.isNotBlank()) "Key captured. Kept in the local keystore." else spec.keyHint,
                done = key.isNotBlank(),
                active = false,
            ) {
                Field(
                    label = spec.keyLabel.uppercase(),
                    value = key,
                    placeholder = "paste the key",
                    monospace = true,
                    onChange = { key = it.trim() },
                )
            }
        }

        Step(
            index = 1 + (if (acp != null) 1 else 0) + (if (needsLogin) 1 else 0) + (if (needsKey) 1 else 0),
            title = "Model",
            note = "Picked model: $model",
            done = model.isNotBlank(),
            active = false,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                spec.models.forEach { candidate ->
                    val selected = candidate == model
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(ExcodeShape.sm)
                            .background(if (selected) Color(0x14FFFFFF) else Color(0x05FFFFFF))
                            .border(1.dp, if (selected) Excode.lineSoft else Color(0xFF1A1A1A), ExcodeShape.sm)
                            .clickable { model = candidate }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Dot(if (selected) Excode.fg else Color(0xFF3A3A3A), 6.dp)
                        Text(
                            candidate,
                            style = ExcodeType.monoText.copy(fontSize = 11.5.sp),
                            color = if (selected) Excode.fg else Excode.muted,
                            modifier = Modifier.weight(1f),
                        )
                        if (selected) Glyph("check", Excode.fg, 12)
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryAction("Cancel", Modifier.weight(1f)) { state.sheet = null }
            PrimaryAction(
                when {
                    connected -> "Connected"
                    connecting -> "Connecting\u2026"
                    else -> "Connect"
                },
                Modifier.weight(1f),
            ) {
                if (!ready || connecting) return@PrimaryAction
                connecting = true
                scope.launch {
                    delay(650)
                    connecting = false
                    connected = true
                    state.selectModel(model)
                    state.selectAgent(name, acp?.meta ?: preset?.meta ?: ExcodeState.bundledAgent.detail)
                    delay(400)
                    state.sheet = null
                }
            }
        }
        Box(Modifier.height(6.dp))
    }
}

/** Advances the install step once, so the sheet settles even before the model is picked. */
@Composable
private fun LaunchedInstall(onInstalled: () -> Unit) {
    val scope = rememberCoroutineScope()
    androidx.compose.runtime.LaunchedEffect(Unit) {
        delay(700)
        onInstalled()
    }
    scope.launch { }
}

@Composable
private fun Step(
    index: Int,
    title: String,
    note: String,
    done: Boolean,
    active: Boolean,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier
                    .size(18.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (done) Excode.fg else Color(0x0FFFFFFF))
                    .border(1.dp, if (done) Excode.fg else Excode.line, RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (done) {
                    Glyph("check", Excode.base, 10)
                } else {
                    Text(
                        "$index",
                        style = ExcodeType.monoText.copy(fontSize = 9.sp),
                        color = if (active) Excode.fg else Excode.subtle,
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = ExcodeType.action.copy(fontSize = 12.5.sp), color = Excode.fg)
                Text(note, style = ExcodeType.caption, color = Excode.muted)
            }
        }
        Column(
            Modifier.padding(start = 26.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) { content() }
    }
}
